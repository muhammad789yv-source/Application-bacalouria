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
 * Cloud-synced repository for personal Saved Vault notes (`users/{uid}/saved_notes/{noteId}`).
 * Strictly scoped to the authenticated owner and paired 1:1 with `firestore.rules`.
 */
class SavedNotesRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUid(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب Google أولاً.")

    private fun notesCollection(uid: String) =
        db.collection("users").document(uid).collection("saved_notes")

    fun observeNotes(uid: String): Flow<List<SavedNote>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = notesCollection(uid)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "users/$uid/saved_notes")
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { doc ->
                        doc.toObject(SavedNote::class.java)?.copy(id = doc.id)
                    }
                    ?.sortedWith(
                        compareByDescending<SavedNote> { it.pinned }
                            .thenByDescending { it.updatedAt?.seconds ?: 0L },
                    )
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createNote(
        type: String,
        title: String,
        body: String,
        subject: String,
        mediaBlobId: String? = null,
        mediaMime: String? = null,
        mediaName: String? = null,
        mediaDurationSec: Long = 0L,
        mediaSizeBytes: Long = 0L,
        pinned: Boolean = false,
    ): Result<String> = try {
        val uid = requireUid()
        val cleanType = when (type) {
            "TEXT", "IMAGE", "VOICE" -> type
            else -> "TEXT"
        }
        val cleanTitle = title.trim().take(140)
        val cleanBody = body.trim().take(12000)
        val cleanSubject = subject.trim().ifBlank { "عام" }.take(50)
        val cleanBlobId = mediaBlobId?.trim().orEmpty().take(128)
        val cleanMime = mediaMime?.trim().orEmpty().take(100)
        val cleanName = mediaName?.trim().orEmpty().take(160)

        if (cleanType == "TEXT") {
            require(cleanTitle.isNotEmpty() || cleanBody.isNotEmpty()) {
                "اكتب عنواناً أو نصاً للملاحظة أولاً."
            }
        } else {
            require(cleanBlobId.isNotEmpty()) {
                "تعذر حفظ الملف المرفق. يرجى المحاولة مجدداً."
            }
        }

        val docRef = notesCollection(uid).document()
        val payload = buildMap<String, Any> {
            put("userId", uid)
            put("type", cleanType)
            put("title", cleanTitle)
            put("body", cleanBody)
            put("subject", cleanSubject)
            if (cleanBlobId.isNotEmpty()) put("mediaBlobId", cleanBlobId)
            if (cleanMime.isNotEmpty()) put("mediaMime", cleanMime)
            if (cleanName.isNotEmpty()) put("mediaName", cleanName)
            if (mediaDurationSec > 0L) put("mediaDurationSec", mediaDurationSec.coerceIn(0L, 3600L))
            if (mediaSizeBytes > 0L) put("mediaSizeBytes", mediaSizeBytes.coerceIn(0L, 52_428_800L))
            put("pinned", pinned)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
        docRef.set(payload).await()
        Result.success(docRef.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/saved_notes")
        Result.failure(e)
    }

    suspend fun updateNote(
        noteId: String,
        title: String,
        body: String,
        subject: String,
        pinned: Boolean,
    ): Result<Unit> = try {
        val uid = requireUid()
        val cleanTitle = title.trim().take(140)
        val cleanBody = body.trim().take(12000)
        val cleanSubject = subject.trim().ifBlank { "عام" }.take(50)
        notesCollection(uid).document(noteId).update(
            mapOf(
                "title" to cleanTitle,
                "body" to cleanBody,
                "subject" to cleanSubject,
                "pinned" to pinned,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/saved_notes/$noteId")
        Result.failure(e)
    }

    suspend fun togglePin(noteId: String, pinned: Boolean): Result<Unit> = try {
        val uid = requireUid()
        notesCollection(uid).document(noteId).update(
            mapOf(
                "pinned" to pinned,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/saved_notes/$noteId")
        Result.failure(e)
    }

    suspend fun deleteNote(
        noteId: String,
        mediaBlobId: String?,
        blobRepository: FileBlobRepository?,
    ): Result<Unit> = try {
        val uid = requireUid()
        notesCollection(uid).document(noteId).delete().await()
        if (!mediaBlobId.isNullOrBlank() && blobRepository != null) {
            runCatching { blobRepository.deleteBlob(mediaBlobId) }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/saved_notes/$noteId")
        Result.failure(e)
    }
}
