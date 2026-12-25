package com.example.utils

import android.content.Context
import android.os.Build
import java.io.PrintWriter
import java.io.StringWriter

/**
 * يسجّل آخر خطأ أوقف التطبيق، وكذلك آخر الخطوات اللي كان بيعملها، عشان نعرف السبب
 * حتى لو النظام قفل التطبيق من غير رسالة خطأ (نفاد ذاكرة أو خطأ في كود النظام).
 *
 * مفيش أي بيانات شخصية هنا: اسم الإصدار، نسخة أندرويد، نوع التليفون، وتفاصيل الخطأ.
 *
 * كل الكتابة هنا بـ commit مش apply، لأن التطبيق بيتقفل فوراً بعد الخطأ وأي كتابة
 * مؤجلة بتضيع.
 */
object CrashReporter {

    private const val PREFS = "crash_reports"
    private const val KEY_TRACE = "last_trace"
    private const val KEY_STEPS = "last_steps"

    /** يتنادى مرة واحدة عند بداية التطبيق. */
    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                save(appContext, error)
            } catch (_: Throwable) {
                // لو الحفظ نفسه فشل، ما نمنعش النظام من معالجة الخطأ.
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /**
     * يسجّل خطوة قبل ما التطبيق يعملها. لو التطبيق قفل بعدها على طول، الخطوة دي
     * هي آخر حاجة محفوظة وهنعرف منها فين المشكلة.
     */
    fun mark(context: Context, step: String) {
        try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val existing = prefs.getString(KEY_STEPS, "").orEmpty()
            val lines = existing.lines().filter { it.isNotBlank() }.toMutableList()
            lines.add("• " + step)
            while (lines.size > 14) {
                lines.removeAt(0)
            }
            prefs.edit().putString(KEY_STEPS, lines.joinToString("\n")).commit()
        } catch (_: Exception) {
            // التسجيل مش أساسي.
        }
    }

    /** العملية خلصت بنجاح: نمسح الخطوات عشان ما تظهرش كأنها توقف. */
    fun clearSteps(context: Context) {
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .remove(KEY_STEPS)
                .commit()
        } catch (_: Exception) {
            // تجاهل
        }
    }

    fun lastTrace(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TRACE, null)

    /** خطوات آخر عملية لم تكتمل — معناها إن التطبيق قفل وهو فيها. */
    fun pendingSteps(context: Context): String? {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_STEPS, null)
        return raw?.takeIf { it.isNotBlank() }
    }

    fun clear(context: Context) {
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .remove(KEY_TRACE)
                .remove(KEY_STEPS)
                .commit()
        } catch (_: Exception) {
            // تجاهل
        }
    }

    private fun save(context: Context, error: Throwable) {
        val writer = StringWriter()
        error.printStackTrace(PrintWriter(writer))
        val steps = pendingSteps(context)
        val header = buildString {
            append("إصدار التطبيق: ").append(appVersion(context)).append('\n')
            append("أندرويد: ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n")
            append("الجهاز: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n')
            append("\n")
            if (steps != null) {
                append("آخر الخطوات:\n").append(steps).append("\n\n")
            }
            append(writer.toString())
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_TRACE, header.take(20_000))
            .commit()
    }

    private fun appVersion(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    } catch (_: Exception) {
        "?"
    }
}
