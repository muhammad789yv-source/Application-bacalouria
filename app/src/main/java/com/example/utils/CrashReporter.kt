package com.example.utils

import android.content.Context
import android.os.Build
import java.io.PrintWriter
import java.io.StringWriter

/**
 * يحتفظ بآخر خطأ أوقف التطبيق، عشان يظهر في شاشة تتبصوّر وتتبعت بدل ما يضيع.
 *
 * مفيش أي بيانات شخصية هنا: اسم الإصدار، نسخة أندرويد، نوع التليفون، وتفاصيل الخطأ.
 */
object CrashReporter {

    private const val PREFS = "crash_reports"
    private const val KEY_TRACE = "last_trace"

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

    fun lastTrace(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TRACE, null)

    fun clear(context: Context) {
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .remove(KEY_TRACE)
                .apply()
        } catch (_: Exception) {
            // تجاهل
        }
    }

    private fun save(context: Context, error: Throwable) {
        val writer = StringWriter()
        error.printStackTrace(PrintWriter(writer))
        val header = buildString {
            append("إصدار التطبيق: ").append(appVersion(context)).append('\n')
            append("أندرويد: ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n")
            append("الجهاز: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n')
            append("وقت الخطأ: ").append(System.currentTimeMillis()).append("\n\n")
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_TRACE, (header + writer.toString()).take(20_000))
            .apply()
    }

    private fun appVersion(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    } catch (_: Exception) {
        "?"
    }
}
