package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Device-local profile avatar store backed by app-private storage (`filesDir/avatars/`).
 * Uses zero-permission Android Photo Picker URIs and safely downscales images to <= 512px JPEG.
 */
object LocalAvatarStore {
    private const val DIR_NAME = "avatars"
    private const val MAX_DIM = 512
    private const val JPEG_QUALITY = 86

    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    private fun safeKey(userId: String): String {
        val cleaned = userId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(64)
        return cleaned.ifBlank { "default_user" }
    }

    fun avatarFile(context: Context, userId: String): File {
        val dir = File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }
        return File(dir, "${safeKey(userId)}.jpg")
    }

    fun loadAvatarBitmap(context: Context, userId: String): Bitmap? {
        val file = avatarFile(context, userId)
        if (!file.exists() || file.length() == 0L) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    suspend fun saveAvatarFromUri(
        context: Context,
        userId: String,
        sourceUri: Uri,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.applicationContext.contentResolver
            // Decode bounds first to prevent OOM on high-resolution gallery photos
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            require(boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
                "تعذر قراءة الصورة المختارة."
            }

            var sampleSize = 1
            while (max(boundsOpts.outWidth / sampleSize, boundsOpts.outHeight / sampleSize) > MAX_DIM * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val raw = resolver.openInputStream(sourceUri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: error("تعذر فتح الصورة.")

            val largest = max(raw.width, raw.height)
            val scaled = if (largest > MAX_DIM) {
                val ratio = MAX_DIM.toFloat() / largest.toFloat()
                val nw = max(1, (raw.width * ratio).roundToInt())
                val nh = max(1, (raw.height * ratio).roundToInt())
                Bitmap.createScaledBitmap(raw, nw, nh, true).also {
                    if (it !== raw) raw.recycle()
                }
            } else {
                raw
            }

            val dest = avatarFile(context, userId)
            val temp = File(dest.parentFile, "${dest.name}.tmp")
            FileOutputStream(temp).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            scaled.recycle()
            if (dest.exists()) dest.delete()
            check(temp.renameTo(dest)) { "تعذر حفظ صورة الحساب." }
            _revision.value = System.currentTimeMillis()
            dest
        }
    }

    fun clearAvatar(context: Context, userId: String) {
        val file = avatarFile(context, userId)
        if (file.exists()) {
            runCatching { file.delete() }
            _revision.value = System.currentTimeMillis()
        }
    }
}
