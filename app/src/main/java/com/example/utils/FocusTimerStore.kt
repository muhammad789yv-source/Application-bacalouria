package com.example.utils

import android.content.Context

/**
 * حالة مؤقت التركيز محفوظة على الجهاز بوقت نهاية مطلق (endAtMs).
 */
object FocusTimerStore {

    private const val FILE = "focus_timer_state"
    private const val KEY_END_AT = "endAtMs"
    private const val KEY_MINUTES = "minutes"
    private const val KEY_RUNNING = "running"
    private const val KEY_SUBJECT = "subject"
    private const val KEY_LESSON = "lesson"

    data class State(
        val endAtMs: Long,
        val minutes: Int,
        val running: Boolean,
        val subject: String,
        val lesson: String,
    )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(context: Context): State? {
        val prefs = prefs(context)
        if (!prefs.contains(KEY_END_AT) && !prefs.getBoolean(KEY_RUNNING, false)) return null
        return State(
            endAtMs = prefs.getLong(KEY_END_AT, 0L),
            minutes = prefs.getInt(KEY_MINUTES, 25),
            running = prefs.getBoolean(KEY_RUNNING, false),
            subject = prefs.getString(KEY_SUBJECT, "").orEmpty(),
            lesson = prefs.getString(KEY_LESSON, "").orEmpty(),
        )
    }

    fun save(context: Context, state: State) {
        prefs(context).edit()
            .putLong(KEY_END_AT, state.endAtMs)
            .putInt(KEY_MINUTES, state.minutes)
            .putBoolean(KEY_RUNNING, state.running)
            .putString(KEY_SUBJECT, state.subject)
            .putString(KEY_LESSON, state.lesson)
            .apply()
    }

    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
    }
}
