package com.example.utils

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * سجل قصير لتصحيحات «صحّح إجابتي».
 *
 * الغرض إن الطالب يشوف هل مستواه بيتحسن ولا لأ: آخر التصحيحات بدرجاتها محفوظة
 * على الجهاز. مش بنحفظ نص الإجابة كامل، بنحفظ السؤال والدرجة والحكم وتاريخ
 * التصحيح، عشان السجل يفضل صغير ومفيد.
 */
data class GradeHistoryEntry(
    val id: String,
    val question: String,
    val score: Int,
    val maxScore: Int,
    val verdict: String,
    val createdAt: Long,
)

object GradeHistoryStore {

    private const val FILE_NAME = "grade_history.json"
    private const val MAX_ENTRIES = 20

    fun load(context: Context): List<GradeHistoryEntry> = runCatching {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return emptyList()
        val raw = file.readText(Charsets.UTF_8)
        if (raw.isBlank()) return emptyList()
        val array = JSONArray(raw)
        val result = ArrayList<GradeHistoryEntry>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optString("id")
            if (id.isEmpty()) continue
            result.add(
                GradeHistoryEntry(
                    id = id,
                    question = item.optString("q"),
                    score = item.optInt("score"),
                    maxScore = item.optInt("max", 10).takeIf { it > 0 } ?: 10,
                    verdict = item.optString("verdict"),
                    createdAt = item.optLong("at"),
                ),
            )
        }
        result.sortedByDescending { it.createdAt }
    }.getOrDefault(emptyList())

    /** يضيف تصحيح جديد للسجل ويرجّع السجل المحدّث (الأحدث الأول، بحد أقصى ٢٠). */
    fun add(
        context: Context,
        question: String,
        score: Int,
        maxScore: Int,
        verdict: String,
    ): List<GradeHistoryEntry> {
        val entry = GradeHistoryEntry(
            id = UUID.randomUUID().toString().replace("-", "").take(12),
            question = question.trim(),
            score = score,
            maxScore = if (maxScore > 0) maxScore else 10,
            verdict = verdict.trim(),
            createdAt = System.currentTimeMillis(),
        )
        val next = (listOf(entry) + load(context)).take(MAX_ENTRIES)
        save(context, next)
        return next
    }

    fun clear(context: Context) {
        runCatching { File(context.filesDir, FILE_NAME).delete() }
    }

    private fun save(context: Context, entries: List<GradeHistoryEntry>) {
        runCatching {
            val array = JSONArray()
            entries.forEach { entry ->
                array.put(
                    JSONObject().apply {
                        put("id", entry.id)
                        put("q", entry.question)
                        put("score", entry.score)
                        put("max", entry.maxScore)
                        put("verdict", entry.verdict)
                        put("at", entry.createdAt)
                    },
                )
            }
            val target = File(context.filesDir, FILE_NAME)
            val temp = File(context.filesDir, "$FILE_NAME.tmp")
            temp.writeText(array.toString(), Charsets.UTF_8)
            if (target.exists()) target.delete()
            temp.renameTo(target)
        }
    }
}
