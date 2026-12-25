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

/** سقف قراءة المنتدى: كان بيقرا كل البوستات مع مرفقاتها في كل لقطة. */
private const val MAX_FORUM_POSTS = 200L

class CommunityRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val blobRepository: FileBlobRepository? = null,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing community.")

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

    // --- Group Chat ---
    fun observeChatMessages(userId: String, roomId: String): Flow<List<GroupChatMessage>> = flow {
        val path = "chat_messages"
        emitAll(
            db.collection(path)
                .whereEqualTo("roomId", roomId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GroupChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    private fun attachmentFields(attachment: MediaAttachment?): Map<String, Any> {
        if (attachment == null || !attachment.hasContent) return emptyMap()
        return buildMap {
            put("attachmentType", attachment.type)
            put("attachmentName", attachment.name.take(160))
            put("attachmentMime", attachment.mime.take(100))
            attachment.url?.trim()?.takeIf { it.isNotEmpty() }?.let { put("attachmentUrl", it.take(800)) }
            attachment.base64?.takeIf { it.isNotEmpty() }?.let { put("attachmentBase64", it) }
            attachment.blobId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("attachmentBlobId", it.take(128)) }
            if (attachment.sizeBytes > 0L) {
                put("attachmentSizeBytes", attachment.sizeBytes.coerceIn(0L, FileBlobLimits.MAX_TOTAL_BYTES.toLong()))
            }
            put("attachmentDurationSec", attachment.durationSec.coerceIn(0L, 3600L))
        }
    }

    private fun attachmentFallbackLabel(attachment: MediaAttachment?): String = when (attachment?.type) {
        "IMAGE" -> "📷 صورة مرفقة"
        "AUDIO" -> "🎙️ تسجيل صوتي"
        "FILE" -> "📎 ${attachment.name.ifBlank { "ملف مرفق" }}"
        else -> ""
    }

    suspend fun sendChatMessage(
        roomId: String,
        authorName: String,
        authorTrack: String,
        authorRole: UserRole,
        text: String,
        replyTo: GroupChatMessage? = null,
        attachment: MediaAttachment? = null,
    ): Result<Unit> {
        var docPath = "chat_messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().ifBlank { attachmentFallbackLabel(attachment) }.take(800)
            require(cleanText.isNotEmpty()) { "يرجى كتابة رسالة أو إرفاق ملف/صورة/تسجيل أولاً" }
            val ref = db.collection("chat_messages").document()
            docPath = ref.path
            val basePayload = mapOf(
                "roomId" to roomId,
                "authorId" to uid,
                "authorName" to authorName.trim().ifBlank { "طالب بكالوريا" }.take(80),
                "authorTrack" to authorTrack.trim().ifBlank { "علمي علوم" }.take(40),
                "authorRole" to authorRole.name,
                "text" to cleanText,
                "replyToId" to replyTo?.id?.ifBlank { null },
                "replyToName" to replyTo?.authorName?.take(80)?.ifBlank { null },
                "replyToText" to replyTo?.text?.take(200)?.ifBlank { null },
                "pinned" to false,
                "likedBy" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(basePayload + attachmentFields(attachment)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleChatMessageLike(messageId: String, currentlyLiked: Boolean): Result<Unit> {
        val path = "chat_messages/$messageId"
        return try {
            val uid = requireUserId()
            val update = if (currentlyLiked) FieldValue.arrayRemove(uid) else FieldValue.arrayUnion(uid)
            db.collection("chat_messages").document(messageId)
                .update("likedBy", update)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleChatMessagePin(messageId: String, pinned: Boolean): Result<Unit> {
        val path = "chat_messages/$messageId"
        return try {
            requireUserId()
            db.collection("chat_messages").document(messageId)
                .update("pinned", pinned)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChatMessage(messageId: String, attachmentBlobId: String? = null): Result<Unit> {
        val path = "chat_messages/$messageId"
        return try {
            requireUserId()
            db.collection("chat_messages").document(messageId).delete().await()
            if (!attachmentBlobId.isNullOrBlank()) {
                runCatching { blobRepository?.deleteBlob(attachmentBlobId) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChatMessagesBatch(messages: List<GroupChatMessage>): Result<Int> {
        if (messages.isEmpty()) return Result.success(0)
        val path = "chat_messages"
        return try {
            requireUserId()
            var deletedCount = 0
            messages.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { msg ->
                    if (msg.id.isNotBlank()) {
                        batch.delete(db.collection("chat_messages").document(msg.id))
                        deletedCount++
                    }
                }
                batch.commit().await()
            }
            messages.mapNotNull { it.attachmentBlobId?.takeIf(String::isNotBlank) }
                .distinct()
                .forEach { blobId ->
                    runCatching { blobRepository?.deleteBlob(blobId) }
                }
            Result.success(deletedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Forum Posts ---
    fun observeForumPosts(userId: String): Flow<List<ForumPost>> = flow {
        val path = "forum_posts"
        emitAll(
            db.collection(path)
                // أحدث 200 بوست بس؛ الترتيب النهائي (المثبّت الأول) بيحصل تحت في الكود.
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(MAX_FORUM_POSTS)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ForumPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareByDescending<ForumPost> { it.pinned }
                            .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) },
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    suspend fun createForumPost(
        authorName: String,
        authorTrack: String,
        authorRole: UserRole,
        subject: String,
        title: String,
        body: String,
        attachment: MediaAttachment? = null,
    ): Result<Unit> {
        var docPath = "forum_posts"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanBody = body.trim().ifBlank { attachmentFallbackLabel(attachment) }.take(2000)
            require(cleanTitle.length >= 3) { "العنوان قصير جداً (3 أحرف على الأقل)" }
            require(cleanBody.length >= 3) { "يرجى كتابة تفاصيل سؤالك أو إرفاق ملف/صورة/تسجيل" }
            val ref = db.collection("forum_posts").document()
            docPath = ref.path
            val basePayload = mapOf(
                "authorId" to uid,
                "authorName" to authorName.trim().ifBlank { "طالب بكالوريا" }.take(80),
                "authorTrack" to authorTrack.trim().ifBlank { "علمي علوم" }.take(40),
                "authorRole" to authorRole.name,
                "subject" to subject.trim().ifBlank { "عام" }.take(50),
                "title" to cleanTitle,
                "body" to cleanBody,
                "pinned" to false,
                "solved" to false,
                "replyCount" to 0L,
                "upvotedBy" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(basePayload + attachmentFields(attachment)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleForumPostUpvote(postId: String, currentlyUpvoted: Boolean): Result<Unit> {
        val path = "forum_posts/$postId"
        return try {
            val uid = requireUserId()
            val op = if (currentlyUpvoted) FieldValue.arrayRemove(uid) else FieldValue.arrayUnion(uid)
            db.collection("forum_posts").document(postId)
                .update(
                    mapOf(
                        "upvotedBy" to op,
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

    suspend fun toggleForumPostSolved(postId: String, solved: Boolean): Result<Unit> {
        val path = "forum_posts/$postId"
        return try {
            requireUserId()
            db.collection("forum_posts").document(postId)
                .update(
                    mapOf(
                        "solved" to solved,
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

    suspend fun toggleForumPostPinned(postId: String, pinned: Boolean): Result<Unit> {
        val path = "forum_posts/$postId"
        return try {
            requireUserId()
            db.collection("forum_posts").document(postId)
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

    suspend fun updateForumPost(
        postId: String,
        subject: String,
        title: String,
        body: String,
    ): Result<Unit> {
        val path = "forum_posts/$postId"
        return try {
            requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanBody = body.trim().take(2000)
            require(cleanTitle.length >= 3) { "العنوان قصير جداً (3 أحرف على الأقل)" }
            require(cleanBody.length >= 3) { "يرجى كتابة تفاصيل سؤالك أو مشاركتك" }
            db.collection("forum_posts").document(postId)
                .update(
                    mapOf(
                        "subject" to subject.trim().ifBlank { "عام" }.take(50),
                        "title" to cleanTitle,
                        "body" to cleanBody,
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

    suspend fun deleteForumPost(postId: String, attachmentBlobId: String? = null): Result<Unit> {
        val path = "forum_posts/$postId"
        return try {
            requireUserId()
            val repliesSnap = runCatching {
                db.collection("forum_posts").document(postId).collection("replies").get().await()
            }.getOrNull()
            if (repliesSnap != null && !repliesSnap.isEmpty) {
                repliesSnap.documents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    runCatching { batch.commit().await() }
                }
                repliesSnap.documents.mapNotNull { it.getString("attachmentBlobId")?.takeIf(String::isNotBlank) }
                    .distinct()
                    .forEach { blobId ->
                        runCatching { blobRepository?.deleteBlob(blobId) }
                    }
            }
            db.collection("forum_posts").document(postId).delete().await()
            if (!attachmentBlobId.isNullOrBlank()) {
                runCatching { blobRepository?.deleteBlob(attachmentBlobId) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Forum Replies ---
    fun observeForumReplies(userId: String, postId: String): Flow<List<ForumReply>> = flow {
        val path = "forum_posts/$postId/replies"
        emitAll(
            db.collection("forum_posts").document(postId).collection("replies")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ForumReply::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    suspend fun addForumReply(
        postId: String,
        authorName: String,
        authorTrack: String,
        authorRole: UserRole,
        text: String,
        attachment: MediaAttachment? = null,
    ): Result<Unit> {
        var docPath = "forum_posts/$postId/replies"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().ifBlank { attachmentFallbackLabel(attachment) }.take(1200)
            require(cleanText.isNotEmpty()) { "يرجى كتابة رد أو إرفاق ملف/صورة/تسجيل" }
            val replyRef = db.collection("forum_posts").document(postId).collection("replies").document()
            docPath = replyRef.path
            val basePayload = mapOf(
                "postId" to postId,
                "authorId" to uid,
                "authorName" to authorName.trim().ifBlank { "طالب بكالوريا" }.take(80),
                "authorTrack" to authorTrack.trim().ifBlank { "علمي علوم" }.take(40),
                "authorRole" to authorRole.name,
                "text" to cleanText,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            // One atomic write: firestore.rules only accepts a counter change in the
            // same batch that creates the reply it counts (see isReplyCreatedInThisWrite).
            db.batch()
                .set(replyRef, basePayload + attachmentFields(attachment))
                .update(
                    db.collection("forum_posts").document(postId),
                    mapOf(
                        "replyCount" to FieldValue.increment(1L),
                        "lastReplyId" to replyRef.id,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .commit()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteForumReply(postId: String, replyId: String, attachmentBlobId: String? = null): Result<Unit> {
        val path = "forum_posts/$postId/replies/$replyId"
        return try {
            requireUserId()
            val postRef = db.collection("forum_posts").document(postId)
            val replyRef = postRef.collection("replies").document(replyId)
            // Same atomic shape as addForumReply: the counter may only drop in the
            // batch that deletes the reply it counted.
            db.batch()
                .delete(replyRef)
                .update(
                    postRef,
                    mapOf(
                        "replyCount" to FieldValue.increment(-1L),
                        "lastReplyId" to replyId,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .commit()
                .await()
            if (!attachmentBlobId.isNullOrBlank()) {
                runCatching { blobRepository?.deleteBlob(attachmentBlobId) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- UGC Moderation Reports ---
    fun observeReports(userId: String): Flow<List<ForumReport>> = flow {
        val path = "forum_reports"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ForumReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareBy<ForumReport> { if (it.status == "OPEN") 0 else 1 }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) },
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                },
        )
    }

    suspend fun submitReport(
        reporterName: String,
        targetType: String,
        targetId: String,
        parentPostId: String?,
        targetAuthorId: String,
        targetAuthorName: String,
        targetSnippet: String,
        reason: String,
    ): Result<Unit> {
        var docPath = "forum_reports"
        return try {
            val uid = requireUserId()
            val cleanReason = reason.trim().take(300)
            require(cleanReason.length >= 3) { "يرجى ذكر سبب البلاغ" }
            val ref = db.collection("forum_reports").document()
            docPath = ref.path
            val payload = mapOf(
                "reporterId" to uid,
                "reporterName" to reporterName.trim().ifBlank { "طالب" }.take(80),
                "targetType" to targetType,
                "targetId" to targetId,
                "parentPostId" to parentPostId?.ifBlank { null },
                "targetAuthorId" to targetAuthorId,
                "targetAuthorName" to targetAuthorName.take(80).ifBlank { "مستخدم" },
                "targetSnippet" to targetSnippet.take(240),
                "reason" to cleanReason,
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateReportStatus(reportId: String, status: String): Result<Unit> {
        val path = "forum_reports/$reportId"
        return try {
            requireUserId()
            db.collection("forum_reports").document(reportId)
                .update(
                    mapOf(
                        "status" to status,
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

    suspend fun deleteReport(reportId: String): Result<Unit> {
        val path = "forum_reports/$reportId"
        return try {
            requireUserId()
            db.collection("forum_reports").document(reportId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
