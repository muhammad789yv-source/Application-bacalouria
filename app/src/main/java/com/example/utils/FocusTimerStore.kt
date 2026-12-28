package com.example.utils

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class FocusTimerMode(val labelAr: String, val defaultMinutes: Int) {
    FOCUS("تركيز", 25),
    SHORT_BREAK("استراحة قصيرة", 5),
    LONG_BREAK("استراحة طويلة", 15),
    ;

    companion object {
        fun fromName(name: String?): FocusTimerMode =
            entries.firstOrNull { it.name == name } ?: FOCUS
    }
}

/**
 * حالة مؤقت التركيز محفوظة على الجهاز بوقت نهاية مطلق (endAtMs)
 * حتى يستمر العد بدقة حتى لو أغلق الطالب التطبيق أو أطفأ الشاشة.
 */
object FocusTimerStore {

    private const val FILE = "focus_timer_state"
    private const val KEY_END_AT = "endAtMs"
    private const val KEY_REMAINING_PAUSED = "remainingMsPaused"
    private const val KEY_MINUTES = "minutes"
    private const val KEY_RUNNING = "running"
    private const val KEY_MODE = "mode"
    private const val KEY_SUBJECT = "subject"
    private const val KEY_LESSON = "lesson"
    private const val KEY_LAST_COMPLETED_END_AT = "lastCompletedEndAtMs"
    private const val KEY_PENDING_LOG_READY = "pendingLogReady"
    private const val KEY_PENDING_LOG_SUBJECT = "pendingLogSubject"
    private const val KEY_PENDING_LOG_MINUTES = "pendingLogMinutes"
    private const val KEY_PENDING_LOG_LESSON = "pendingLogLesson"

    data class State(
        val endAtMs: Long = 0L,
        val remainingMsPaused: Long = 25L * 60_000L,
        val minutes: Int = 25,
        val running: Boolean = false,
        val mode: FocusTimerMode = FocusTimerMode.FOCUS,
        val subject: String = "",
        val lesson: String = "",
        val lastCompletedEndAtMs: Long = 0L,
        val pendingLogReady: Boolean = false,
        val pendingLogSubject: String = "",
        val pendingLogMinutes: Long = 0L,
        val pendingLogLesson: String = "",
    ) {
        val totalMs: Long
            get() = (minutes.coerceAtLeast(1) * 60_000L)

        fun effectiveRemainingMs(nowMs: Long = System.currentTimeMillis()): Long =
            if (running && endAtMs > 0L) (endAtMs - nowMs).coerceAtLeast(0L)
            else remainingMsPaused.coerceIn(0L, totalMs.coerceAtLeast(remainingMsPaused))

        fun effectiveElapsedMs(nowMs: Long = System.currentTimeMillis()): Long =
            (totalMs - effectiveRemainingMs(nowMs)).coerceAtLeast(0L)

        fun progress(nowMs: Long = System.currentTimeMillis()): Float {
            val total = totalMs.coerceAtLeast(1L).toFloat()
            return (1f - effectiveRemainingMs(nowMs).toFloat() / total).coerceIn(0f, 1f)
        }
    }

    private val _liveState = MutableStateFlow(State())
    val liveState: StateFlow<State> = _liveState.asStateFlow()

    @Volatile
    private var hydrated = false

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun hydrate(context: Context): State {
        val prefs = prefs(context)
        val defaultMinutes = prefs.getInt(KEY_MINUTES, 25).coerceIn(1, 180)
        val loaded = State(
            endAtMs = prefs.getLong(KEY_END_AT, 0L),
            remainingMsPaused = prefs.getLong(KEY_REMAINING_PAUSED, defaultMinutes * 60_000L)
                .coerceAtLeast(0L),
            minutes = defaultMinutes,
            running = prefs.getBoolean(KEY_RUNNING, false),
            mode = FocusTimerMode.fromName(prefs.getString(KEY_MODE, FocusTimerMode.FOCUS.name)),
            subject = prefs.getString(KEY_SUBJECT, "").orEmpty(),
            lesson = prefs.getString(KEY_LESSON, "").orEmpty(),
            lastCompletedEndAtMs = prefs.getLong(KEY_LAST_COMPLETED_END_AT, 0L),
            pendingLogReady = prefs.getBoolean(KEY_PENDING_LOG_READY, false),
            pendingLogSubject = prefs.getString(KEY_PENDING_LOG_SUBJECT, "").orEmpty(),
            pendingLogMinutes = prefs.getLong(KEY_PENDING_LOG_MINUTES, 0L),
            pendingLogLesson = prefs.getString(KEY_PENDING_LOG_LESSON, "").orEmpty(),
        )
        _liveState.value = loaded
        hydrated = true
        return loaded
    }

    fun load(context: Context): State =
        if (hydrated) _liveState.value else hydrate(context)

    fun save(context: Context, state: State) {
        _liveState.value = state
        hydrated = true
        prefs(context).edit()
            .putLong(KEY_END_AT, state.endAtMs)
            .putLong(KEY_REMAINING_PAUSED, state.remainingMsPaused)
            .putInt(KEY_MINUTES, state.minutes)
            .putBoolean(KEY_RUNNING, state.running)
            .putString(KEY_MODE, state.mode.name)
            .putString(KEY_SUBJECT, state.subject)
            .putString(KEY_LESSON, state.lesson)
            .putLong(KEY_LAST_COMPLETED_END_AT, state.lastCompletedEndAtMs)
            .putBoolean(KEY_PENDING_LOG_READY, state.pendingLogReady)
            .putString(KEY_PENDING_LOG_SUBJECT, state.pendingLogSubject)
            .putLong(KEY_PENDING_LOG_MINUTES, state.pendingLogMinutes)
            .putString(KEY_PENDING_LOG_LESSON, state.pendingLogLesson)
            .apply()
    }

    fun consumePendingSessionLog(context: Context): Triple<String, Long, String?>? {
        val current = load(context)
        if (!current.pendingLogReady || current.pendingLogMinutes <= 0L) return null
        val payload = Triple(
            current.pendingLogSubject.ifBlank { "عام" },
            current.pendingLogMinutes,
            current.pendingLogLesson.ifBlank { null },
        )
        save(
            context,
            current.copy(
                pendingLogReady = false,
                pendingLogSubject = "",
                pendingLogMinutes = 0L,
                pendingLogLesson = "",
            ),
        )
        return payload
    }

    fun clear(context: Context) {
        val fresh = State()
        _liveState.value = fresh
        hydrated = true
        prefs(context).edit().clear().apply()
    }
}
