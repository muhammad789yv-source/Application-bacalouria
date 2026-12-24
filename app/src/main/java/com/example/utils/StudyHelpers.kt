package com.example.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.util.Log
import com.example.data.BaccalaureateDefaults
import com.example.data.BacklogLesson
import com.example.data.LessonStatus
import com.example.data.ScheduleItem
import com.example.data.ScheduleStatus
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.max

fun currentEpochDay(): Long {
    val cal = Calendar.getInstance()
    val localMillis = cal.timeInMillis + cal.timeZone.getOffset(cal.timeInMillis)
    return TimeUnit.MILLISECONDS.toDays(localMillis)
}

fun decodeScaledBitmap(context: Context, uri: Uri, maxDimension: Int = 1024): Bitmap? {
    return try {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOptions)
        }
        val origW = boundsOptions.outWidth
        val origH = boundsOptions.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        while (max(origW / sampleSize, origH / sampleSize) > maxDimension) {
            sampleSize *= 2
        }
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOptions)
        }
    } catch (e: Exception) {
        Log.e("ImageDecode", "Failed to decode selected photo", e)
        null
    }
}

fun shareStudyReport(
    context: Context,
    displayName: String,
    track: String,
    lessons: List<BacklogLesson>,
    schedules: List<ScheduleItem>,
) {
    val done = lessons.count { it.statusEnum == LessonStatus.COMPLETED }
    val pending = lessons.filter { it.statusEnum != LessonStatus.COMPLETED }
    val report = buildString {
        appendLine("📊 تقرير متراكم البكالوريا — $displayName ($track)")
        appendLine("الإنجاز: $done من ${lessons.size} درس | المتبقي: ${pending.size} درس")
        if (pending.isNotEmpty()) {
            appendLine("\n📌 أبرز الدروس المتراكمة:")
            pending.take(6).forEach {
                appendLine("• [${it.subject}] ${it.title} (${it.estimatedMinutes} د - ${it.priorityEnum.labelAr})")
            }
        }
        if (schedules.isNotEmpty()) {
            val doneSched = schedules.count { it.statusEnum == ScheduleStatus.DONE }
            appendLine("\n🗓️ الجدول الأسبوعي: $doneSched من ${schedules.size} حصة منجزة")
            schedules.take(5).forEach {
                appendLine("• ${BaccalaureateDefaults.dayName(it.dayOfWeek.toInt())} ${it.startTime}: ${it.subject} — ${it.title}")
            }
        }
        appendLine("\nبرعاية وتطوير: ${BaccalaureateDefaults.DEVELOPER_CREDIT}")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "تقرير متراكم البكالوريا")
        putExtra(Intent.EXTRA_TEXT, report)
    }
    context.startActivity(Intent.createChooser(intent, "مشاركة تقرير المذاكرة"))
}

class ArabicSpeechHelper(context: Context) {
    private var tts: TextToSpeech? = null
    private var isReady = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val res = tts?.setLanguage(Locale.forLanguageTag("ar"))
                isReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }
    }

    fun speak(text: String) {
        if (!isReady) return
        val cleaned = text.replace(Regex("[*_#`•]+"), " ").take(1200)
        tts?.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, "bacc_ai_tts")
    }

    fun stop() {
        tts?.stop()
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
