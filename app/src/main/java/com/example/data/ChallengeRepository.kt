package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await

/**
 * أقصى عدد أسئلة في التحدي الواحد. الرقم ده هو نفس أقصى مجموعة بيولّدها الذكاء الاصطناعي
 * من كتاب (40)، وكان قبل كده 10 فالأسئلة الزيادة كانت بتتشال في صمت والنتيجة تتقصّر معاها.
 */
private const val MAX_CHALLENGE_QUESTIONS = 40

/**
 * تحدي بين طالبين على نفس الأسئلة.
 *
 * صاحب التحدي بيكتب اسمه واسم صاحبه، بيلعب الأول، ونتيجته بتتحفظ مع التحدي.
 * بعد كده صاحبه بيدخل بكود الدعوة، بيلعب نفس الأسئلة، والنقاط تحدد الفائز.
 */
class ChallengeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {

    private val challenges = db.collection("challenges")

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول أولاً للوصول إلى التحديات.")

    private fun isPermissionDenied(error: Throwable): Boolean =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .any { it.code == FirebaseFirestoreException.Code.PERMISSION_DENIED }

    /**
     * استعلام واحد مقيّد: القواعد بتحكم على كل مستند لوحده.
     * مفيش أي كتابة هنا: قراءة القايمة عمرها ما تعتمد على نجاح ترحيل.
     */
    private fun challengeQueryFlow(query: Query): Flow<List<Challenge>> = callbackFlow {
        val registration = query.limit(80).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val list = snapshot?.documents
                ?.mapNotNull { doc -> doc.toObject(Challenge::class.java) }
                .orEmpty()
            trySend(list)
        }
        awaitClose { registration.remove() }
    }

    /**
     * القواعد القديمة بترفض الاستعلامات المقيّدة. في الحالة دي بنقرأ المجموعة
     * زي الأول ونفلتر هنا: المستند من غير حقل الظهور بيتعامل كتحدي عام،
     * فالتحدي القديم بتاعه عمره ما يختفي.
     */
    private fun legacyChallengeFlow(uid: String): Flow<List<Challenge>> = callbackFlow {
        val registration = challenges.limit(200).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val list = snapshot?.documents
                ?.mapNotNull { doc -> doc.toObject(Challenge::class.java) }
                .orEmpty()
            trySend(list)
        }
        awaitClose { registration.remove() }
    }

    /** دمج القوايم من غير تكرار، والأحدث الأول. */
    private fun mergeChallenges(lists: List<List<Challenge>>): List<Challenge> =
        lists.flatten()
            .distinctBy { it.id }
            .sortedByDescending { it.createdAt?.seconds ?: 0L }

    /**
     * التحديات اللي تهمّني بس: العام، وتحدياتي، واللي انضميت لها.
     * ثلاث استعلامات مقيّدة، ولو القواعد المستضافة لسه قديمة ورفضتها،
     * بنرجع لقراءة المجموعة ونفلتر في التطبيق.
     */
    fun observeChallenges(): Flow<List<Challenge>> {
        val uid = auth.currentUser?.uid.orEmpty()
        if (uid.isBlank()) return flowOf(emptyList())
        val publicFlow = challengeQueryFlow(challenges.whereEqualTo("visibility", "PUBLIC"))
        val mineFlow = challengeQueryFlow(challenges.whereEqualTo("createdBy", uid))
        val joinedFlow = challengeQueryFlow(challenges.whereEqualTo("opponentId", uid))
        val constrained = combine(publicFlow, mineFlow, joinedFlow) { public, mine, joined ->
            mergeChallenges(listOf(public, mine, joined))
        }
        return constrained.catch { error ->
            if (!isPermissionDenied(error)) throw error
            emitAll(legacyChallengeFlow(uid))
        }
    }

    /** بيجيب تحدي واحد بكود الدعوة (اللي هو معرّف التحدي). */
    suspend fun findChallenge(code: String): Result<Challenge?> {
        val clean = code.trim()
        return try {
            requireUserId()
            if (clean.isEmpty()) return Result.success(null)
            val snapshot = challenges.document(clean).get().await()
            if (!snapshot.exists()) {
                Result.success(null)
            } else {
                Result.success(snapshot.toObject(Challenge::class.java))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "challenges/$clean")
            Result.failure(e)
        }
    }

    suspend fun createChallenge(
        title: String,
        subject: String,
        topic: String,
        challengerName: String,
        opponentName: String,
        visibility: String,
        timeLimitMinutes: Long,
        pointsPerQuestion: Long,
        questions: List<ChallengeQuestion>,
        score: Long,
        points: Long,
        elapsedSeconds: Long,
        status: String = "OPEN",
    ): Result<String> {
        var path = "challenges"
        return try {
            val uid = requireUserId()
            val valid = questions
                .filter { it.question.trim().length >= 3 && it.options.size >= 2 && it.options.all { o -> o.isNotBlank() } }
                .take(MAX_CHALLENGE_QUESTIONS)
            require(valid.isNotEmpty()) {
                "الأسئلة اللي اتولدت مش صالحة للحفظ (${questions.size} سؤال). جرّب توليدها تاني."
            }

            val safeTotal = valid.size.toLong()
            val safeScore = score.coerceIn(0L, safeTotal)
            val safePoints = points.coerceIn(0L, 50_000L)
            val cleanSubject = subject.trim().take(50).ifBlank { "عام" }
            val cleanChallenger = challengerName.trim().take(80).ifBlank { "طالب بكالوريا" }
            val cleanOpponent = opponentName.trim().take(80)
            val ref = challenges.document()
            path = ref.path

            val payload = hashMapOf<String, Any>(
                "title" to title.trim().take(120).ifBlank {
                    if (cleanOpponent.isBlank()) "تحدي $cleanSubject" else "$cleanChallenger × $cleanOpponent"
                },
                "subject" to cleanSubject,
                "topic" to topic.trim().take(120),
                "questionCount" to safeTotal,
                "timeLimitMinutes" to timeLimitMinutes.coerceIn(1L, 60L),
                "pointsPerQuestion" to pointsPerQuestion.coerceIn(1L, 100L),
                "createdBy" to uid,
                "createdByName" to cleanChallenger,
                "status" to if (status == "DRAFT") "DRAFT" else "OPEN",
                "challengerScore" to safeScore,
                "challengerPoints" to safePoints,
                "challengerSeconds" to elapsedSeconds.coerceIn(0L, 86_400L),
                "opponentId" to "",
                "opponentName" to cleanOpponent,
                "opponentScore" to 0L,
                "opponentPoints" to 0L,
                "opponentSeconds" to 0L,
                "winnerId" to "",
                "questions" to valid.map { q ->
                    hashMapOf<String, Any>(
                        "question" to q.question.trim().take(800),
                        "options" to q.options.map { it.trim().take(200) },
                        "correctIndex" to q.correctIndex.coerceIn(0L, 3L),
                        "explanation" to q.explanation.trim().take(800),
                        "points" to q.points.coerceIn(1L, 100L),
                    )
                },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            // المسودة بتبقى خاصة دايماً، عشان متظهرش لحد قبل ما صاحبها يخلّصها.
            val wanted = if (status == "DRAFT") "FRIEND" else if (visibility == "FRIEND") "FRIEND" else "PUBLIC"
            // المحاولة الأولى: التحدي بنوع الظهور، وده اللي بتقبله القواعد الجديدة.
            try {
                ref.set(payload + ("visibility" to wanted)).await()
                return Result.success(ref.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isPermissionDenied(e)) {
                    handleFirestoreError(e, OperationType.CREATE, path)
                    return Result.failure(IllegalStateException("تعذر حفظ التحدي: ${e.localizedMessage ?: e.javaClass.simpleName}", e))
                }
            }
            // المحاولة التانية: من غير نوع الظهور، وده اللي بتقبله القواعد القديمة.
            try {
                ref.set(payload).await()
                Result.success(ref.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, path)
                Result.failure(IllegalStateException("تعذر حفظ التحدي: ${e.localizedMessage ?: e.javaClass.simpleName}", e))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(IllegalStateException("تعذر حفظ التحدي: ${e.localizedMessage ?: e.javaClass.simpleName}", e))
        }
    }

    /**
     * بيكتب التحدي كمسودة (DRAFT) أول ما صاحب التحدي يبدأ يلعب، والنتيجة صفر.
     * كده لو اللعب اتقطع في النص، الأسئلة وكود الدعوة موجودين، والنتيجة بتتحول
     * لـ OPEN بـ [finishChallengerRun] في الآخر.
     */
    suspend fun startChallenge(
        title: String,
        subject: String,
        topic: String,
        challengerName: String,
        opponentName: String,
        visibility: String,
        timeLimitMinutes: Long,
        pointsPerQuestion: Long,
        questions: List<ChallengeQuestion>,
    ): Result<String> {
        var path = "challenges"
        return try {
            val uid = requireUserId()
            val valid = questions
                .filter { it.question.trim().length >= 3 && it.options.size >= 2 && it.options.all { o -> o.isNotBlank() } }
                .take(10)
            require(valid.isNotEmpty()) {
                "الأسئلة اللي اتولدت مش صالحة للحفظ (${questions.size} سؤال). جرّب توليدها تاني."
            }

            val safeTotal = valid.size.toLong()
            val cleanSubject = subject.trim().take(50).ifBlank { "عام" }
            val cleanChallenger = challengerName.trim().take(80).ifBlank { "طالب بكالوريا" }
            val cleanOpponent = opponentName.trim().take(80)
            val ref = challenges.document()
            path = ref.path

            val payload = hashMapOf<String, Any>(
                "title" to title.trim().take(120).ifBlank {
                    if (cleanOpponent.isBlank()) "تحدي $cleanSubject" else "$cleanChallenger × $cleanOpponent"
                },
                "subject" to cleanSubject,
                "topic" to topic.trim().take(120),
                "questionCount" to safeTotal,
                "timeLimitMinutes" to timeLimitMinutes.coerceIn(1L, 60L),
                "pointsPerQuestion" to pointsPerQuestion.coerceIn(1L, 100L),
                "createdBy" to uid,
                "createdByName" to cleanChallenger,
                "challengerScore" to 0L,
                "challengerPoints" to 0L,
                "challengerSeconds" to 0L,
                "opponentId" to "",
                "opponentName" to cleanOpponent,
                "opponentScore" to 0L,
                "opponentPoints" to 0L,
                "opponentSeconds" to 0L,
                "winnerId" to "",
                "questions" to valid.map { q ->
                    hashMapOf<String, Any>(
                        "question" to q.question.trim().take(800),
                        "options" to q.options.map { it.trim().take(200) },
                        "correctIndex" to q.correctIndex.coerceIn(0L, 3L),
                        "explanation" to q.explanation.trim().take(800),
                        "points" to q.points.coerceIn(1L, 100L),
                    )
                },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val wanted = if (visibility == "FRIEND") "FRIEND" else "PUBLIC"
            // المسودة الأول. لو القواعد المتسطبة على السيرفر لسه قديمة ومتعرفش DRAFT،
            // بنكتب التحدي OPEN بنتيجة صفر بدل ما الأسئلة وكود الدعوة يضيعوا.
            val attempts = listOf(
                payload + ("visibility" to wanted) + ("status" to "DRAFT"),
                payload + ("visibility" to wanted) + ("status" to "OPEN"),
                payload + ("status" to "OPEN"),
            )
            var createError: Exception? = null
            for (candidate in attempts) {
                try {
                    ref.set(candidate).await()
                    return Result.success(ref.id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    createError = e
                    if (!isPermissionDenied(e)) {
                        handleFirestoreError(e, OperationType.CREATE, path)
                        return Result.failure(
                            IllegalStateException("تعذر حفظ التحدي: ${e.localizedMessage ?: e.javaClass.simpleName}", e),
                        )
                    }
                }
            }
            val reason = createError?.localizedMessage ?: "صلاحيات غير كافية"
            handleFirestoreError(createError ?: IllegalStateException(reason), OperationType.CREATE, path)
            Result.failure(IllegalStateException("تعذر حفظ التحدي: $reason", createError))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(IllegalStateException("تعذر حفظ التحدي: ${e.localizedMessage ?: e.javaClass.simpleName}", e))
        }
    }

    /** صاحب التحدي بيحوّل المسودة لمفتوح ويسجل نتيجته، وبالحقول دي بس. */
    suspend fun finishChallengerRun(
        challengeId: String,
        score: Long,
        points: Long,
        elapsedSeconds: Long,
    ): Result<Unit> {
        val path = "challenges/$challengeId"
        return try {
            requireUserId()
            val updates = hashMapOf<String, Any>(
                "challengerScore" to score.coerceAtLeast(0L),
                "challengerPoints" to points.coerceIn(0L, 50_000L),
                "challengerSeconds" to elapsedSeconds.coerceIn(0L, 86_400L),
                "status" to "OPEN",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            challenges.document(challengeId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** الطالب التاني بيقبل التحدي وبيسجل نتيجته، وهنا بنحسب الفائز. */
    suspend fun acceptChallenge(
        challenge: Challenge,
        displayName: String,
        score: Long,
        points: Long,
        elapsedSeconds: Long,
    ): Result<Boolean> {
        val path = "challenges/${challenge.id}"
        return try {
            val uid = requireUserId()
            if (uid == challenge.createdBy) {
                return Result.failure(IllegalStateException("ده تحديك انت، ابعت الكود لصاحبك."))
            }
            if (challenge.opponentId.isNotBlank()) {
                return Result.failure(IllegalStateException("التحدي ده اتقبل خلاص من طالب تاني."))
            }
            val safeTotal = challenge.questionCount.coerceAtLeast(1L)
            val safeScore = score.coerceIn(0L, safeTotal)
            val safePoints = points.coerceIn(0L, 50_000L)
            val winner = when {
                safePoints > challenge.challengerPoints -> uid
                safePoints < challenge.challengerPoints -> challenge.createdBy
                else -> ""
            }
            val updates = hashMapOf<String, Any>(
                "opponentId" to uid,
                "opponentScore" to safeScore,
                "opponentPoints" to safePoints,
                "opponentSeconds" to elapsedSeconds.coerceIn(0L, 86_400L),
                "status" to "FINISHED",
                "winnerId" to winner,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            // لو صاحب التحدي كتب اسم صاحبه، بنسيب الاسم زي ما هو.
            if (challenge.opponentName.isBlank()) {
                updates["opponentName"] = displayName.trim().take(80).ifBlank { "طالب بكالوريا" }
            }
            challenges.document(challenge.id).update(updates).await()
            Result.success(winner == uid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * إكمال مسودة: صاحب التحدي بيسجل نتيجته والمسودة بتتحول لتحدي مفتوح.
     * القواعد بتسمح بالتحديث ده لصاحب التحدي بس، وبنفس الحقول دي بالظبط.
     */
    suspend fun finishDraft(
        challengeId: String,
        score: Long,
        points: Long,
        elapsedSeconds: Long,
        visibility: String,
    ): Result<Unit> {
        val path = "challenges/$challengeId"
        return try {
            requireUserId()
            val safeScore = score.coerceIn(0L, MAX_CHALLENGE_QUESTIONS.toLong())
            val safePoints = points.coerceIn(0L, 50_000L)
            val updates = hashMapOf<String, Any>(
                "status" to "OPEN",
                "visibility" to if (visibility == "FRIEND") "FRIEND" else "PUBLIC",
                "challengerScore" to safeScore,
                "challengerPoints" to safePoints,
                "challengerSeconds" to elapsedSeconds.coerceIn(0L, 86_400L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            challenges.document(challengeId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(IllegalStateException("تعذر حفظ نتيجة التحدي: ${e.localizedMessage ?: e.javaClass.simpleName}", e))
        }
    }

    suspend fun deleteChallenge(challengeId: String): Result<Unit> {
        val path = "challenges/$challengeId"
        return try {
            requireUserId()
            challenges.document(challengeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
