package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream

/**
 * بيجهّز صورة الغلاف قبل ما تترفع للسيرفر.
 *
 * السيرفر بيقبل png/jpeg/webp بحد أقصى 400 كيلوبايت بعد فك الـ base64، فبنصغّر
 * الصورة هنا الأول: أقصى بعد 1280 بكسل، JPEG جودة 80، ولو لسه أكبر من الحد
 * بننزّل الجودة وبعدها الأبعاد لحد ما تدخل. كله بيحصل على الجهاز، فمفيش رفع
 * لصورة كبيرة وترجع 413.
 */
object CoverImageEncoder {

    const val MAX_DIMENSION = 1280
    const val INITIAL_QUALITY = 80
    /** حد السيرفر بعد فك الـ base64. */
    const val MAX_BYTES = 400_000

    data class EncodedCover(val base64: String, val byteCount: Int)

    fun encode(context: Context, uri: Uri): Result<EncodedCover> = runCatching {
        val original = decodeSampled(context, uri)
            ?: error("مش قادرين نقرا الصورة دي.")
        val scaled = scaleToFit(original, MAX_DIMENSION)
        var quality = INITIAL_QUALITY
        var current = scaled
        var bytes = compress(current, quality)
        while (bytes.size > MAX_BYTES) {
            when {
                quality > 40 -> {
                    quality -= 15
                    bytes = compress(current, quality)
                }
                current.width > 480 && current.height > 480 -> {
                    current = scaleToFit(current, (maxOf(current.width, current.height) * 3) / 4)
                    bytes = compress(current, quality)
                }
                else -> error("الصورة كبيرة جدًا حتى بعد التصغير، جرّب صورة تانية.")
            }
        }
        EncodedCover(
            base64 = Base64.encodeToString(bytes, Base64.NO_WRAP),
            byteCount = bytes.size,
        )
    }

    private fun decodeSampled(context: Context, uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > MAX_DIMENSION * 2 || bounds.outHeight / sample > MAX_DIMENSION * 2) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }
    }

    private fun scaleToFit(source: Bitmap, maxDimension: Int): Bitmap {
        val longest = maxOf(source.width, source.height)
        if (longest <= maxDimension) return source
        val ratio = maxDimension.toFloat() / longest.toFloat()
        val width = (source.width * ratio).toInt().coerceAtLeast(1)
        val height = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, width, height, true)
    }

    private fun compress(bitmap: Bitmap, quality: Int): ByteArray {
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
        return output.toByteArray()
    }
}
