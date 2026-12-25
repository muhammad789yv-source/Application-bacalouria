package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * تحدي بين طالبين على نفس الأسئلة.
 *
 * صاحب التحدي بيلعب الأول ونتيجته بتتحفظ مع التحدي نفسه، وبعد كده أي طالب تاني
 * يقبل التحدي بيلعب نفس الأسئلة، ووقتها بنحسب الفائز من النقاط.
 */
class ChallengeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {

    private val challenges = db.collection("challenges")

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول أولاً للوصول إلى التحديات.")

    fun observeChallenges(): Flow<List<Challenge>> = callbackFlow {
        val registration = challenges
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(80)
            .addSnapshotListener { snapshot, error ->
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
     * بينشئ تحدي جديد بنتيجة صاحبه.
     * الأسئلة بتتخزن مع التحدي، فمفيش قراءة زيادة على الطالب اللي هيقبل.
     */
    suspend fun createChallenge(
        title: String,
        subject: String,
        topic: String,
        timeLimitMinutes: Long,
        pointsPerQuestion: Long,
        displayName: String,
        questions: List<ChallengeQuestion>,
        score: Long,
        points: Long,
        elapsedSeconds: Long,
    ): Result<String> {
        var path = "challenges"
        return try {
            val uid = requireUserId()
            val valid = questions
                .filter { it.question.trim().length >= 3 && it.options.size == 4 && it.options.all { o -> o.isNotBlank() } }
                .take(10)
            require(valid.isNotEmpty()) { "الأسئلة مش كاملة، جرّب توليدها تاني." }

            val safeTotal = valid.size.toLong()
            val safeScore = score.coerceIn(0L, safeTotal)
            val safePoints = points.coerceIn(0L, 50_000L)
            val cleanSubject = subject.trim().take(50).ifBlank { "عام" }
            val ref = challenges.document()
            path = ref.path

            val payload = hashMapOf<String, Any>(
                "title" to title.trim().take(120).ifBlank { "تحدي $cleanSubject" },
                "subject" to cleanSubject,
                "topic" to topic.trim().take(120),
                "questionCount" to safeTotal,
                "timeLimitMinutes" to timeLimitMinutes.coerceIn(1L, 60L),
                "pointsPerQuestion" to pointsPerQuestion.coerceIn(1L, 100L),
                "createdBy" to uid,
                "createdByName" to displayName.trim().take(80).ifBlank { "طالب بكالوريا" },
                "status" to "OPEN",
                "challengerScore" to safeScore,
                "challengerPoints" to safePoints,
                "challengerSeconds" to elapsedSeconds.coerceIn(0L, 86_400L),
                "opponentId" to "",
                "opponentName" to "",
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
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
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
                return Result.failure(IllegalStateException("ده تحديك انت، مستني طالب تاني يقبله."))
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
                "opponentName" to displayName.trim().take(80).ifBlank { "طالب بكالوريا" },
                "opponentScore" to safeScore,
                "opponentPoints" to safePoints,
                "opponentSeconds" to elapsedSeconds.coerceIn(0L, 86_400L),
                "status" to "FINISHED",
                "winnerId" to winner,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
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
