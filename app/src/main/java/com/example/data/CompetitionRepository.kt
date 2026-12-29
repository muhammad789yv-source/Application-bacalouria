package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** سقوف القراءة: من غيرها كل لقطة كانت بتحمّل المجموعة كلها. */
private const val MAX_COMPETITIONS = 100L
private const val MAX_COMPETITION_QUESTIONS = 200L
private const val MAX_LEADERBOARD_ENTRIES = 200L

class CompetitionRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول أولاً للوصول إلى المسابقات.")

    private fun isOwnerSession(expectedUid: String): Boolean =
        auth.currentUser?.uid == expectedUid

    private fun logStreamError(error: Throwable, operation: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception) ?: return
        if (isOwnerSession(expectedUid)) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
    }

    private suspend fun <T> withAuthRetry(block: suspend () -> T): T {
        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val shouldRefresh = e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                e.code == FirebaseFirestoreException.Code.UNAUTHENTICATED ||
                e.code == FirebaseFirestoreException.Code.UNAVAILABLE
            if (!shouldRefresh) throw e
            runCatching { auth.currentUser?.getIdToken(true)?.await() }
            block()
        }
    }

    suspend fun getQuestionsOnce(competitionId: String): Result<List<CompetitionQuestion>> = runCatching {
        requireUserId()
        withAuthRetry {
            db.collection("competitions").document(competitionId)
                .collection("questions")
                .limit(MAX_COMPETITION_QUESTIONS)
                .get()
                .await()
                .toObjects(CompetitionQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedWith(compareBy<CompetitionQuestion> { it.orderIndex }.thenBy { it.createdAt ?: Timestamp(0, 0) })
        }
    }.onFailure { err ->
        if (err is CancellationException) throw err
        if (err is Exception) handleFirestoreError(err, OperationType.LIST, "competitions/$competitionId/questions")
    }

    fun observeCompetitions(userId: String, includeInactive: Boolean): Flow<List<Competition>> = flow {
        val path = "competitions"
        val query = if (includeInactive) {
            db.collection(path).limit(MAX_COMPETITIONS)
        } else {
            db.collection(path).whereEqualTo("active", true).limit(MAX_COMPETITIONS)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Competition::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareByDescending<Competition> { it.active }
                            .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) },
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    fun observeQuestions(userId: String, competitionId: String): Flow<List<CompetitionQuestion>> = flow {
        val path = "competitions/$competitionId/questions"
        emitAll(
            db.collection("competitions").document(competitionId)
                .collection("questions")
                .limit(MAX_COMPETITION_QUESTIONS)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CompetitionQuestion::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareBy<CompetitionQuestion> { it.orderIndex }
                            .thenBy { it.createdAt ?: Timestamp(0, 0) },
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    fun observeLeaderboard(userId: String, competitionId: String): Flow<List<CompetitionEntry>> = flow {
        val path = "competitions/$competitionId/entries"
        emitAll(
            db.collection("competitions").document(competitionId)
                .collection("entries")
                // بنجيب أعلى النقاط بس، عشان اللوحة متبقاش بتقرا كل المشاركات مع كل تحديث.
                .orderBy("pointsEarned", Query.Direction.DESCENDING)
                .limit(MAX_LEADERBOARD_ENTRIES)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CompetitionEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareByDescending<CompetitionEntry> { it.pointsEarned }
                            .thenByDescending { it.score }
                            .thenBy { it.elapsedSeconds },
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    suspend fun createCompetition(
        title: String,
        subject: String,
        description: String,
        track: String,
        timeLimitMinutes: Long,
        active: Boolean = true,
    ): Result<String> {
        var docPath = "competitions"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.length >= 3) { "عنوان المسابقة يجب أن يكون 3 أحرف على الأقل" }
            val ref = db.collection("competitions").document()
            docPath = ref.path
            val payload = mapOf(
                "title" to cleanTitle,
                "subject" to subject.trim().ifBlank { "عام" }.take(50),
                "description" to description.trim().take(500),
                "track" to track.trim().ifBlank { "الكل" }.take(40),
                "active" to active,
                "timeLimitMinutes" to timeLimitMinutes.coerceIn(1L, 180L),
                "questionCount" to 0L,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            withAuthRetry { ref.set(payload).await() }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleCompetitionActive(competitionId: String, active: Boolean): Result<Unit> {
        val path = "competitions/$competitionId"
        return try {
            requireUserId()
            db.collection("competitions").document(competitionId)
                .update(
                    mapOf(
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCompetition(competitionId: String): Result<Unit> {
        val path = "competitions/$competitionId"
        return try {
            requireUserId()
            val compRef = db.collection("competitions").document(competitionId)
            val questionsSnap = compRef.collection("questions").get().await()
            val entriesSnap = compRef.collection("entries").get().await()
            val allRefs = questionsSnap.documents.map { it.reference } + entriesSnap.documents.map { it.reference }
            allRefs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            compRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addQuestion(
        competitionId: String,
        question: String,
        options: List<String>,
        correctIndex: Int,
        explanation: String,
        points: Long = 10L,
        orderIndex: Long = 0L,
        imageBase64: String = "",
        imageUrl: String = "",
    ): Result<Unit> {
        var docPath = "competitions/$competitionId/questions"
        return try {
            requireUserId()
            val cleanQuestion = question.trim().take(800)
            require(cleanQuestion.length >= 3) { "نص السؤال قصير جداً" }
            val normalizedOptions = options.map { it.trim().take(200) }.take(4)
            require(normalizedOptions.size == 4 && normalizedOptions.all { it.isNotEmpty() }) {
                "يجب إدخال 4 خيارات كاملة لكل سؤال"
            }
            val cleanImageB64 = imageBase64.trim()
            if (cleanImageB64.isNotEmpty()) {
                require(cleanImageB64.length <= 520_000) { "حجم صورة السؤال كبير جداً، اختر صورة أصغر." }
            }
            val payload = hashMapOf<String, Any>(
                "competitionId" to competitionId,
                "question" to cleanQuestion,
                "options" to normalizedOptions,
                "correctIndex" to correctIndex.coerceIn(0, 3).toLong(),
                "explanation" to explanation.trim().take(800),
                "points" to points.coerceIn(1L, 100L),
                "orderIndex" to orderIndex.coerceIn(0L, 500L),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            if (cleanImageB64.isNotEmpty()) {
                payload["imageBase64"] = cleanImageB64
            }
            val cleanImageUrl = imageUrl.trim()
            if (cleanImageUrl.startsWith("https://") || cleanImageUrl.startsWith("http://")) {
                payload["imageUrl"] = cleanImageUrl.take(800)
            }
            val compRef = db.collection("competitions").document(competitionId)
            val qRef = compRef.collection("questions").document()
            docPath = qRef.path
            val batch = db.batch()
            batch.set(qRef, payload)
            batch.update(
                compRef,
                mapOf(
                    "questionCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            withAuthRetry { batch.commit().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addQuestionsBatch(
        competitionId: String,
        questions: List<QuizQuestion>,
        pointsPerQuestion: Long = 10L,
        startOrderIndex: Long = 0L,
    ): Result<Int> {
        val path = "competitions/$competitionId/questions"
        return try {
            requireUserId()
            val valid = questions.filter { q ->
                q.question.trim().length >= 3 && q.options.size == 4 && q.options.all { it.isNotBlank() }
            }.take(50)
            require(valid.isNotEmpty()) { "لا توجد أسئلة صالحة للرفع" }

            val compRef = db.collection("competitions").document(competitionId)
            val batch = db.batch()
            valid.forEachIndexed { idx, q ->
                val qRef = compRef.collection("questions").document()
                batch.set(
                    qRef,
                    mapOf(
                        "competitionId" to competitionId,
                        "question" to q.question.trim().take(800),
                        "options" to q.options.map { it.trim().take(200) },
                        "correctIndex" to q.correctIndex.coerceIn(0, 3).toLong(),
                        "explanation" to q.explanation.trim().take(800),
                        "points" to pointsPerQuestion.coerceIn(1L, 100L),
                        "orderIndex" to (startOrderIndex + idx).coerceIn(0L, 500L),
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.update(
                compRef,
                mapOf(
                    "questionCount" to FieldValue.increment(valid.size.toLong()),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            withAuthRetry { batch.commit().await() }
            Result.success(valid.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteQuestion(competitionId: String, questionId: String): Result<Unit> {
        val path = "competitions/$competitionId/questions/$questionId"
        return try {
            requireUserId()
            val compRef = db.collection("competitions").document(competitionId)
            val qRef = compRef.collection("questions").document(questionId)
            withAuthRetry {
                db.runTransaction { tx ->
                    val comp = tx.get(compRef).toObject(Competition::class.java)
                    val nextCount = ((comp?.questionCount ?: 1L) - 1L).coerceAtLeast(0L)
                    tx.delete(qRef)
                    tx.update(
                        compRef,
                        mapOf(
                            "questionCount" to nextCount,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun submitEntry(
        competitionId: String,
        displayName: String,
        studentTrack: String,
        score: Long,
        totalQuestions: Long,
        pointsEarned: Long,
        elapsedSeconds: Long,
    ): Result<Unit> {
        var docPath = "competitions/$competitionId/entries"
        return try {
            val uid = requireUserId()
            val safeTotal = totalQuestions.coerceAtLeast(1L)
            val safeScore = score.coerceIn(0L, safeTotal)
            val ref = db.collection("competitions").document(competitionId)
                .collection("entries").document(uid)
            docPath = ref.path
            withAuthRetry {
                val existing = ref.get().await()
                if (existing.exists()) {
                    throw IllegalStateException("لقد أرسلت إجابتك في هذه المسابقة من قبل بالفعل.")
                }
                ref.set(
                    mapOf(
                        "competitionId" to competitionId,
                        "userId" to uid,
                        "displayName" to displayName.trim().ifBlank { "طالب بكالوريا" }.take(80),
                        "studentTrack" to studentTrack.trim().ifBlank { "علمي علوم" }.take(40),
                        "score" to safeScore,
                        "totalQuestions" to safeTotal,
                        "pointsEarned" to pointsEarned.coerceIn(0L, 50_000L),
                        "elapsedSeconds" to elapsedSeconds.coerceIn(0L, 86_400L),
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteEntry(competitionId: String, entryUserId: String): Result<Unit> {
        val path = "competitions/$competitionId/entries/$entryUserId"
        return try {
            requireUserId()
            db.collection("competitions").document(competitionId)
                .collection("entries").document(entryUserId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
