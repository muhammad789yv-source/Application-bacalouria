package com.example.data

import android.content.Context
import android.content.SharedPreferences
import java.util.Calendar
import java.util.Locale

data class CampSlot(
    val id: String,
    val title: String,
    val startHour24: Int, // 0..23
    val roundCount: Int = 4,
    val isNight: Boolean = false,
    val isDawn: Boolean = false,
) {
    val startLabelAr: String get() = formatHourAr(startHour24)
    val roundLabelsAr: List<String> get() = (0 until roundCount).map { formatHourAr((startHour24 + it) % 24) }
}

data class CampProgressSnapshot(
    val bookedCampIds: Set<String> = emptySet(),
    val completedRoundKeys: Set<String> = emptySet(),
    val dismissedRoundKeys: Set<String> = emptySet(),
    val streakDays: Int = 0,
    val todayRounds: Int = 0,
    val weekRounds: Int = 0,
    val lastActiveDateKey: String = "",
)

/**
 * Local per-user persistence for Study Camp ("المعسكر") bookings, completed rounds,
 * streak days, and weekly XP rounds. Zero fake data — all counters reflect real check-ins.
 */
object CampSchedule {
    val DAILY_CAMPS = listOf(
        CampSlot("dawn", "معسكر الفجر", startHour24 = 5, roundCount = 4, isDawn = true),
        CampSlot("morning", "معسكر الصبح", startHour24 = 10, roundCount = 4),
        CampSlot("afternoon", "معسكر العصر", startHour24 = 14, roundCount = 4),
        CampSlot("maghrib", "معسكر المغرب", startHour24 = 18, roundCount = 4, isNight = true),
        CampSlot("night", "معسكر السهر", startHour24 = 22, roundCount = 4, isNight = true),
    )

    data class LiveCampState(
        val activeCamp: CampSlot?,
        val currentRoundIndex: Int, // 1-based (1..4) when active
        val secondsLeftInRound: Int,
        val roundFractionDone: Float,
        val upcomingCamps: List<Pair<CampSlot, String>>, // camp -> "النهارده X" / "بكرة X"
        val nextCampLabel: String,
        val minutesUntilNextCamp: Int,
        val promptRoundCamp: CampSlot?,
        val promptRoundIndex: Int,
        val promptRoundKey: String,
    )

    fun computeLiveState(nowMillis: Long = System.currentTimeMillis()): LiveCampState {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val second = cal.get(Calendar.SECOND)
        val totalMinutesNow = hour * 60 + minute

        var activeCamp: CampSlot? = null
        var roundIdx = 1
        var secsLeft = 0
        var frac = 0f

        for (camp in DAILY_CAMPS) {
            val startMin = camp.startHour24 * 60
            val endMin = startMin + camp.roundCount * 60
            val adjustedNow = if (camp.startHour24 >= 22 && hour < 2) totalMinutesNow + 24 * 60 else totalMinutesNow
            if (adjustedNow in startMin until endMin) {
                activeCamp = camp
                val elapsedMin = adjustedNow - startMin
                roundIdx = (elapsedMin / 60) + 1
                val elapsedSecInRound = (elapsedMin % 60) * 60 + second
                secsLeft = (3600 - elapsedSecInRound).coerceIn(0, 3600)
                frac = (elapsedSecInRound / 3600f).coerceIn(0f, 1f)
                break
            }
        }

        val upcoming = buildList {
            for (camp in DAILY_CAMPS) {
                if (camp.startHour24 > hour) {
                    val dayWord = if (camp.startHour24 >= 21) "الليلة" else "النهارده"
                    add(camp to "$dayWord ${camp.startLabelAr}")
                }
            }
            for (camp in DAILY_CAMPS) {
                if (camp.startHour24 <= hour && camp.id != activeCamp?.id) {
                    add(camp to "بكرة ${camp.startLabelAr}")
                }
            }
        }

        val nextEntry = upcoming.firstOrNull()
        val minsUntilNext = if (nextEntry != null) {
            val nextStart = nextEntry.first.startHour24 * 60
            val diff = if (nextStart > totalMinutesNow) nextStart - totalMinutesNow else (24 * 60 - totalMinutesNow) + nextStart
            diff.coerceAtLeast(1)
        } else {
            60
        }

        val todayKey = dateKey(nowMillis)
        val promptCamp = activeCamp
        val promptIdx = if (promptCamp != null && roundIdx > 1) roundIdx - 1 else roundIdx
        val promptKey = if (promptCamp != null) "${todayKey}_${promptCamp.id}_r$promptIdx" else ""

        return LiveCampState(
            activeCamp = activeCamp,
            currentRoundIndex = roundIdx,
            secondsLeftInRound = secsLeft,
            roundFractionDone = frac,
            upcomingCamps = upcoming,
            nextCampLabel = nextEntry?.let { "${it.first.title} • ${it.second}" }.orEmpty(),
            minutesUntilNextCamp = minsUntilNext,
            promptRoundCamp = promptCamp,
            promptRoundIndex = promptIdx,
            promptRoundKey = promptKey,
        )
    }

    fun dateKey(millis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun weekKey(millis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return String.format(
            Locale.US,
            "%04d-W%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.WEEK_OF_YEAR),
        )
    }

    fun leagueTitle(weekRounds: Int): Pair<String, Int> = when {
        weekRounds >= 25 -> "دوري الأساطير 👑" to 35
        weekRounds >= 15 -> "دوري الأبطال 🏆" to 25
        weekRounds >= 8 -> "دوري النجوم ⭐" to 15
        weekRounds >= 3 -> "دوري المجتهدين 🔥" to 8
        else -> "دوري البداية 🌱" to 3
    }
}

fun formatHourAr(hour24: Int): String {
    val h = ((hour24 % 24) + 24) % 24
    val period = if (h < 12) "ص" else "م"
    val h12 = when {
        h == 0 -> 12
        h > 12 -> h - 12
        else -> h
    }
    return "$h12:00 $period"
}

class CampStore private constructor(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("bac_camp_prefs_v1", Context.MODE_PRIVATE)

    private fun key(userId: String, suffix: String) = "${userId.ifBlank { "anon" }}_$suffix"

    fun load(userId: String): CampProgressSnapshot {
        val today = CampSchedule.dateKey()
        val week = CampSchedule.weekKey()
        val booked = prefs.getStringSet(key(userId, "booked"), emptySet()).orEmpty().toSet()
        val completed = prefs.getStringSet(key(userId, "completed"), emptySet()).orEmpty().toSet()
        val dismissed = prefs.getStringSet(key(userId, "dismissed"), emptySet()).orEmpty().toSet()
        val lastDate = prefs.getString(key(userId, "last_date"), "").orEmpty()
        val savedStreak = prefs.getInt(key(userId, "streak"), 0)
        val yesterday = CampSchedule.dateKey(System.currentTimeMillis() - 86_400_000L)
        val effectiveStreak = if (lastDate == today || lastDate == yesterday) savedStreak else 0
        val todayRounds = completed.count { it.startsWith("${today}_") }
        val savedWeekKey = prefs.getString(key(userId, "week_key"), "").orEmpty()
        val weekRounds = if (savedWeekKey == week) prefs.getInt(key(userId, "week_rounds"), 0) else 0
        return CampProgressSnapshot(
            bookedCampIds = booked,
            completedRoundKeys = completed,
            dismissedRoundKeys = dismissed,
            streakDays = effectiveStreak,
            todayRounds = todayRounds,
            weekRounds = weekRounds,
            lastActiveDateKey = lastDate,
        )
    }

    fun toggleBooking(userId: String, campId: String): CampProgressSnapshot {
        val current = load(userId).bookedCampIds.toMutableSet()
        if (campId in current) current.remove(campId) else current.add(campId)
        prefs.edit().putStringSet(key(userId, "booked"), current).apply()
        return load(userId)
    }

    fun markRoundCompleted(userId: String, roundKey: String): CampProgressSnapshot {
        if (roundKey.isBlank()) return load(userId)
        val today = CampSchedule.dateKey()
        val week = CampSchedule.weekKey()
        val yesterday = CampSchedule.dateKey(System.currentTimeMillis() - 86_400_000L)
        val snap = load(userId)
        val completed = snap.completedRoundKeys.toMutableSet()
        val isNew = completed.add(roundKey)
        // Trim very old entries so SharedPreferences stays tiny
        val trimmed = completed.toList().takeLast(200).toSet()
        val newStreak = when {
            !isNew -> snap.streakDays
            snap.lastActiveDateKey == today -> snap.streakDays.coerceAtLeast(1)
            snap.lastActiveDateKey == yesterday -> snap.streakDays + 1
            else -> 1
        }
        val newWeekRounds = if (isNew) snap.weekRounds + 1 else snap.weekRounds
        prefs.edit()
            .putStringSet(key(userId, "completed"), trimmed)
            .putString(key(userId, "last_date"), today)
            .putInt(key(userId, "streak"), newStreak)
            .putString(key(userId, "week_key"), week)
            .putInt(key(userId, "week_rounds"), newWeekRounds)
            .apply()
        return load(userId)
    }

    fun dismissRoundPrompt(userId: String, roundKey: String): CampProgressSnapshot {
        if (roundKey.isBlank()) return load(userId)
        val dismissed = load(userId).dismissedRoundKeys.toMutableSet()
        dismissed.add(roundKey)
        prefs.edit().putStringSet(key(userId, "dismissed"), dismissed.toList().takeLast(120).toSet()).apply()
        return load(userId)
    }

    companion object {
        @Volatile
        private var instance: CampStore? = null
        fun get(context: Context): CampStore =
            instance ?: synchronized(this) {
                instance ?: CampStore(context).also { instance = it }
            }
    }
}
