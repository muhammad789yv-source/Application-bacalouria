package com.example.utils

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class VideoBookmark(
    val id: String,
    val positionMs: Long,
    val note: String,
    val createdAtMs: Long,
)

data class VideoWatchProgress(
    val videoId: String,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val completed: Boolean = false,
    val updatedAtMs: Long = 0L,
    val bookmarks: List<VideoBookmark> = emptyList(),
) {
    val progressFraction: Float
        get() = when {
            completed -> 1f
            durationMs > 0L -> (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }

    val canResume: Boolean
        get() = !completed && positionMs >= MIN_RESUME_MS && (durationMs <= 0L || positionMs < (durationMs * COMPLETE_THRESHOLD).toLong())

    companion object {
        const val MIN_RESUME_MS = 4_000L
        const val COMPLETE_THRESHOLD = 0.94f
    }
}

fun formatVideoTime(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L)) / 1000L
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, mins, secs)
    } else {
        "%02d:%02d".format(mins, secs)
    }
}

/**
 * Device-local store for video resume positions, completed flags, preferred speed,
 * and timestamped study bookmarks (works identically for YouTube and uploaded/direct videos).
 */
class VideoProgressStore private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _progressMap = MutableStateFlow(loadAll())
    val progressMap: StateFlow<Map<String, VideoWatchProgress>> = _progressMap.asStateFlow()

    private val _preferredSpeed = MutableStateFlow(
        prefs.getFloat(KEY_PREFERRED_SPEED, 1.0f).coerceIn(0.5f, 2.0f),
    )
    val preferredSpeed: StateFlow<Float> = _preferredSpeed.asStateFlow()

    private val _preferredQuality = MutableStateFlow(
        prefs.getString(KEY_PREFERRED_QUALITY, DEFAULT_QUALITY_MODE).orEmpty().ifBlank { DEFAULT_QUALITY_MODE },
    )
    val preferredQuality: StateFlow<String> = _preferredQuality.asStateFlow()

    private fun loadAll(): Map<String, VideoWatchProgress> {
        val raw = prefs.getString(KEY_PROGRESS_JSON, null) ?: return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = LinkedHashMap<String, VideoWatchProgress>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val vid = keys.next()
                val obj = root.optJSONObject(vid) ?: continue
                val bmArr = obj.optJSONArray("bookmarks")
                val bookmarks = buildList {
                    if (bmArr != null) {
                        for (i in 0 until bmArr.length()) {
                            val bo = bmArr.optJSONObject(i) ?: continue
                            add(
                                VideoBookmark(
                                    id = bo.optString("id", UUID.randomUUID().toString()),
                                    positionMs = bo.optLong("pos", 0L).coerceAtLeast(0L),
                                    note = bo.optString("note", "").take(MAX_NOTE_LEN),
                                    createdAtMs = bo.optLong("at", 0L),
                                ),
                            )
                        }
                    }
                }.sortedBy { it.positionMs }

                result[vid] = VideoWatchProgress(
                    videoId = vid,
                    positionMs = obj.optLong("pos", 0L).coerceAtLeast(0L),
                    durationMs = obj.optLong("dur", 0L).coerceAtLeast(0L),
                    completed = obj.optBoolean("done", false),
                    updatedAtMs = obj.optLong("updated", 0L),
                    bookmarks = bookmarks,
                )
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun persist(map: Map<String, VideoWatchProgress>) {
        // Keep the most recently updated entries so preferences never grow unbounded
        val trimmed = if (map.size > MAX_TRACKED_VIDEOS) {
            map.entries
                .sortedByDescending { it.value.updatedAtMs }
                .take(MAX_TRACKED_VIDEOS)
                .associate { it.key to it.value }
        } else {
            map
        }

        val root = JSONObject()
        trimmed.forEach { (vid, entry) ->
            val obj = JSONObject()
                .put("pos", entry.positionMs)
                .put("dur", entry.durationMs)
                .put("done", entry.completed)
                .put("updated", entry.updatedAtMs)
            if (entry.bookmarks.isNotEmpty()) {
                val arr = JSONArray()
                entry.bookmarks.forEach { bm ->
                    arr.put(
                        JSONObject()
                            .put("id", bm.id)
                            .put("pos", bm.positionMs)
                            .put("note", bm.note)
                            .put("at", bm.createdAtMs),
                    )
                }
                obj.put("bookmarks", arr)
            }
            root.put(vid, obj)
        }
        prefs.edit().putString(KEY_PROGRESS_JSON, root.toString()).apply()
        _progressMap.value = trimmed
    }

    fun getProgress(videoId: String): VideoWatchProgress? = _progressMap.value[videoId]

    fun savePosition(videoId: String, positionMs: Long, durationMs: Long) {
        if (videoId.isBlank()) return
        val safePos = positionMs.coerceAtLeast(0L)
        val safeDur = durationMs.coerceAtLeast(0L)
        val existing = _progressMap.value[videoId]
        val finalDur = if (safeDur > 0L) safeDur else (existing?.durationMs ?: 0L)
        val isComplete = finalDur > 10_000L && safePos >= (finalDur * VideoWatchProgress.COMPLETE_THRESHOLD).toLong()
        val storedPos = if (isComplete) 0L else safePos

        val updated = (existing ?: VideoWatchProgress(videoId = videoId)).copy(
            positionMs = storedPos,
            durationMs = finalDur,
            completed = isComplete || (existing?.completed == true && safePos < VideoWatchProgress.MIN_RESUME_MS),
            updatedAtMs = System.currentTimeMillis(),
        )
        // Avoid noisy writes for unchanged values
        if (existing != null &&
            existing.completed == updated.completed &&
            kotlin.math.abs(existing.positionMs - updated.positionMs) < 1_000L &&
            existing.durationMs == updated.durationMs
        ) {
            return
        }
        val next = _progressMap.value.toMutableMap()
        next[videoId] = updated
        persist(next)
    }

    fun markCompleted(videoId: String, completed: Boolean) {
        if (videoId.isBlank()) return
        val existing = _progressMap.value[videoId] ?: VideoWatchProgress(videoId = videoId)
        val next = _progressMap.value.toMutableMap()
        next[videoId] = existing.copy(
            positionMs = if (completed) 0L else existing.positionMs,
            completed = completed,
            updatedAtMs = System.currentTimeMillis(),
        )
        persist(next)
    }

    fun resetPosition(videoId: String) {
        if (videoId.isBlank()) return
        val existing = _progressMap.value[videoId] ?: return
        val next = _progressMap.value.toMutableMap()
        next[videoId] = existing.copy(
            positionMs = 0L,
            completed = false,
            updatedAtMs = System.currentTimeMillis(),
        )
        persist(next)
    }

    fun addBookmark(videoId: String, positionMs: Long, note: String): VideoBookmark? {
        if (videoId.isBlank()) return null
        val existing = _progressMap.value[videoId] ?: VideoWatchProgress(videoId = videoId)
        val cleanedNote = note.trim().take(MAX_NOTE_LEN).ifBlank {
            "علامة مرجعية عند ${formatVideoTime(positionMs)}"
        }
        val bm = VideoBookmark(
            id = UUID.randomUUID().toString().take(12),
            positionMs = positionMs.coerceAtLeast(0L),
            note = cleanedNote,
            createdAtMs = System.currentTimeMillis(),
        )
        val merged = (existing.bookmarks + bm)
            .sortedBy { it.positionMs }
            .take(MAX_BOOKMARKS_PER_VIDEO)
        val next = _progressMap.value.toMutableMap()
        next[videoId] = existing.copy(
            bookmarks = merged,
            updatedAtMs = System.currentTimeMillis(),
        )
        persist(next)
        return bm
    }

    fun deleteBookmark(videoId: String, bookmarkId: String) {
        val existing = _progressMap.value[videoId] ?: return
        val filtered = existing.bookmarks.filterNot { it.id == bookmarkId }
        val next = _progressMap.value.toMutableMap()
        next[videoId] = existing.copy(bookmarks = filtered)
        persist(next)
    }

    fun setPreferredSpeed(speed: Float) {
        val safe = speed.coerceIn(0.5f, 2.0f)
        prefs.edit().putFloat(KEY_PREFERRED_SPEED, safe).apply()
        _preferredSpeed.value = safe
    }

    fun setPreferredQuality(qualityId: String) {
        val safe = qualityId.trim().ifBlank { DEFAULT_QUALITY_MODE }
        prefs.edit().putString(KEY_PREFERRED_QUALITY, safe).apply()
        _preferredQuality.value = safe
    }

    companion object {
        private const val PREFS_NAME = "baccalaureate_video_progress"
        private const val KEY_PROGRESS_JSON = "video_progress_json"
        private const val KEY_PREFERRED_SPEED = "preferred_speed"
        private const val KEY_PREFERRED_QUALITY = "preferred_quality"
        const val DEFAULT_QUALITY_MODE = "MAX"
        private const val MAX_NOTE_LEN = 160
        private const val MAX_BOOKMARKS_PER_VIDEO = 40
        private const val MAX_TRACKED_VIDEOS = 200

        @Volatile
        private var instance: VideoProgressStore? = null

        fun get(context: Context): VideoProgressStore =
            instance ?: synchronized(this) {
                instance ?: VideoProgressStore(context).also { instance = it }
            }
    }
}
