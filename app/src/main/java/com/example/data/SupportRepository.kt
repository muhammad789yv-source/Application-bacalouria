package com.example.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

enum class SupportCategory(val code: String, val labelAr: String) {
    TECHNICAL("TECHNICAL", "مشكلة تقنية"),
    COURSES("COURSES", "الكورسات والفيديو"),
    CODES("CODES", "أكواد التفعيل"),
    ACCOUNT("ACCOUNT", "الحساب والأمان"),
    OTHER("OTHER", "استفسار عام");

    companion object {
        fun fromCode(raw: String): SupportCategory =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

enum class SupportStatus(val code: String, val labelAr: String) {
    OPEN("OPEN", "مفتوحة"),
    IN_PROGRESS("IN_PROGRESS", "قيد المتابعة"),
    RESOLVED("RESOLVED", "تم الحل");

    companion object {
        fun fromCode(raw: String): SupportStatus =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

data class SupportTicket(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val subject: String = "",
    val category: String = SupportCategory.TECHNICAL.code,
    val status: String = SupportStatus.OPEN.code,
    val aiSummary: String = "",
    val lastMessagePreview: String = "",
    val unreadByAdmin: Boolean = true,
    val unreadByUser: Boolean = false,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
) {
    val categoryEnum: SupportCategory get() = SupportCategory.fromCode(category)
    val statusEnum: SupportStatus get() = SupportStatus.fromCode(status)
}

data class SupportMessage(
    val id: String = "",
    val ticketId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "USER", // USER | AI | ADMIN
    val text: String = "",
    val createdAtMs: Long = 0L,
)

class SupportRepository(private val db: FirebaseFirestore) {

    private val ticketsCol = db.collection("support_tickets")

    private fun parseTicket(doc: DocumentSnapshot): SupportTicket? = runCatching {
        SupportTicket(
            id = doc.id,
            userId = doc.getString("userId").orEmpty(),
            userName = doc.getString("userName").orEmpty().ifBlank { "طالب" },
            userEmail = doc.getString("userEmail").orEmpty(),
            subject = doc.getString("subject").orEmpty().ifBlank { "طلب دعم فني" },
            category = doc.getString("category").orEmpty().ifBlank { SupportCategory.TECHNICAL.code },
            status = doc.getString("status").orEmpty().ifBlank { SupportStatus.OPEN.code },
            aiSummary = doc.getString("aiSummary").orEmpty(),
            lastMessagePreview = doc.getString("lastMessagePreview").orEmpty(),
            unreadByAdmin = doc.getBoolean("unreadByAdmin") ?: false,
            unreadByUser = doc.getBoolean("unreadByUser") ?: false,
            createdAtMs = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.toDate()?.time ?: 0L,
            updatedAtMs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.toDate()?.time ?: 0L,
        )
    }.getOrNull()

    fun observeMyTickets(userId: String): Flow<List<SupportTicket>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val reg = ticketsCol
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents.orEmpty()
                    .mapNotNull { parseTicket(it) }
                    .sortedByDescending { it.updatedAtMs }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeAllTickets(): Flow<List<SupportTicket>> = callbackFlow {
        val reg = ticketsCol
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents.orEmpty().mapNotNull { parseTicket(it) }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeMessages(ticketId: String): Flow<List<SupportMessage>> = callbackFlow {
        if (ticketId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val reg = ticketsCol.document(ticketId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val msgs = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    runCatching {
                        SupportMessage(
                            id = doc.id,
                            ticketId = doc.getString("ticketId").orEmpty().ifBlank { ticketId },
                            senderId = doc.getString("senderId").orEmpty(),
                            senderName = doc.getString("senderName").orEmpty(),
                            senderRole = doc.getString("senderRole").orEmpty().ifBlank { "USER" },
                            text = doc.getString("text").orEmpty(),
                            createdAtMs = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.toDate()?.time ?: 0L,
                        )
                    }.getOrNull()
                }
                trySend(msgs)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createTicketWithTranscript(
        userId: String,
        userName: String,
        userEmail: String,
        subject: String,
        category: SupportCategory,
        aiSummary: String,
        transcriptMessages: List<Pair<String, String>>, // (senderRole: USER|AI, text)
    ): Result<String> = try {
        require(userId.isNotBlank()) { "يلزم تسجيل الدخول لفتح تذكرة دعم." }
        val cleanSubject = subject.trim().take(140).ifBlank { "طلب دعم فني" }
        val cleanSummary = aiSummary.trim().take(2000)
        val preview = transcriptMessages.lastOrNull()?.second?.trim()?.take(280)
            ?: cleanSummary.take(280).ifBlank { cleanSubject }

        val ticketRef = ticketsCol.document()
        ticketRef.set(
            mapOf(
                "userId" to userId,
                "userName" to userName.trim().take(80).ifBlank { "طالب" },
                "userEmail" to userEmail.trim().take(120),
                "subject" to cleanSubject,
                "category" to category.code,
                "status" to SupportStatus.OPEN.code,
                "aiSummary" to cleanSummary,
                "lastMessagePreview" to preview,
                "unreadByAdmin" to true,
                "unreadByUser" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()

        val validTranscript = transcriptMessages.takeLast(12).mapNotNull { (role, rawText) ->
            val text = rawText.trim().take(4000)
            if (text.isBlank()) null else role to text
        }
        if (validTranscript.isNotEmpty()) {
            val batch = db.batch()
            validTranscript.forEach { (role, text) ->
                val safeRole = if (role == "AI") "AI" else "USER"
                val msgRef = ticketRef.collection("messages").document()
                batch.set(
                    msgRef,
                    mapOf(
                        "ticketId" to ticketRef.id,
                        "senderId" to userId,
                        "senderName" to if (safeRole == "AI") "مساعد الدعم الذكي" else userName.trim().take(80).ifBlank { "طالب" },
                        "senderRole" to safeRole,
                        "text" to text,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
        }
        Result.success(ticketRef.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "support_tickets")
        Result.failure(e)
    }

    suspend fun sendMessage(
        ticketId: String,
        senderId: String,
        senderName: String,
        isAdminReply: Boolean,
        text: String,
        reopenIfResolved: Boolean = false,
    ): Result<Unit> = try {
        val cleanText = text.trim().take(4000)
        require(cleanText.isNotBlank()) { "اكتب الرسالة الأول." }
        val ticketRef = ticketsCol.document(ticketId)
        val msgRef = ticketRef.collection("messages").document()
        val batch = db.batch()
        batch.set(
            msgRef,
            mapOf(
                "ticketId" to ticketId,
                "senderId" to senderId,
                "senderName" to senderName.trim().take(80).ifBlank { if (isAdminReply) "فريق الدعم" else "طالب" },
                "senderRole" to if (isAdminReply) "ADMIN" else "USER",
                "text" to cleanText,
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        )
        val updateMap = mutableMapOf<String, Any>(
            "lastMessagePreview" to cleanText.take(280),
            "updatedAt" to FieldValue.serverTimestamp(),
            "unreadByAdmin" to !isAdminReply,
            "unreadByUser" to isAdminReply,
        )
        if (isAdminReply) {
            updateMap["status"] = SupportStatus.IN_PROGRESS.code
        } else if (reopenIfResolved) {
            updateMap["status"] = SupportStatus.OPEN.code
        }
        batch.update(ticketRef, updateMap)
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "support_tickets/$ticketId/messages")
        Result.failure(e)
    }

    suspend fun updateTicketStatus(ticketId: String, status: SupportStatus): Result<Unit> = try {
        ticketsCol.document(ticketId).update(
            mapOf(
                "status" to status.code,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "support_tickets/$ticketId")
        Result.failure(e)
    }

    suspend fun markRead(ticketId: String, asAdmin: Boolean): Result<Unit> = try {
        val field = if (asAdmin) "unreadByAdmin" else "unreadByUser"
        ticketsCol.document(ticketId).update(
            mapOf(
                field to false,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "support_tickets/$ticketId")
        Result.failure(e)
    }

    suspend fun deleteTicket(ticketId: String): Result<Unit> = try {
        val msgs = ticketsCol.document(ticketId).collection("messages").get().await()
        msgs.documents.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
        ticketsCol.document(ticketId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "support_tickets/$ticketId")
        Result.failure(e)
    }

    companion object {
        fun create(db: FirebaseFirestore): SupportRepository = SupportRepository(db)
    }
}
