package com.example.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.FileBlobLimits
import com.example.data.FileBlobRepository
import com.example.data.MediaAttachment
import com.example.utils.CrashReporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max

object ForumMediaLimits {
    const val INLINE_RAW_MAX_BYTES = 350_000
    const val MAX_TOTAL_BYTES = FileBlobLimits.MAX_TOTAL_BYTES // 50 MB chunked cloud storage
    const val MAX_AUDIO_DURATION_SEC = FileBlobLimits.MAX_AUDIO_DURATION_SEC // 10 minutes
    const val MAX_BASE64_CHARS = FileBlobLimits.MAX_INLINE_BASE64_CHARS
}

/**
 * Decodes an image Uri safely across Android versions (supports HEIC/WebP/PNG/JPEG + EXIF orientation).
 */
fun decodeSafeBitmapFromUri(
    context: Context,
    uri: Uri,
    maxDimension: Int = 1600,
): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val decoded = runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
                val w = info.size.width.coerceAtLeast(1)
                val h = info.size.height.coerceAtLeast(1)
                val longest = max(w, h)
                if (longest > maxDimension) {
                    val ratio = maxDimension.toFloat() / longest.toFloat()
                    decoder.setTargetSize(
                        (w * ratio).toInt().coerceAtLeast(1),
                        (h * ratio).toInt().coerceAtLeast(1),
                    )
                }
            }
        }.getOrNull()
        if (decoded != null) return decoded
    }

    return runCatching {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
        val maxRaw = max(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxRaw / sample > maxDimension * 2) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            ?: return@runCatching null
        val scaled = scaleDownBitmap(raw, maxDimension)
        if (scaled !== raw) raw.recycle()
        scaled
    }.getOrNull()
}

/**
 * Decodes a local image file safely with ImageDecoder on API 28+ and downsampled BitmapFactory fallback.
 */
fun decodeSafeBitmapFromFile(
    file: File,
    maxDimension: Int = 1024,
): Bitmap? {
    if (!file.exists() || file.length() <= 0L) return null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val decoded = runCatching {
            val source = ImageDecoder.createSource(file)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
                val w = info.size.width.coerceAtLeast(1)
                val h = info.size.height.coerceAtLeast(1)
                val longest = max(w, h)
                if (longest > maxDimension) {
                    val ratio = maxDimension.toFloat() / longest.toFloat()
                    decoder.setTargetSize(
                        (w * ratio).toInt().coerceAtLeast(1),
                        (h * ratio).toInt().coerceAtLeast(1),
                    )
                }
            }
        }.getOrNull()
        if (decoded != null) return decoded
    }

    return runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
            return@runCatching null
        }
        val maxRaw = max(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxRaw / sample > maxDimension * 2) sample *= 2
        val raw = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return@runCatching null
        val scaled = scaleDownBitmap(raw, maxDimension)
        if (scaled !== raw) raw.recycle()
        scaled
    }.getOrNull()
}

suspend fun encodeImageUriToAttachment(
    context: Context,
    uri: Uri,
    blobRepository: FileBlobRepository? = null,
    onProgress: (Float) -> Unit = {},
): Result<MediaAttachment> = withContext(Dispatchers.IO) {
    runCatching {
        CrashReporter.mark(context, "فك الصورة")
        val name = (queryDisplayName(context, uri) ?: "صورة_${System.currentTimeMillis()}.jpg").take(140)
        val scaled = decodeSafeBitmapFromUri(context, uri, maxDimension = 1600)
            ?: error("تعذر قراءة الصورة المختارة. جرّب اختيار صورة أخرى بصيغة JPG أو PNG.")
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
        val bytes = out.toByteArray()
        scaled.recycle()

        if (bytes.size <= ForumMediaLimits.INLINE_RAW_MAX_BYTES) {
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (base64.length <= ForumMediaLimits.MAX_BASE64_CHARS) {
                onProgress(1f)
                return@runCatching MediaAttachment(
                    type = "IMAGE",
                    name = name,
                    mime = "image/jpeg",
                    base64 = base64,
                    sizeBytes = bytes.size.toLong(),
                )
            }
        }

        val repo = blobRepository ?: error("تعذر رفع الصورة عالية الدقة حالياً.")
        CrashReporter.mark(context, "رفع الصورة للسحابة")
        val uploaded = repo.uploadBytes(
            kind = "IMAGE",
            name = name,
            mime = "image/jpeg",
            bytes = bytes,
            onProgress = { done, total ->
                onProgress(if (total > 0) done.toFloat() / total.toFloat() else 1f)
            },
        ).getOrThrow()

        MediaAttachment(
            type = "IMAGE",
            name = uploaded.name,
            mime = uploaded.mime,
            blobId = uploaded.blobId,
            sizeBytes = uploaded.sizeBytes,
        )
    }
}

suspend fun encodeFileUriToAttachment(
    context: Context,
    uri: Uri,
    blobRepository: FileBlobRepository? = null,
    onProgress: (Float) -> Unit = {},
): Result<MediaAttachment> = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver
        val name = (queryDisplayName(context, uri) ?: "ملف_مرفق.pdf").take(140)
        val mime = (resolver.getType(uri) ?: guessMimeFromName(name)).take(100)

        // Read a small head first. If the whole file fits, it can be inlined as base64;
        // otherwise it is streamed to disk and uploaded chunk by chunk without filling RAM.
        val head = resolver.openInputStream(uri)?.use { input ->
            val buf = ByteArray(ForumMediaLimits.INLINE_RAW_MAX_BYTES + 1)
            var off = 0
            while (off < buf.size) {
                val read = input.read(buf, off, buf.size - off)
                if (read <= 0) break
                off += read
            }
            buf.copyOf(off)
        } ?: error("تعذر قراءة الملف المختار.")

        require(head.isNotEmpty()) { "الملف المختار فارغ." }

        if (head.size <= ForumMediaLimits.INLINE_RAW_MAX_BYTES) {
            val base64 = Base64.encodeToString(head, Base64.NO_WRAP)
            if (base64.length <= ForumMediaLimits.MAX_BASE64_CHARS) {
                onProgress(1f)
                return@runCatching MediaAttachment(
                    type = "FILE",
                    name = name,
                    mime = mime,
                    base64 = base64,
                    sizeBytes = head.size.toLong(),
                )
            }
        }

        val repo = blobRepository ?: error("تعذر رفع الملف الكبير حالياً. يمكنك وضع رابط Google Drive.")
        val uploaded = repo.uploadUri(
            context = context,
            uri = uri,
            kind = "FILE",
            displayName = name,
            mime = mime,
            onProgress = { done, total ->
                onProgress(if (total > 0) done.toFloat() / total.toFloat() else 1f)
            },
        ).getOrThrow()

        MediaAttachment(
            type = "FILE",
            name = uploaded.name,
            mime = uploaded.mime,
            blobId = uploaded.blobId,
            sizeBytes = uploaded.sizeBytes,
        )
    }
}

fun buildLinkAttachment(title: String, rawUrl: String): Result<MediaAttachment> = runCatching {
    val cleanUrl = rawUrl.trim()
    require(SafeUrl.isSafeHttpUrl(cleanUrl) && cleanUrl.length <= 800) {
        "الرابط غير صالح — يجب أن يبدأ بـ https:// أو http://"
    }
    val cleanName = title.trim().ifBlank { "ملف / رابط مرفق" }.take(140)
    MediaAttachment(
        type = "FILE",
        name = cleanName,
        mime = "application/pdf",
        url = cleanUrl,
    )
}

/**
 * يفك الصورة المرفقة بحجم معقول بدل الحجم الأصلي.
 * الصورة الكبيرة بتحجز ذاكرة كبيرة، ومع كذا صورة في قائمة المنتدى التطبيق يقف بنفاد الذاكرة،
 * وده اللي كان بيحصل أول ما يترفع مرفق جديد.
 */
fun decodeBase64Bitmap(base64: String?, maxDimension: Int = 1200): Bitmap? {
    if (base64.isNullOrBlank()) return null
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val longest = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        if (longest > 0) {
            while (longest / sample > maxDimension * 2) sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    } catch (_: Exception) {
        null
    }
}

suspend fun openForumAttachmentAsync(
    context: Context,
    attachment: MediaAttachment,
    blobRepository: FileBlobRepository? = null,
    onProgress: (Float) -> Unit = {},
): Result<Unit> = runCatching {
    if (!attachment.url.isNullOrBlank() && attachment.blobId.isNullOrBlank() && attachment.base64.isNullOrBlank()) {
        SafeUrl.openExternalUrl(context, attachment.url).getOrThrow()
        return@runCatching
    }

    if (FileBlobRepository.isDangerousAttachment(attachment.name, attachment.mime)) {
        error("تم حظر فتح هذا الملف لأسباب أمنية (ملف تنفيذي أو حزمة تثبيت).")
    }

    val targetFile: File = if (!attachment.blobId.isNullOrBlank() && blobRepository != null) {
        blobRepository.downloadBlobToCache(
            context = context,
            blobId = attachment.blobId,
            fileNameHint = attachment.name,
            onProgress = { done, total ->
                onProgress(if (total > 0) done.toFloat() / total.toFloat() else 1f)
            },
        ).getOrThrow()
    } else {
        withContext(Dispatchers.IO) {
            val b64 = attachment.base64 ?: error("لا يوجد محتوى للفتح.")
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            val safeName = FileBlobRepository.sanitizeFileName(attachment.name.ifBlank { "attachment.bin" })
            val dir = FileBlobRepository.forumMediaCacheDir(context)
            FileBlobRepository.resolveConfinedFile(dir, safeName).apply { writeBytes(bytes) }
        }
    }

    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", targetFile)
    val safeMime = attachment.mime.ifBlank { "application/octet-stream" }
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, safeMime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(Intent.createChooser(intent, "فتح الملف المرفق"))
}

fun formatDurationSeconds(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val mins = safe / 60L
    val secs = safe % 60L
    return "%d:%02d".format(mins, secs)
}

class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

    fun start(): Result<Unit> = runCatching {
        release()
        val quality = AppPreferences.get(context).state.value.voiceQuality
        val dir = FileBlobRepository.forumMediaCacheDir(context)
        val file = File(dir, "voice_${UUID.randomUUID()}.m4a")
        outputFile = file
        val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        rec.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(quality.bitRate)
            setAudioSamplingRate(quality.sampleRate)
            setMaxDuration((ForumMediaLimits.MAX_AUDIO_DURATION_SEC * 1000L).toInt())
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = rec
        startedAtMs = System.currentTimeMillis()
    }

    suspend fun stopAndEncode(
        blobRepository: FileBlobRepository? = null,
        onProgress: (Float) -> Unit = {},
    ): Result<MediaAttachment> = withContext(Dispatchers.IO) {
        runCatching {
            CrashReporter.mark(context, "إيقاف التسجيل وتجهيزه")
            val rec = recorder ?: error("لا يوجد تسجيل نشط.")
            val file = outputFile ?: error("لم يتم إنشاء ملف الصوت.")
            val elapsedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L)
                .coerceIn(1L, ForumMediaLimits.MAX_AUDIO_DURATION_SEC)
            try {
                rec.stop()
            } catch (_: Exception) {
                file.delete()
                error("التسجيل قصير جداً. اضغط واسجّل لمدة ثانية واحدة على الأقل.")
            } finally {
                rec.release()
                recorder = null
            }
            val bytes = if (file.exists()) file.readBytes() else ByteArray(0)
            file.delete()
            outputFile = null
            require(bytes.isNotEmpty()) { "ملف التسجيل فارغ." }
            val labelName = "تسجيل صوتي (${formatDurationSeconds(elapsedSec)})"

            if (bytes.size <= ForumMediaLimits.INLINE_RAW_MAX_BYTES) {
                val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                if (base64.length <= ForumMediaLimits.MAX_BASE64_CHARS) {
                    onProgress(1f)
                    return@runCatching MediaAttachment(
                        type = "AUDIO",
                        name = labelName,
                        mime = "audio/mp4",
                        base64 = base64,
                        sizeBytes = bytes.size.toLong(),
                        durationSec = elapsedSec,
                    )
                }
            }

            val repo = blobRepository ?: error("تعذر رفع التسجيل الصوتي الطويل حالياً.")
            val uploaded = repo.uploadBytes(
                kind = "AUDIO",
                name = "$labelName.m4a",
                mime = "audio/mp4",
                bytes = bytes,
                durationSec = elapsedSec,
                onProgress = { done, total ->
                    onProgress(if (total > 0) done.toFloat() / total.toFloat() else 1f)
                },
            ).getOrThrow()

            MediaAttachment(
                type = "AUDIO",
                name = labelName,
                mime = uploaded.mime,
                blobId = uploaded.blobId,
                sizeBytes = uploaded.sizeBytes,
                durationSec = elapsedSec,
            )
        }
    }

    fun cancel() {
        try {
            recorder?.stop()
        } catch (_: Exception) {
            // Ignore short stop errors
        }
        release()
        outputFile?.delete()
        outputFile = null
    }

    fun release() {
        try {
            recorder?.release()
        } catch (_: Exception) {
            // Safe cleanup
        }
        recorder = null
    }
}

class VoiceNotePlayer(private val context: Context) {
    private var player: MediaPlayer? = null
    private var currentKey: String? = null

    fun playOrStop(
        key: String,
        base64: String,
        onStateChanged: (playingKey: String?) -> Unit,
    ) {
        if (currentKey == key && player?.isPlaying == true) {
            stop(onStateChanged)
            return
        }
        stop(onStateChanged)
        try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val dir = FileBlobRepository.forumMediaCacheDir(context)
            val file = File(dir, "play_${key.hashCode()}.m4a")
            file.writeBytes(bytes)
            startFromFile(key, file, onStateChanged)
        } catch (_: Exception) {
            stop(onStateChanged)
        }
    }

    fun playOrStopFile(
        key: String,
        file: File,
        onStateChanged: (playingKey: String?) -> Unit,
    ) {
        if (currentKey == key && player?.isPlaying == true) {
            stop(onStateChanged)
            return
        }
        stop(onStateChanged)
        startFromFile(key, file, onStateChanged)
    }

    private fun startFromFile(
        key: String,
        file: File,
        onStateChanged: (playingKey: String?) -> Unit,
    ) {
        try {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener { stop(onStateChanged) }
                setOnErrorListener { _, _, _ ->
                    stop(onStateChanged)
                    true
                }
                prepare()
                start()
            }
            player = mp
            currentKey = key
            onStateChanged(key)
        } catch (_: Exception) {
            stop(onStateChanged)
        }
    }

    fun stop(onStateChanged: ((playingKey: String?) -> Unit)? = null) {
        try {
            player?.stop()
        } catch (_: Exception) {
            // Ignore
        }
        try {
            player?.release()
        } catch (_: Exception) {
            // Ignore
        }
        player = null
        currentKey = null
        onStateChanged?.invoke(null)
    }

    fun release() {
        stop(null)
    }
}

private fun scaleDownBitmap(source: Bitmap, maxDimension: Int): Bitmap {
    val w = source.width
    val h = source.height
    val longest = max(w, h)
    if (longest <= maxDimension) return source
    val ratio = maxDimension.toFloat() / longest.toFloat()
    val targetW = (w * ratio).toInt().coerceAtLeast(1)
    val targetH = (h * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(source, targetW, targetH, true)
}

private fun queryDisplayName(context: Context, uri: Uri): String? = try {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) cursor.getString(idx) else null
        } else {
            null
        }
    }
} catch (_: Exception) {
    null
}

private fun guessMimeFromName(name: String): String {
    val lower = name.lowercase()
    return when {
        lower.endsWith(".pdf") -> "application/pdf"
        lower.endsWith(".png") -> "image/png"
        lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
        lower.endsWith(".doc") -> "application/msword"
        lower.endsWith(".docx") -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        lower.endsWith(".txt") -> "text/plain"
        lower.endsWith(".mp3") -> "audio/mpeg"
        lower.endsWith(".m4a") -> "audio/mp4"
        else -> "*/*"
    }
}
