package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Firestore repository for the `study_videos` collection.
 * All queries and writes align strictly with deployed `firestore.rules`.
 */
class VideoRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private val videosCollection = db.collection("study_videos")

    private fun requireUid(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب Google أولاً.")

    /**
     * Streams study videos permitted by security rules:
     * - Admins see all videos (published & hidden).
     * - Students receive published videos (and any of their own hidden uploads merged in).
     */
    fun observeVideos(isAdmin: Boolean, currentUserId: String): Flow<List<StudyVideo>> = callbackFlow {
        if (isAdmin) {
            val reg = videosCollection.addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "study_videos")
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { doc ->
                        doc.toObject(StudyVideo::class.java)?.copy(id = doc.id)
                    }
                    ?.sortedByDescending { it.createdAt?.seconds ?: 0L }
                    .orEmpty()
                trySend(list)
            }
            awaitClose { reg.remove() }
        } else {
            var publishedVideos: List<StudyVideo> = emptyList()
            var myVideos: List<StudyVideo> = emptyList()

            fun emitMerged() {
                val merged = (publishedVideos + myVideos)
                    .distinctBy { it.id }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                trySend(merged)
            }

            val pubReg = videosCollection
                .whereEqualTo("published", true)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleFirestoreError(err, OperationType.LIST, "study_videos(published)")
                        close(err)
                        return@addSnapshotListener
                    }
                    publishedVideos = snap?.documents
                        ?.mapNotNull { doc ->
                            doc.toObject(StudyVideo::class.java)?.copy(id = doc.id)
                        }
                        .orEmpty()
                    emitMerged()
                }

            val mineReg = if (currentUserId.isNotBlank()) {
                videosCollection
                    .whereEqualTo("createdBy", currentUserId)
                    .addSnapshotListener { snap, err ->
                        if (err != null) {
                            // Keep showing published videos if secondary query fails
                            return@addSnapshotListener
                        }
                        myVideos = snap?.documents
                            ?.mapNotNull { doc ->
                                doc.toObject(StudyVideo::class.java)?.copy(id = doc.id)
                            }
                            .orEmpty()
                        emitMerged()
                    }
            } else {
                null
            }

            awaitClose {
                pubReg.remove()
                mineReg?.remove()
            }
        }
    }

    suspend fun createOrUpdateVideo(
        videoId: String? = null,
        title: String,
        subject: String,
        grade: String,
        term: String,
        description: String,
        sourceType: String,
        videoUrl: String,
        videoBlobId: String?,
        youtubeId: String?,
        thumbnailUrl: String?,
        fileSizeLabel: String?,
        durationLabel: String,
        published: Boolean,
        createdByName: String,
    ): Result<String> = try {
        val uid = requireUid()
        val cleanTitle = title.trim().take(140)
        require(cleanTitle.length >= 2) { "عنوان الفيديو قصير جداً (حرفان على الأقل)." }
        val cleanSubject = subject.trim().ifBlank { "عام" }.take(50)
        val cleanGrade = LibraryDefaults.normalizeGrade(grade.ifBlank { "تانية بكالوريا" }).take(60)
        val cleanTerm = term.trim().ifBlank { "الترم الأول" }.take(40)
        val cleanDesc = description.trim().take(800)
        val cleanType = when (sourceType) {
            "YOUTUBE", "DIRECT_URL", "UPLOADED", "TELEGRAM" -> sourceType
            else -> "YOUTUBE"
        }
        val cleanYtId = youtubeId?.trim().orEmpty().take(32)
        val rawVideoUrl = videoUrl.trim().take(800)
        val cleanVideoUrl = when {
            cleanType == "YOUTUBE" && cleanYtId.isNotEmpty() ->
                YouTubeUrlHelper.watchUrl(cleanYtId)
            rawVideoUrl.isNotEmpty() ->
                normalizeDirectVideoUrl(rawVideoUrl)
            else -> rawVideoUrl
        }
        val cleanBlobId = videoBlobId?.trim().orEmpty().take(128)
        require(cleanVideoUrl.isNotEmpty() || cleanBlobId.isNotEmpty()) {
            "يرجى إضافة رابط فيديو صالح أو رفع ملف فيديو من الجهاز."
        }
        val cleanThumb = thumbnailUrl?.trim().orEmpty().take(800).let { raw ->
            when {
                raw.startsWith("http://") || raw.startsWith("https://") -> raw
                cleanType == "YOUTUBE" && cleanYtId.isNotEmpty() ->
                    "https://img.youtube.com/vi/$cleanYtId/hqdefault.jpg"
                else -> ""
            }
        }
        val cleanSize = fileSizeLabel?.trim().orEmpty().take(30)
        val cleanDuration = durationLabel.trim().take(20)
        val cleanAuthorName = createdByName.trim().ifBlank { "طالب" }.take(80)

        val payload = buildMap<String, Any> {
            put("title", cleanTitle)
            put("subject", cleanSubject)
            put("grade", cleanGrade)
            put("term", cleanTerm)
            put("description", cleanDesc)
            put("sourceType", cleanType)
            put("videoUrl", cleanVideoUrl)
            if (cleanBlobId.isNotEmpty()) put("videoBlobId", cleanBlobId)
            if (cleanYtId.isNotEmpty()) put("youtubeId", cleanYtId)
            if (cleanThumb.isNotEmpty()) put("thumbnailUrl", cleanThumb)
            if (cleanSize.isNotEmpty()) put("fileSizeLabel", cleanSize)
            put("durationLabel", cleanDuration)
            put("published", published)
            put("updatedAt", FieldValue.serverTimestamp())
        }

        val writeAction: suspend () -> String = {
            if (videoId.isNullOrBlank()) {
                val docRef = videosCollection.document()
                val createPayload = payload + mapOf(
                    "viewsCount" to 0L,
                    "likedBy" to emptyList<String>(),
                    "createdBy" to uid,
                    "createdByName" to cleanAuthorName,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(createPayload).await()
                docRef.id
            } else {
                videosCollection.document(videoId).update(payload).await()
                videoId
            }
        }

        val savedId = try {
            writeAction()
        } catch (firstErr: com.google.firebase.firestore.FirebaseFirestoreException) {
            if (firstErr.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                firstErr.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.UNAUTHENTICATED ||
                firstErr.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.UNAVAILABLE
            ) {
                runCatching { auth.currentUser?.getIdToken(true)?.await() }
                writeAction()
            } else {
                throw firstErr
            }
        }
        Result.success(savedId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, if (videoId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, "study_videos")
        Result.failure(e)
    }

    /** يحدّث غلاف الفيديو بس (فاضي = مسح الغلاف) — بيستخدمه رفع الغلاف بعد ما السيرفر يرجّع الرابط. */
    suspend fun setThumbnailUrl(videoId: String, url: String): Result<Unit> = try {
        val raw = url.trim().take(800)
        val safeUrl = when {
            raw.isEmpty() -> ""
            raw.startsWith("https://", ignoreCase = true) || raw.startsWith("http://", ignoreCase = true) -> raw
            else -> "https://$raw"
        }
        val payload = mapOf(
            "thumbnailUrl" to safeUrl,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        videosCollection.document(videoId).update(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "study_videos")
        Result.failure(e)
    }

    /** ينقل درس لوحدة (أو يشيله منها) ويحدد ترتيبه جواها. */
    suspend fun setLessonPlacement(videoId: String, unitId: String?, order: Int): Result<Unit> = try {
        val payload = mapOf(
            "unitId" to if (unitId.isNullOrBlank()) FieldValue.delete() else unitId,
            "order" to order,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        videosCollection.document(videoId).update(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "study_videos")
        Result.failure(e)
    }

    /** ترتيب جديد لمجموعة دروس داخل نفس الوحدة في عملية واحدة (Atomic Batch). */
    suspend fun applyLessonOrder(ordered: List<StudyVideo>): Result<Unit> = try {
        if (ordered.isNotEmpty()) {
            ordered.mapIndexed { index, lesson -> lesson to index }.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (lesson, index) ->
                    val ref = videosCollection.document(lesson.id)
                    val payload = mapOf(
                        "unitId" to if (lesson.unitId.isNullOrBlank()) FieldValue.delete() else lesson.unitId,
                        "order" to index,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    batch.update(ref, payload)
                }
                batch.commit().await()
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "study_videos")
        Result.failure(e)
    }

    companion object {
        private val DRIVE_FILE_ID_REGEX = Regex("drive\\.google\\.com/file/d/([a-zA-Z0-9_-]{10,})")
        private val DRIVE_OPEN_ID_REGEX = Regex("drive\\.google\\.com/(?:open|uc)\\?(?:.*&)?id=([a-zA-Z0-9_-]{10,})")

        /**
         * يحوّل روابط Google Drive إلى رابط تشغيل مباشر داخل مشغل التطبيق (مفيد لفيديوهات حتى 5 جيجا).
         */
        fun normalizeDirectVideoUrl(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            val lower = trimmed.lowercase()
            require(
                !lower.startsWith("javascript:") &&
                    !lower.startsWith("data:") &&
                    !lower.startsWith("file:") &&
                    !lower.startsWith("ftp:"),
            ) {
                "صيغة رابط الفيديو غير مدعومة أو غير آمنة — استخدم رابط يبدأ بـ https://"
            }
            val withScheme = if (lower.startsWith("http://") || lower.startsWith("https://")) trimmed else "https://$trimmed"
            val driveId = DRIVE_FILE_ID_REGEX.find(withScheme)?.groupValues?.getOrNull(1)
                ?: DRIVE_OPEN_ID_REGEX.find(withScheme)?.groupValues?.getOrNull(1)
            return if (!driveId.isNullOrBlank()) {
                "https://drive.usercontent.google.com/download?id=$driveId&export=download&confirm=t"
            } else {
                withScheme
            }
        }
    }

    suspend fun toggleLike(videoId: String, currentlyLiked: Boolean): Result<Unit> = try {
        val uid = requireUid()
        val updateOp = if (currentlyLiked) FieldValue.arrayRemove(uid) else FieldValue.arrayUnion(uid)
        videosCollection.document(videoId).update(
            mapOf(
                "likedBy" to updateOp,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "study_videos/$videoId")
        Result.failure(e)
    }

    suspend fun incrementViews(videoId: String): Result<Unit> = try {
        requireUid()
        videosCollection.document(videoId).update(
            mapOf(
                "viewsCount" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Non-critical telemetry; avoid crashing playback on view bump failure
        Result.failure(e)
    }

    suspend fun togglePublished(videoId: String, published: Boolean): Result<Unit> = try {
        requireUid()
        videosCollection.document(videoId).update(
            mapOf(
                "published" to published,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "study_videos/$videoId")
        Result.failure(e)
    }

    suspend fun deleteVideo(
        videoId: String,
        videoBlobId: String?,
        blobRepository: FileBlobRepository?,
    ): Result<Unit> = try {
        requireUid()
        videosCollection.document(videoId).delete().await()
        if (!videoBlobId.isNullOrBlank() && blobRepository != null) {
            runCatching { blobRepository.deleteBlob(videoBlobId) }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "study_videos/$videoId")
        Result.failure(e)
    }
}
