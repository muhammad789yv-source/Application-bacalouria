package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AiHistoryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول أولاً لحفظ سجل المحادثات.")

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

    fun observeConversations(userId: String): Flow<List<AiConversation>> = flow {
        val path = "users/$userId/ai_conversations"
        emitAll(
            db.collection("users").document(userId)
                .collection("ai_conversations")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AiConversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareByDescending<AiConversation> { it.pinned }
                            .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) },
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    suspend fun getConversationMessages(conversationId: String): Result<List<AiSavedMessage>> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول أولاً."))
        val path = "users/$uid/ai_conversations/$conversationId/messages"
        return try {
            val snap = db.collection("users").document(uid)
                .collection("ai_conversations").document(conversationId)
                .collection("messages")
                .get()
                .await()
            val msgs = snap.toObjects(
                AiSavedMessage::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
            Result.success(msgs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun createConversation(
        title: String,
        studyMode: AiStudyMode,
        preview: String,
    ): Result<String> {
        var docPath = "users/ai_conversations"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
                .collection("ai_conversations").document()
            docPath = ref.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "محادثة دراسية" }.take(120),
                "studyMode" to studyMode.name,
                "messageCount" to 0L,
                "lastMessagePreview" to preview.trim().take(200),
                "pinned" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveTurn(
        conversationId: String,
        userText: String,
        hasImage: Boolean,
        assistantReply: String,
        studyMode: AiStudyMode,
    ): Result<Unit> {
        var docPath = "users/ai_conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val convRef = db.collection("users").document(uid)
                .collection("ai_conversations").document(conversationId)
            docPath = convRef.path
            val msgsCol = convRef.collection("messages")
            val userMsgRef = msgsCol.document()
            val aiMsgRef = msgsCol.document()

            val batch = db.batch()
            batch.set(
                userMsgRef,
                mapOf(
                    "userId" to uid,
                    "fromUser" to true,
                    "text" to userText.trim().ifBlank { "سؤال بصورة" }.take(12_000),
                    "hasImage" to hasImage,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                aiMsgRef,
                mapOf(
                    "userId" to uid,
                    "fromUser" to false,
                    "text" to assistantReply.trim().take(12_000),
                    "hasImage" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                convRef,
                mapOf(
                    "studyMode" to studyMode.name,
                    "messageCount" to FieldValue.increment(2L),
                    "lastMessagePreview" to assistantReply.replace('\n', ' ').trim().take(180),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePinConversation(conversationId: String, pinned: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول أولاً."))
        val path = "users/$uid/ai_conversations/$conversationId"
        return try {
            db.collection("users").document(uid)
                .collection("ai_conversations").document(conversationId)
                .update(
                    mapOf(
                        "pinned" to pinned,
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

    suspend fun renameConversation(conversationId: String, newTitle: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول أولاً."))
        val path = "users/$uid/ai_conversations/$conversationId"
        return try {
            val clean = newTitle.trim().take(120)
            require(clean.isNotEmpty()) { "يرجى كتابة عنوان للمحادثة" }
            db.collection("users").document(uid)
                .collection("ai_conversations").document(conversationId)
                .update(
                    mapOf(
                        "title" to clean,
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

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول أولاً."))
        val path = "users/$uid/ai_conversations/$conversationId"
        return try {
            val convRef = db.collection("users").document(uid)
                .collection("ai_conversations").document(conversationId)
            val msgs = convRef.collection("messages").get().await()
            msgs.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            convRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
