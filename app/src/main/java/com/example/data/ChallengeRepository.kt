package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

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
     * التحديات اللي تخص الطالب: العامة اللي أي حد يقدر يقبلها، والتحديات اللي هو
     * صاحبها أو خصمها. التحدي «لصاحبي بس» مش بيظهر لحد تاني لأنه مش داخل في
     * استعلاماتهم أصلاً، والقواعد بترفض أي استعلام مفتوح على المجموعة كلها.
     *
     * كل استعلام على حقل واحد بس، فمش محتاج أي composite index في Firebase.
     */
    fun observeChallenges(): Flow<List<Challenge>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        val publicDocs = linkedMapOf<String, Challenge>()
        val createdDocs = linkedMapOf<String, Challenge>()
        val opponentDocs = linkedMapOf<String, Challenge>()

        fun publish() {
            val merged = linkedMapOf<String, Challenge>()
            createdDocs.forEach { (key, value) -> merged[key] = value }
            opponentDocs.forEach { (key, value) -> merged[key] = value }
            publicDocs.forEach { (key, value) -> if (!merged.containsKey(key)) merged[key] = value }
            trySend(merged.values.sortedByDescending { it.createdAt?.seconds ?: 0L })
        }

        fun fill(target: MutableMap<String, Challenge>, snapshot: QuerySnapshot?) {
            target.clear()
            snapshot?.documents?.forEach { doc ->
                val challenge = doc.toObject(Challenge::class.java)
                if (challenge != null) target[doc.id] = challenge
            }
            publish()
        }

        val registrations = listOf(
            challenges.whereEqualTo("visibility", "PUBLIC").limit(120)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        close(error)
                        return@addSnapshotListener
                    }
                    fill(publicDocs, snapshot)
                },
            challenges.whereEqualTo("createdBy", uid).limit(120)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        close(error)
                        return@addSnapshotListener
                    }
                    fill(createdDocs, snapshot)
                },
            challenges.whereEqualTo("opponentId", uid).limit(120)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        close(error)
                        return@addSnapshotListener
                    }
                    fill(opponentDocs, snapshot)
                },
        )
        awaitClose { registrations.forEach { registration -> registration.remove() } }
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

    /**
     * بيكتب مستند التحدي أول ما صاحب التحدي يبدأ يلعب، والنتيجة بتتحط صفر.
     * كده لو اللعب اتقطع في النص، الأسئلة وكود الدعوة موجودين ومش بيضيعوا،
     * والنتيجة بتتحدث في الآخر بـ [finishChallengerRun].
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
                "status" to "OPEN",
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
            // القواعد المتسطبة على السيرفر ممكن تكون أقدم من اللي في الريبو، فبنجرّب
            // الشكل الجديد الأول وبعده الأشكال القديمة بالترتيب، وأول واحد يعدي هو اللي يتستخدم.
            val attempts = listOf(
                payload + ("visibility" to wanted) + ("challengerFinished" to false),
                payload + ("visibility" to wanted),
                payload,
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

    /** صاحب التحدي بيسجل نتيجته على مستنده هو، والقواعد بتسمح له بالحقول دي بس. */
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
                "challengerFinished" to true,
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
