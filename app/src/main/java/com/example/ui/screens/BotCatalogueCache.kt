package com.example.ui.screens

import android.content.Context
import java.io.File

/**
 * نسخة محفوظة على الجهاز من كتالوج «بوتي».
 *
 * الكتالوج كان بيتقرأ من النت كل مرة التطبيق يفتح، فأول ما النت يضعف أو يتقطع كان
 * القسم بيفضل فاضي أو بيلف على الفاضي. بنحفظ آخر نسخة سليمة على الجهاز، والقسم
 * بيفتح بيها على طول، وبعدين يحدّثها في الخلفية أول ما النت يرجع.
 *
 * الملف نص JSON زي ما السيرفر رجّعه بالظبط، عشان لو شكل البيانات اتغيّر القراءة
 * تفشل بهدوء وبنرجع نطلب الكتالوج من النت من جديد.
 */
internal object BotCatalogueCache {

    private const val FILE_NAME = "bot_catalogue_cache.json"

    /** آخر نسخة محفوظة، ووقت حفظها. */
    data class Snapshot(val raw: String, val savedAt: Long)

    fun read(context: Context): Snapshot? {
        return runCatching {
            val file = File(context.filesDir, FILE_NAME)
            if (!file.exists()) return null
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) return null
            Snapshot(raw = raw, savedAt = file.lastModified())
        }.getOrNull()
    }

    fun write(context: Context, raw: String) {
        if (raw.isBlank()) return
        runCatching {
            val directory = context.filesDir
            val file = File(directory, FILE_NAME)
            // بنكتب في ملف مؤقت الأول وبعدين نستبدل، عشان لو التطبيق اتقفل في النص
            // النسخة القديمة تفضل سليمة.
            val temp = File(directory, "$FILE_NAME.tmp")
            temp.writeText(raw, Charsets.UTF_8)
            if (file.exists()) file.delete()
            temp.renameTo(file)
        }
    }

    fun clear(context: Context) {
        runCatching { File(context.filesDir, FILE_NAME).delete() }
    }

    /** عمر النسخة المحفوظة بصيغة مقروءة: «دلوقتي» / «من ٥ دقايق» / «من يومين». */
    fun ageLabel(savedAt: Long, now: Long = System.currentTimeMillis()): String {
        if (savedAt <= 0L) return ""
        val minutes = (now - savedAt).coerceAtLeast(0L) / 60_000L
        return when {
            minutes < 1L -> "دلوقتي"
            minutes < 60L -> "من $minutes دقيقة"
            minutes < 60L * 24L -> "من ${minutes / 60L} ساعة"
            else -> "من ${minutes / (60L * 24L)} يوم"
        }
    }
}
