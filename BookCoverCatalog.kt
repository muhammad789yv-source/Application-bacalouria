package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * أغلفة الفيديوهات اللي جوه كتالوج الموقع.
 *
 * فيديوهات المكتبة اللي الطلبة بيشوفوها موجودة في مجموعة books على السيرفر (kind='video')،
 * والغلاف بييجي في الكتالوج باسم مختصر: cu. التطبيق بيقرأ الكتالوج ده ويحوّله لخريطة
 * (id الفيديو → رابط الغلاف) عشان الكارت يعرض الغلاف الصح من غير ما نغيّر مصدر الفيديوهات.
 *
 * الكتالوج بياخد لحد دقيقة عشان يعرض الغلاف الجديد، فالخريطة بتتقرأ كل شوية ومعاها كاش
 * قصير عشان مانضربش السيرفر مع كل رسمة.
 */
object BookCoverCatalog {

    private const val ENDPOINT = "https://bacalouria-books-bot.vercel.app/api/miniapp"
    private const val CACHE_TTL_MS = 2 * 60 * 1000L

    @Volatile
    private var cached: Map<String, String>? = null

    @Volatile
    private var cachedAt: Long = 0L

    suspend fun covers(forceRefresh: Boolean = false): Map<String, String> = withContext(Dispatchers.IO) {
        val snapshot = cached
        if (!forceRefresh && snapshot != null && System.currentTimeMillis() - cachedAt < CACHE_TTL_MS) {
            return@withContext snapshot
        }
        val fresh = runCatching {
            val connection = (URL("$ENDPOINT?action=catalog").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (connection.responseCode !in 200..299) return@runCatching snapshot.orEmpty()
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                parseCovers(body)
            } finally {
                runCatching { connection.disconnect() }
            }
        }.getOrDefault(snapshot.orEmpty())

        if (fresh.isNotEmpty()) {
            cached = fresh
            cachedAt = System.currentTimeMillis()
        }
        fresh
    }

    /** الكتالوج بيبعت cu مختصر مع كل عنصر؛ بناخد اللي عنده غلاف بس. */
    private fun parseCovers(raw: String): Map<String, String> {
        val root = JSONObject(raw)
        val books = root.optJSONArray("books") ?: return emptyMap()
        val result = HashMap<String, String>()
        for (i in 0 until books.length()) {
            val item = books.optJSONObject(i) ?: continue
            val id = item.optString("id").trim()
            val cover = item.optString("cu").trim()
            if (id.isNotEmpty() && cover.isNotEmpty()) {
                result[id] = cover
            }
        }
        return result
    }
}
