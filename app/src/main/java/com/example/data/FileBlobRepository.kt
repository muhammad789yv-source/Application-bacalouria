package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil

object FileBlobLimits {
    // 360 KB raw binary -> ~480 KB base64 chars, safely below Firestore's 1 MiB per-document ceiling.
    const val CHUNK_RAW_BYTES = 360_000
    const val MAX_CHUNKS = 200
    const val MAX_TOTAL_BYTES = 52_428_800 // 50 MB safety ceiling for Firestore chunk storage
    const val MAX_VIDEO_SELECTION_BYTES = 5L * 1024L * 1024L * 1024L // 5 GB supported via direct cloud links
    const val MAX_INLINE_BASE64_CHARS = 500_000
    const val MAX_AUDIO_DURATION_SEC = 600L // 10 minutes
    const val UPLOAD_PARALLELISM = 3
    // Buffer used when copying a picked document to disk. Keeps peak memory flat for big PDFs.
    const val STREAM_BUFFER_BYTES = 64 * 1024
}

data class UploadedBlob(
    val blobId: String,
    val name: String,
    val mime: String,
    val sizeBytes: Long,
    val durationSec: Long = 0L,
)

class FileBlobRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private val blobsCollection = db.collection("file_blobs")
    private val blobLocks = ConcurrentHashMap<String, Mutex>()
    private val resolvedCacheFiles = ConcurrentHashMap<String, File>()

    private fun lockFor(blobId: String): Mutex =
        blobLocks.getOrPut(blobId) { Mutex() }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب Google أولاً.")

    suspend fun uploadBytes(
        kind: String, // IMAGE, FILE, AUDIO, BOOK_COVER, BOOK_PDF
        name: String,
        mime: String,
        bytes: ByteArray,
        durationSec: Long = 0L,
        onProgress: (uploadedChunks: Int, totalChunks: Int) -> Unit = { _, _ -> },
    ): Result<UploadedBlob> = withContext(Dispatchers.IO) {
        val blobId = "b_${UUID.randomUUID().toString().replace("-", "").take(24)}"
        try {
            val uid = requireUserId()
            require(bytes.isNotEmpty()) { "الملف المختار فارغ." }
            require(bytes.size <= FileBlobLimits.MAX_TOTAL_BYTES) {
                "حجم الملف (${formatBytes(bytes.size.toLong())}) أكبر من حد الرفع المباشر (50 ميجا). للفيديوهات حتى 5 جيجا استخدم رابط مباشر (Google Drive / YouTube)."
            }

            val totalChunks = ceil(bytes.size.toDouble() / FileBlobLimits.CHUNK_RAW_BYTES.toDouble()).toInt()
            require(totalChunks in 1..FileBlobLimits.MAX_CHUNKS) {
                "عدد أجزاء الملف كبير جداً. يرجى اختيار ملف أصغر أو إرفاق رابط خارجي."
            }

            val cleanName = name.trim().ifBlank { "file.bin" }.take(160)
            val cleanMime = mime.trim().ifBlank { "application/octet-stream" }.take(100)
            require(kind != "FILE" || !isDangerousAttachment(cleanName, cleanMime)) {
                "نوع الملف غير مسموح به لأسباب أمنية."
            }

            val metaRef = blobsCollection.document(blobId)
            val metaPayload = buildMap<String, Any> {
                put("ownerId", uid)
                put("kind", kind)
                put("name", cleanName)
                put("mime", cleanMime)
                put("chunkCount", totalChunks)
                put("totalBytes", bytes.size.toLong())
                if (durationSec > 0L) {
                    put("durationSec", durationSec.coerceIn(0L, 3600L))
                }
                put("createdAt", FieldValue.serverTimestamp())
            }
            metaRef.set(metaPayload).await()

            var uploadedCount = 0
            val indices = (0 until totalChunks).toList()
            for (batch in indices.chunked(FileBlobLimits.UPLOAD_PARALLELISM)) {
                coroutineScope {
                    batch.map { idx ->
                        async {
                            val start = idx * FileBlobLimits.CHUNK_RAW_BYTES
                            val end = minOf(bytes.size, start + FileBlobLimits.CHUNK_RAW_BYTES)
                            val chunkB64 = Base64.encodeToString(bytes, start, end - start, Base64.NO_WRAP)
                            val chunkPayload = mapOf(
                                "ownerId" to uid,
                                "index" to idx,
                                "data" to chunkB64,
                                "createdAt" to FieldValue.serverTimestamp(),
                            )
                            metaRef.collection("chunks").document(idx.toString()).set(chunkPayload).await()
                        }
                    }.awaitAll()
                }
                uploadedCount += batch.size
                onProgress(uploadedCount, totalChunks)
            }

            Result.success(
                UploadedBlob(
                    blobId = blobId,
                    name = cleanName,
                    mime = cleanMime,
                    sizeBytes = bytes.size.toLong(),
                    durationSec = durationSec,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Best-effort cleanup if upload fails partway through
            runCatching { deleteBlob(blobId) }
            handleFirestoreError(e, OperationType.CREATE, "file_blobs/$blobId")
            Result.failure(e)
        }
    }

    suspend fun uploadUri(
        context: Context,
        uri: Uri,
        kind: String,
        displayName: String,
        mime: String,
        onProgress: (uploadedChunks: Int, totalChunks: Int) -> Unit = { _, _ -> },
    ): Result<UploadedBlob> = withContext(Dispatchers.IO) {
        var tempFile: File? = null
        try {
            val uid = requireUserId()
            val cleanName = displayName.trim().ifBlank { "file.bin" }.take(160)
            val cleanMime = mime.trim().ifBlank { "application/octet-stream" }.take(100)
            require(kind != "FILE" || !isDangerousAttachment(cleanName, cleanMime)) {
                "نوع الملف غير مسموح به لأسباب أمنية."
            }

            // Copy the picked document to a temp file first, in small buffers, so a 40 MB PDF
            // never sits in RAM twice. The chunks are then read back from disk one at a time.
            val uploadDir = File(context.cacheDir, "blob_upload").apply { mkdirs() }
            val tmp = File.createTempFile("upload_", ".bin", uploadDir)
            tempFile = tmp
            val sizeBytes = context.contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(FileBlobLimits.STREAM_BUFFER_BYTES)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > FileBlobLimits.MAX_TOTAL_BYTES) {
                            error("حجم الملف أكبر من حد الرفع المباشر للسحابة (50 ميجا). للفيديوهات الكبيرة حتى 5 جيجا ارفعه على Google Drive أو أي استضافة وأضف الرابط وسيعمل داخل التطبيق مباشرة.")
                        }
                        out.write(buf, 0, read)
                    }
                    total
                }
            } ?: error("تعذر قراءة الملف المختار.")

            require(sizeBytes > 0L) { "الملف المختار فارغ." }

            Result.success(
                uploadFileStreaming(
                    uid = uid,
                    kind = kind,
                    name = cleanName,
                    mime = cleanMime,
                    file = tmp,
                    sizeBytes = sizeBytes,
                    durationSec = 0L,
                    onProgress = onProgress,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "file_blobs")
            Result.failure(e)
        } finally {
            tempFile?.let { runCatching { it.delete() } }
        }
    }

    /**
     * Same chunk layout as [uploadBytes], but every chunk is read from [file] on demand,
     * so memory stays at a few hundred KB no matter how big the document is.
     */
    private suspend fun uploadFileStreaming(
        uid: String,
        kind: String,
        name: String,
        mime: String,
        file: File,
        sizeBytes: Long,
        durationSec: Long,
        onProgress: (uploadedChunks: Int, totalChunks: Int) -> Unit,
    ): UploadedBlob {
        val blobId = "b_${UUID.randomUUID().toString().replace("-", "").take(24)}"
        val totalChunks = ceil(sizeBytes.toDouble() / FileBlobLimits.CHUNK_RAW_BYTES.toDouble()).toInt()
        require(totalChunks in 1..FileBlobLimits.MAX_CHUNKS) {
            "عدد أجزاء الملف كبير جداً. يرجى اختيار ملف أصغر أو إرفاق رابط خارجي."
        }

        val metaRef = blobsCollection.document(blobId)
        val metaPayload = buildMap<String, Any> {
            put("ownerId", uid)
            put("kind", kind)
            put("name", name)
            put("mime", mime)
            put("chunkCount", totalChunks)
            put("totalBytes", sizeBytes)
            if (durationSec > 0L) {
                put("durationSec", durationSec.coerceIn(0L, 3600L))
            }
            put("createdAt", FieldValue.serverTimestamp())
        }
        metaRef.set(metaPayload).await()

        try {
            var uploadedCount = 0
            val indices = (0 until totalChunks).toList()
            for (batch in indices.chunked(FileBlobLimits.UPLOAD_PARALLELISM)) {
                coroutineScope {
                    batch.map { idx ->
                        async {
                            val start = idx.toLong() * FileBlobLimits.CHUNK_RAW_BYTES.toLong()
                            val length = minOf(
                                sizeBytes - start,
                                FileBlobLimits.CHUNK_RAW_BYTES.toLong(),
                            ).toInt()
                            val raw = readRange(file, start, length)
                            val chunkB64 = Base64.encodeToString(raw, Base64.NO_WRAP)
                            val chunkPayload = mapOf(
                                "ownerId" to uid,
                                "index" to idx,
                                "data" to chunkB64,
                                "createdAt" to FieldValue.serverTimestamp(),
                            )
                            metaRef.collection("chunks").document(idx.toString()).set(chunkPayload).await()
                        }
                    }.awaitAll()
                }
                uploadedCount += batch.size
                onProgress(uploadedCount, totalChunks)
            }
        } catch (e: Exception) {
            runCatching { deleteBlob(blobId) }
            throw e
        }

        return UploadedBlob(
            blobId = blobId,
            name = name,
            mime = mime,
            sizeBytes = sizeBytes,
            durationSec = durationSec,
        )
    }

    /** Reads exactly [length] bytes at [start] without holding the rest of the file in memory. */
    private fun readRange(file: File, start: Long, length: Int): ByteArray {
        val buffer = ByteArray(length)
        FileInputStream(file).use { stream ->
            stream.channel.position(start)
            var offset = 0
            while (offset < length) {
                val read = stream.read(buffer, offset, length - offset)
                if (read <= 0) break
                offset += read
            }
            require(offset == length) { "تعذر قراءة جزء من الملف المختار." }
        }
        return buffer
    }

    /**
     * Stores freshly uploaded bytes in local cache immediately so previews appear without re-downloading.
     */
    fun preCacheUploadedBlob(context: Context, blobId: String, name: String, bytes: ByteArray) {
        runCatching {
            val cacheDir = blobCacheDir(context)
            val safeBlobId = sanitizeFileName(blobId)
            val safeName = sanitizeFileName(name.ifBlank { "blob_$safeBlobId" })
            val file = resolveConfinedFile(cacheDir, "${safeBlobId}_$safeName")
            file.writeBytes(bytes)
            resolvedCacheFiles[blobId] = file
        }
    }

    /**
     * Deletes any cached files belonging to [blobId] so the next download fetches a clean copy.
     */
    fun invalidateCachedBlob(context: Context, blobId: String) {
        resolvedCacheFiles.remove(blobId)
        runCatching {
            val cacheDir = blobCacheDir(context)
            cacheDir.listFiles()?.forEach { f ->
                if (f.name.startsWith("${blobId}_")) {
                    f.delete()
                }
            }
        }
    }

    suspend fun downloadBlobToCache(
        context: Context,
        blobId: String,
        fileNameHint: String? = null,
        onProgress: (downloadedChunks: Int, totalChunks: Int) -> Unit = { _, _ -> },
    ): Result<File> = withContext(Dispatchers.IO) {
        if (blobId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("معرف الملف غير صالح."))
        }
        lockFor(blobId).withLock {
            try {
                // 1) Fast in-memory hit
                resolvedCacheFiles[blobId]?.let { cached ->
                    if (cached.exists() && cached.length() > 0L) {
                        onProgress(1, 1)
                        return@withContext Result.success(cached)
                    } else {
                        resolvedCacheFiles.remove(blobId)
                    }
                }

                val cacheDir = blobCacheDir(context)
                // 2) Prefix hit on disk (handles hint mismatch like cover_id.jpg vs real filename)
                val existingOnDisk = cacheDir.listFiles()?.firstOrNull { f ->
                    f.isFile && !f.name.endsWith(".tmp") && f.name.startsWith("${blobId}_") && f.length() > 0L
                }
                if (existingOnDisk != null) {
                    resolvedCacheFiles[blobId] = existingOnDisk
                    onProgress(1, 1)
                    return@withContext Result.success(existingOnDisk)
                }

                val safeHint = sanitizeFileName(fileNameHint ?: "blob_$blobId")
                val metaSnap = blobsCollection.document(blobId).get().await()
                if (!metaSnap.exists()) {
                    return@withContext Result.failure(IllegalStateException("الملف غير موجود أو تم حذفه."))
                }
                val expectedName = sanitizeFileName(metaSnap.getString("name") ?: safeHint)
                val safeBlobId = sanitizeFileName(blobId)
                val expectedChunks = (metaSnap.get("chunkCount") as? Number)?.toInt() ?: 0
                val finalFile = resolveConfinedFile(cacheDir, "${safeBlobId}_$expectedName")
                if (finalFile.exists() && finalFile.length() > 0L) {
                    resolvedCacheFiles[blobId] = finalFile
                    onProgress(1, 1)
                    return@withContext Result.success(finalFile)
                }

                val chunksSnap = blobsCollection.document(blobId).collection("chunks").get().await()
                val orderedChunks = chunksSnap.documents
                    .mapNotNull { doc ->
                        val idx = (doc.get("index") as? Number)?.toInt() ?: doc.id.toIntOrNull() ?: return@mapNotNull null
                        val b64 = doc.getString("data") ?: return@mapNotNull null
                        idx to b64
                    }
                    .sortedBy { it.first }

                require(orderedChunks.isNotEmpty()) { "بيانات الملف فارغة أو تالفة." }
                if (expectedChunks > 0 && orderedChunks.size < expectedChunks) {
                    error("بيانات الملف غير مكتملة (${orderedChunks.size}/$expectedChunks). يرجى إعادة رفعه.")
                }

                val tmpFile = File(cacheDir, "${blobId}_${UUID.randomUUID().toString().take(8)}.tmp")
                try {
                    tmpFile.outputStream().buffered().use { out ->
                        orderedChunks.forEachIndexed { i, (_, b64) ->
                            val raw = Base64.decode(b64, Base64.DEFAULT)
                            out.write(raw)
                            onProgress(i + 1, orderedChunks.size)
                        }
                    }
                    require(tmpFile.length() > 0L) { "فشل تجهيز الملف المحمّل." }
                    if (finalFile.exists()) finalFile.delete()
                    val moved = tmpFile.renameTo(finalFile)
                    if (!moved) {
                        tmpFile.copyTo(finalFile, overwrite = true)
                        tmpFile.delete()
                    }
                } finally {
                    if (tmpFile.exists()) runCatching { tmpFile.delete() }
                }

                if (!finalFile.exists() || finalFile.length() <= 0L) {
                    error("تعذر حفظ الملف مؤقتاً على الجهاز.")
                }
                resolvedCacheFiles[blobId] = finalFile
                Result.success(finalFile)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, "file_blobs/$blobId")
                Result.failure(e)
            }
        }
    }

    suspend fun deleteBlob(blobId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (blobId.isBlank()) return@withContext Result.success(Unit)
            resolvedCacheFiles.remove(blobId)
            val ref = blobsCollection.document(blobId)
            val chunks = runCatching { ref.collection("chunks").get().await().documents }.getOrDefault(emptyList())
            for (batch in chunks.chunked(20)) {
                val wb = db.batch()
                batch.forEach { wb.delete(it.reference) }
                runCatching { wb.commit().await() }
            }
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        fun blobCacheDir(context: Context): File =
            File(context.cacheDir, "blob_cache").apply { mkdirs() }

        fun forumMediaCacheDir(context: Context): File =
            File(context.cacheDir, "forum_media").apply { mkdirs() }

        fun calculateCacheSizeBytes(context: Context): Long {
            val dirs = listOf(
                File(context.cacheDir, "blob_cache"),
                File(context.cacheDir, "forum_media"),
            )
            return dirs.sumOf { dir ->
                if (!dir.exists()) 0L
                else dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            }
        }

        fun clearMediaCache(context: Context): Long {
            val before = calculateCacheSizeBytes(context)
            listOf(
                File(context.cacheDir, "blob_cache"),
                File(context.cacheDir, "forum_media"),
            ).forEach { dir ->
                if (dir.exists()) {
                    dir.deleteRecursively()
                }
            }
            return before
        }

        private val BLOCKED_ATTACHMENT_EXTENSIONS = setOf(
            "apk", "apks", "xapk", "aab", "dex", "jar", "so",
            "exe", "msi", "bat", "cmd", "sh", "scr", "com", "ps1", "vbs",
        )

        private val BLOCKED_ATTACHMENT_MIMES = setOf(
            "application/vnd.android.package-archive",
            "application/x-msdownload",
            "application/x-sh",
            "application/java-archive",
            "application/x-dex",
        )

        fun isDangerousAttachment(name: String, mime: String): Boolean {
            val cleanMime = mime.substringBefore(';').trim().lowercase()
            if (cleanMime in BLOCKED_ATTACHMENT_MIMES) return true
            val ext = name.trim().lowercase().substringAfterLast('.', "")
            return ext.isNotEmpty() && ext in BLOCKED_ATTACHMENT_EXTENSIONS
        }

        fun resolveConfinedFile(dir: File, childName: String): File {
            val safeChild = sanitizeFileName(childName)
            val baseCanonical = dir.canonicalFile
            val candidate = File(baseCanonical, safeChild).canonicalFile
            val prefix = baseCanonical.path.trimEnd(File.separatorChar) + File.separator
            require(candidate.path.startsWith(prefix)) { "مسار الملف غير آمن." }
            return candidate
        }

        fun sanitizeFileName(raw: String): String {
            val cleaned = raw.replace(Regex("[^a-zA-Z0-9._\\-\\u0600-\\u06FF ]"), "_")
                .replace(Regex("\\.{2,}"), "_")
                .trim()
                .trimStart('.')
                .take(80)
            return cleaned.ifBlank { "file.bin" }
        }

        fun formatBytes(bytes: Long): String = when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${"%.1f".format(bytes / 1024.0)} KB"
            bytes < 1024L * 1024L * 1024L -> "${"%.2f".format(bytes / (1024.0 * 1024.0))} MB"
            else -> "${"%.2f".format(bytes / (1024.0 * 1024.0 * 1024.0))} GB"
        }
    }
}
