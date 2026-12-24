package com.example.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

/** One saved conversation, as shown in the history list. */
data class ChatSummary(
    val id: String,
    val title: String,
    val preview: String,
    val updatedAt: Long,
)

/**
 * Stores the AI tutor's conversations per student in Firestore.
 * Every call fails quietly: history is a convenience and must never break the chat.
 */
object ChatHistoryRepository {

    private const val CHATS = "ai_chats"
    private const val MESSAGES = "messages"

    suspend fun listChats(db: FirebaseFirestore, uid: String): List<ChatSummary> = try {
        val snapshot = db.collection(CHATS)
            .whereEqualTo("ownerUid", uid)
            .limit(60)
            .get()
            .await()
        snapshot.documents.mapNotNull { doc ->
            val title = doc.getString("title") ?: return@mapNotNull null
            ChatSummary(
                id = doc.id,
                title = title,
                preview = doc.getString("preview") ?: "",
                updatedAt = doc.getLong("updatedAt") ?: 0L,
            )
        }.sortedByDescending { it.updatedAt }
    } catch (_: Exception) {
        emptyList()
    }

    suspend fun loadMessages(db: FirebaseFirestore, chatId: String): List<ChatMessage> = try {
        val snapshot = db.collection(CHATS)
            .document(chatId)
            .collection(MESSAGES)
            .orderBy("at")
            .limit(200)
            .get()
            .await()
        snapshot.documents.mapNotNull { doc ->
            val text = doc.getString("text")
            if (text.isNullOrBlank()) return@mapNotNull null
            ChatMessage(
                id = doc.id,
                isUser = doc.getString("role") == "user",
                text = text,
            )
        }
    } catch (_: Exception) {
        emptyList()
    }

    suspend fun saveTurn(
        db: FirebaseFirestore,
        uid: String,
        chatId: String,
        title: String,
        userMessageId: String,
        userText: String,
        replyMessageId: String,
        replyText: String,
    ) {
        try {
            val chat = db.collection(CHATS).document(chatId)
            val now = System.currentTimeMillis()
            chat.set(
                mapOf<String, Any>(
                    "ownerUid" to uid,
                    "title" to title,
                    "preview" to replyText.take(140),
                    "updatedAt" to now,
                    "createdAt" to now,
                ),
                SetOptions.merge(),
            ).await()
            chat.collection(MESSAGES).document(userMessageId)
                .set(mapOf<String, Any>("role" to "user", "text" to userText, "at" to now - 1))
                .await()
            chat.collection(MESSAGES).document(replyMessageId)
                .set(mapOf<String, Any>("role" to "model", "text" to replyText, "at" to now))
                .await()
        } catch (_: Exception) {
            // Ignored on purpose.
        }
    }

    suspend fun renameChat(db: FirebaseFirestore, chatId: String, title: String) {
        try {
            db.collection(CHATS).document(chatId)
                .set(mapOf<String, Any>("title" to title), SetOptions.merge())
                .await()
        } catch (_: Exception) {
            // Ignored on purpose.
        }
    }

    suspend fun deleteChat(db: FirebaseFirestore, chatId: String) {
        try {
            val chat = db.collection(CHATS).document(chatId)
            val messages = chat.collection(MESSAGES).limit(200).get().await()
            messages.documents.forEach { document -> document.reference.delete().await() }
            chat.delete().await()
        } catch (_: Exception) {
            // Ignored on purpose.
        }
    }
}
