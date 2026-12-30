package com.example.data

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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

enum class AnnouncementCategory(val key: String, val labelAr: String, val emoji: String) {
    UPDATE("UPDATE", "تحديث جديد", "🚀"),
    IMPORTANT("IMPORTANT", "إعلان هام", "📢"),
    ALERT("ALERT", "تنبيه", "⚠️"),
    CONTENT("CONTENT", "محتوى جديد", "🎬"),
    GENERAL("GENERAL", "عام", "💬");

    companion object {
        fun fromKey(key: String?): AnnouncementCategory =
            entries.firstOrNull { it.key == key } ?: GENERAL
    }
}

enum class AnnouncementReaction(val field: String, val emoji: String, val labelAr: String) {
    HEART("reactHeart", "❤️", "أحببته"),
    FIRE("reactFire", "🔥", "ممتاز"),
    LIKE("reactLike", "👍", "إعجاب"),
    CLAP("reactClap", "👏", "تحية"),
    PARTY("reactParty", "🎉", "رائع"),
    WOW("reactWow", "😮", "مذهل"),
}

data class AnnouncementPost(
    val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorRole: String = "OWNER",
    val category: String = "GENERAL",
    val text: String = "",
    val attachmentType: String? = null,
    val attachmentName: String? = null,
    val attachmentMime: String? = null,
    val attachmentUrl: String? = null,
    val attachmentBase64: String? = null,
    val attachmentBlobId: String? = null,
    val attachmentSizeBytes: Long? = null,
    val attachmentDurationSec: Long? = null,
    val pinned: Boolean = false,
    val commentCount: Long = 0L,
    val reactHeart: List<String> = emptyList(),
    val reactFire: List<String> = emptyList(),
    val reactLike: List<String> = emptyList(),
    val reactClap: List<String> = emptyList(),
    val reactParty: List<String> = emptyList(),
    val reactWow: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val categoryEnum: AnnouncementCategory get() = AnnouncementCategory.fromKey(category)

    val hasAttachment: Boolean
        get() = !attachmentType.isNullOrBlank() && attachmentType != "NONE"

    fun toMediaAttachment(): MediaAttachment? = if (!hasAttachment) null else MediaAttachment(
        type = attachmentType ?: "NONE",
        name = attachmentName.orEmpty(),
        mime = attachmentMime.orEmpty(),
        url = attachmentUrl,
        base64 = attachmentBase64,
        blobId = attachmentBlobId,
        sizeBytes = attachmentSizeBytes ?: 0L,
        durationSec = attachmentDurationSec ?: 0L,
    )

    fun reactionsFor(reaction: AnnouncementReaction): List<String> = when (reaction) {
        AnnouncementReaction.HEART -> reactHeart
        AnnouncementReaction.FIRE -> reactFire
        AnnouncementReaction.LIKE -> reactLike
        AnnouncementReaction.CLAP -> reactClap
        AnnouncementReaction.PARTY -> reactParty
        AnnouncementReaction.WOW -> reactWow
    }

    val totalReactions: Int
        get() = reactHeart.size + reactFire.size + reactLike.size + reactClap.size + reactParty.size + reactWow.size
}

data class AnnouncementComment(
    val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorTrack: String = "",
    val authorRole: String = "STUDENT",
    val text: String = "",
    val createdAt: Timestamp? = null,
)

/**
 * Local tracker for unread announcements so every student immediately sees new official posts.
 */
object AnnouncementsSeenStore {
    private const val PREFS = "announcements_seen_prefs"
    private const val KEY_LAST_SEEN = "last_seen_ms"

    fun getLastSeenMs(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_LAST_SEEN, 0L)

    fun markSeenNow(context: Context, latestPostMs: Long) {
        val target = maxOf(System.currentTimeMillis(), latestPostMs)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_SEEN, target)
            .apply()
    }
}

class AnnouncementsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private val collection = db.collection("announcements")

    private fun requireUid(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب Google أولاً.")

    fun observePosts(): Flow<List<AnnouncementPost>> = callbackFlow {
        val reg = collection
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(120)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "announcements")
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { doc ->
                        doc.toObject(AnnouncementPost::class.java)?.copy(id = doc.id)
                    }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeComments(postId: String): Flow<List<AnnouncementComment>> = callbackFlow {
        val reg = collection
            .document(postId)
            .collection("comments")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limit(250)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "announcements/$postId/comments")
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { doc ->
                        doc.toObject(AnnouncementComment::class.java)?.copy(id = doc.id)
                    }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createPost(
        authorName: String,
        authorRole: UserRole,
        category: AnnouncementCategory,
        text: String,
        attachment: MediaAttachment?,
        pinned: Boolean,
        currentlyPinnedOthers: List<AnnouncementPost> = emptyList(),
    ): Result<String> = try {
        val uid = requireUid()
        val cleanText = text.trim().take(3000)
        val hasValidAttachment = attachment != null && attachment.type in setOf("IMAGE", "FILE", "AUDIO")
        require(cleanText.isNotEmpty() || hasValidAttachment) {
            "اكتب نص المنشور أو أرفق صورة أو ملفاً أولاً."
        }
        val safeRole = if (authorRole == UserRole.OWNER) "OWNER" else "MODERATOR"
        val docRef = collection.document()
        val payload = buildMap<String, Any> {
            put("authorId", uid)
            put("authorName", authorName.trim().ifBlank { "إدارة البكالوريا" }.take(80))
            put("authorRole", safeRole)
            put("category", category.key)
            put("text", cleanText)
            if (hasValidAttachment && attachment != null) {
                put("attachmentType", attachment.type)
                if (attachment.name.isNotBlank()) put("attachmentName", attachment.name.take(160))
                if (attachment.mime.isNotBlank()) put("attachmentMime", attachment.mime.take(100))
                val rawUrl = attachment.url?.trim().orEmpty()
                if (rawUrl.startsWith("https://", ignoreCase = true) || rawUrl.startsWith("http://", ignoreCase = true)) {
                    put("attachmentUrl", rawUrl.take(800))
                }
                if (!attachment.base64.isNullOrBlank()) put("attachmentBase64", attachment.base64.take(520_000))
                if (!attachment.blobId.isNullOrBlank()) put("attachmentBlobId", attachment.blobId.take(128))
                if (attachment.sizeBytes > 0L) put("attachmentSizeBytes", attachment.sizeBytes)
                if (attachment.durationSec > 0L) put("attachmentDurationSec", attachment.durationSec)
            }
            put("pinned", pinned)
            put("commentCount", 0L)
            put("reactHeart", emptyList<String>())
            put("reactFire", emptyList<String>())
            put("reactLike", emptyList<String>())
            put("reactClap", emptyList<String>())
            put("reactParty", emptyList<String>())
            put("reactWow", emptyList<String>())
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
        if (pinned && currentlyPinnedOthers.any { it.pinned }) {
            val batch = db.batch()
            currentlyPinnedOthers.filter { it.pinned }.forEach { other ->
                batch.update(
                    collection.document(other.id),
                    mapOf("pinned" to false, "updatedAt" to FieldValue.serverTimestamp()),
                )
            }
            batch.set(docRef, payload)
            batch.commit().await()
        } else {
            docRef.set(payload).await()
        }
        Result.success(docRef.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "announcements")
        Result.failure(e)
    }

    suspend fun updatePost(
        postId: String,
        text: String,
        category: AnnouncementCategory,
    ): Result<Unit> = try {
        requireUid()
        val cleanText = text.trim().take(3000)
        require(cleanText.isNotEmpty()) { "نص المنشور لا يمكن أن يكون فارغاً." }
        collection.document(postId).update(
            mapOf(
                "text" to cleanText,
                "category" to category.key,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "announcements/$postId")
        Result.failure(e)
    }

    suspend fun togglePinned(post: AnnouncementPost, currentlyPinnedOthers: List<AnnouncementPost>): Result<Unit> = try {
        requireUid()
        val targetPin = !post.pinned
        val batch = db.batch()
        // Keep only one pinned highlight at a time when pinning a new message (like WhatsApp Channels)
        if (targetPin) {
            currentlyPinnedOthers.filter { it.id != post.id && it.pinned }.forEach { other ->
                batch.update(
                    collection.document(other.id),
                    mapOf("pinned" to false, "updatedAt" to FieldValue.serverTimestamp()),
                )
            }
        }
        batch.update(
            collection.document(post.id),
            mapOf("pinned" to targetPin, "updatedAt" to FieldValue.serverTimestamp()),
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "announcements/${post.id}")
        Result.failure(e)
    }

    suspend fun deletePost(postId: String): Result<Unit> = try {
        requireUid()
        collection.document(postId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "announcements/$postId")
        Result.failure(e)
    }

    suspend fun toggleReaction(post: AnnouncementPost, reaction: AnnouncementReaction): Result<Unit> = try {
        val uid = requireUid()
        val hasReacted = uid in post.reactionsFor(reaction)
        val op = if (hasReacted) FieldValue.arrayRemove(uid) else FieldValue.arrayUnion(uid)
        collection.document(post.id).update(mapOf(reaction.field to op)).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "announcements/${post.id}")
        Result.failure(e)
    }

    suspend fun addComment(
        postId: String,
        authorName: String,
        authorTrack: String,
        authorRole: UserRole,
        text: String,
    ): Result<Unit> = try {
        val uid = requireUid()
        val cleanText = text.trim().take(1000)
        require(cleanText.isNotEmpty()) { "اكتب تعليقك أولاً." }
        val postRef = collection.document(postId)
        val commentRef = postRef.collection("comments").document()
        val batch = db.batch()
        batch.set(
            commentRef,
            mapOf(
                "postId" to postId,
                "authorId" to uid,
                "authorName" to authorName.trim().ifBlank { "طالب" }.take(80),
                "authorTrack" to authorTrack.trim().ifBlank { "بكالوريا" }.take(40),
                "authorRole" to authorRole.name,
                "text" to cleanText,
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.update(
            postRef,
            mapOf(
                "commentCount" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "announcements/$postId/comments")
        Result.failure(e)
    }

    suspend fun deleteComment(postId: String, commentId: String): Result<Unit> = try {
        requireUid()
        val postRef = collection.document(postId)
        val commentRef = postRef.collection("comments").document(commentId)
        db.runTransaction { tx ->
            val postSnap = tx.get(postRef)
            tx.delete(commentRef)
            if (postSnap.exists()) {
                val current = postSnap.getLong("commentCount") ?: 0L
                if (current > 0L) {
                    tx.update(
                        postRef,
                        mapOf(
                            "commentCount" to (current - 1L),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
            }
        }.await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "announcements/$postId/comments/$commentId")
        Result.failure(e)
    }
}
