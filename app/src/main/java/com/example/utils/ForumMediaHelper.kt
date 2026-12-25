package com.example.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.MediaAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max

object ForumMediaLimits {
    const val MAX_IMAGE_BYTES = 180_000
    const val MAX_FILE_BYTES = 260_000
    const val MAX_AUDIO_DURATION_SEC = 30L
    const val MAX_BASE64_CHARS = 375_000
}

suspend fun encodeImageUriToAttachment(
    context: Context,
    uri: Uri,
): Result<MediaAttachment> = withContext(Dispatchers.IO) {
    runCatching {
        val name = queryDisplayName(context, uri) ?: "صورة_${System.currentTimeMillis()}.jpg"
        val resolver = context.contentResolver

        // Measure image bounds first
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            ?: error("تعذر قراءة الصورة المختارة.")

        val maxRaw = max(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxRaw / sample > 1280) sample *= 2

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            ?: error("تعذر فتح الصورة المختارة.")

        val scaled = scaleDownBitmap(decoded, maxDimension = 880)
        var quality = 70
        var compressedBytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            compressedBytes = out.toByteArray()
            quality -= 12
        } while (compressedBytes.size > ForumMediaLimits.MAX_IMAGE_BYTES && quality >= 28)

        if (scaled !== decoded) decoded.recycle()

        if (compressedBytes.size > ForumMediaLimits.MAX_IMAGE_BYTES) {
            val smaller = scaleDownBitmap(scaled, maxDimension = 600)
            val out = ByteArrayOutputStream()
            smaller.compress(Bitmap.CompressFormat.JPEG, 40, out)
            compressedBytes = out.toByteArray()
            if (smaller !== scaled) smaller.recycle()
        }
        scaled.recycle()

        val base64 = Base64.encodeToString(compressedBytes, Base64.NO_WRAP)
        require(base64.length <= ForumMediaLimits.MAX_BASE64_CHARS) {
            "حجم الصورة كبير جداً. يرجى اختيار صورة أصغر."
        }
        MediaAttachment(
            type = "IMAGE",
            name = name.take(120),
            mime = "image/jpeg",
            base64 = base64,
        )
    }
}

suspend fun encodeFileUriToAttachment(
    context: Context,
    uri: Uri,
): Result<MediaAttachment> = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver
        val name = (queryDisplayName(context, uri) ?: "ملف_مرفق.pdf").take(120)
        val mime = (resolver.getType(uri) ?: guessMimeFromName(name)).take(100)

        val bytes = resolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > ForumMediaLimits.MAX_FILE_BYTES) {
                    error("حجم الملف أكبر من 250 كيلوبايت. للملفات الكبيرة، أرفق رابط Google Drive أو رابط تحميل مباشر بدلاً من الرفع المباشر.")
                }
                out.write(buf, 0, read)
            }
            out.toByteArray()
        } ?: error("تعذر قراءة الملف المختار.")

        require(bytes.isNotEmpty()) { "الملف المختار فارغ." }
        val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        require(base64.length <= ForumMediaLimits.MAX_BASE64_CHARS) {
            "حجم الملف كبير جداً. يرجى إرفاق رابط خارجي (مثل Google Drive)."
        }

        MediaAttachment(
            type = "FILE",
            name = name,
            mime = mime,
            base64 = base64,
        )
    }
}

fun buildLinkAttachment(title: String, rawUrl: String): Result<MediaAttachment> = runCatching {
    val cleanUrl = rawUrl.trim()
    require(cleanUrl.startsWith("https://") || cleanUrl.startsWith("http://")) {
        "الرابط يجب أن يبدأ بـ https:// أو http://"
    }
    require(cleanUrl.length <= 800) { "الرابط طويل جداً." }
    val cleanName = title.trim().ifBlank { "ملف / رابط مرفق" }.take(120)
    MediaAttachment(
        type = "FILE",
        name = cleanName,
        mime = "application/pdf",
        url = cleanUrl,
    )
}

fun decodeBase64Bitmap(base64: String?): Bitmap? {
    if (base64.isNullOrBlank()) return null
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}

fun openForumAttachment(context: Context, attachment: MediaAttachment): Result<Unit> = runCatching {
    if (!attachment.url.isNullOrBlank()) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(attachment.url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return@runCatching
    }
    val b64 = attachment.base64 ?: error("لا يوجد محتوى للفتح.")
    val bytes = Base64.decode(b64, Base64.DEFAULT)
    val safeName = attachment.name
        .replace(Regex("[^a-zA-Z0-9._\\-\\u0600-\\u06FF ]"), "_")
        .trim()
        .ifBlank { "attachment.bin" }
    val dir = File(context.cacheDir, "forum_media").apply { mkdirs() }
    val targetFile = File(dir, safeName)
    targetFile.writeBytes(bytes)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", targetFile)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, attachment.mime.ifBlank { "*/*" })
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
        val dir = File(context.cacheDir, "forum_media").apply { mkdirs() }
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
            setAudioEncodingBitRate(24_000)
            setAudioSamplingRate(16_000)
            setMaxDuration((ForumMediaLimits.MAX_AUDIO_DURATION_SEC * 1000L).toInt())
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = rec
        startedAtMs = System.currentTimeMillis()
    }

    suspend fun stopAndEncode(): Result<MediaAttachment> = withContext(Dispatchers.IO) {
        runCatching {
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
            require(bytes.size <= ForumMediaLimits.MAX_FILE_BYTES) {
                "التسجيل الصوتي طويل جداً. الحد الأقصى 30 ثانية."
            }
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            MediaAttachment(
                type = "AUDIO",
                name = "تسجيل صوتي (${formatDurationSeconds(elapsedSec)})",
                mime = "audio/mp4",
                base64 = base64,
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
            val dir = File(context.cacheDir, "forum_media").apply { mkdirs() }
            val file = File(dir, "play_${key.hashCode()}.m4a")
            file.writeBytes(bytes)
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stop(onStateChanged)
                }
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
