package com.example.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

enum class TelegramLinkKind {
    PUBLIC_POST,
    PRIVATE_POST,
}

data class TelegramVideoRef(
    val kind: TelegramLinkKind,
    val channelOrId: String,
    val postId: String,
    val normalizedUrl: String,
    val embedUrl: String,
    val webUrl: String,
) {
    val isPrivate: Boolean get() = kind == TelegramLinkKind.PRIVATE_POST
}

data class TelegramVideoMeta(
    val ref: TelegramVideoRef,
    val directVideoUrl: String = "",
    val thumbnailUrl: String = "",
    val title: String = "",
    val durationLabel: String = "",
    val note: String = "",
)

/**
 * Parses and fetches metadata/stream URLs for public and private Telegram channel video posts.
 * Public posts (`t.me/<channel>/<postId>`) expose an official embed page (`?embed=1`) that
 * often contains a direct playable video URL and poster/caption metadata.
 * Private channel posts (`t.me/c/<internalId>/<postId>`) require member authentication, so
 * they open inside an embedded Telegram WebView inside the app without bypassing privacy.
 */
object TelegramVideoHelper {

    private val PRIVATE_REGEX = Regex(
        """(?:https?://)?(?:t\.me|telegram\.me)/c/(\d+)/(\d+)""",
        RegexOption.IGNORE_CASE,
    )
    private val PUBLIC_REGEX = Regex(
        """(?:https?://)?(?:t\.me|telegram\.me)/(?:s/)?([A-Za-z0-9_]{4,})/(\d+)""",
        RegexOption.IGNORE_CASE,
    )
    private val VIDEO_SRC_REGEX = Regex(
        """<video\b[^>]*\b(?:src|data-src)=["']([^"']+)["']""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val SOURCE_SRC_REGEX = Regex(
        """<source\b[^>]*\b(?:src|data-src)=["']([^"']+)["']""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val TELESCOPE_MP4_REGEX = Regex(
        """https?://[A-Za-z0-9._-]*telesco\.pe/[^\s"'<>\\]+?\.mp4(?:\?[^\s"'<>\\]*)?""",
        RegexOption.IGNORE_CASE,
    )
    private val THUMB_BG_REGEX = Regex(
        """tgme_widget_message_video_thumb[^>]*style=["'][^"']*background-image:url\(['"]?([^'")]+)['"]?\)""",
        RegexOption.IGNORE_CASE,
    )
    private val OG_IMAGE_REGEX = Regex(
        """<meta[^>]*property=["']og:image["'][^>]*content=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE,
    )
    private val OG_TITLE_REGEX = Regex(
        """<meta[^>]*property=["']og:title["'][^>]*content=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE,
    )
    private val MSG_TEXT_REGEX = Regex(
        """<div[^>]*class=["'][^"']*tgme_widget_message_text[^"']*["'][^>]*>(.*?)</div>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val DURATION_REGEX = Regex(
        """<time[^>]*class=["'][^"']*message_video_duration[^"']*["'][^>]*>([^<]+)</time>""",
        RegexOption.IGNORE_CASE,
    )
    private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
    private val RESERVED_PATHS = setOf("s", "c", "addstickers", "share", "joinchat", "iv", "proxy", "socks", "login")

    fun isTelegramUrl(raw: String?): Boolean = parse(raw) != null

    fun parse(raw: String?): TelegramVideoRef? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty()) return null

        PRIVATE_REGEX.find(cleaned)?.let { match ->
            val chatId = match.groupValues[1]
            val postId = match.groupValues[2]
            val url = "https://t.me/c/$chatId/$postId"
            return TelegramVideoRef(
                kind = TelegramLinkKind.PRIVATE_POST,
                channelOrId = chatId,
                postId = postId,
                normalizedUrl = url,
                embedUrl = url,
                webUrl = url,
            )
        }

        PUBLIC_REGEX.find(cleaned)?.let { match ->
            val channel = match.groupValues[1]
            val postId = match.groupValues[2]
            if (channel.lowercase() in RESERVED_PATHS) return null
            val url = "https://t.me/$channel/$postId"
            return TelegramVideoRef(
                kind = TelegramLinkKind.PUBLIC_POST,
                channelOrId = channel,
                postId = postId,
                normalizedUrl = url,
                embedUrl = "https://t.me/$channel/$postId?embed=1&userpic=false",
                webUrl = "https://t.me/s/$channel/$postId",
            )
        }

        return null
    }

    suspend fun fetchMeta(rawUrl: String): Result<TelegramVideoMeta> = withContext(Dispatchers.IO) {
        try {
            val ref = parse(rawUrl)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("رابط تيليجرام غير صالح. مثال: https://t.me/channel/123 أو https://t.me/c/123456/78"),
                )

            if (ref.isPrivate) {
                return@withContext Result.success(
                    TelegramVideoMeta(
                        ref = ref,
                        title = "درس من قناة تيليجرام #${ref.postId}",
                        note = "هذا رابط قناة خاصة — سيتم حفظه وتشغيله داخل مشغل تيليجرام المدمج بالتطبيق (يتطلب تسجيل الدخول بحساب مشترك في القناة).",
                    ),
                )
            }

            val embedHtml = fetchHtml(ref.embedUrl).getOrDefault("")
            val metaFromEmbed = extractFromHtml(ref, embedHtml)

            // If embed didn't expose direct video or text, try public preview page /s/
            val finalMeta = if (metaFromEmbed.directVideoUrl.isBlank() || metaFromEmbed.title.isBlank()) {
                val previewHtml = fetchHtml(ref.webUrl).getOrDefault("")
                if (previewHtml.isNotBlank()) {
                    val scoped = slicePostBlock(previewHtml, "${ref.channelOrId}/${ref.postId}") ?: previewHtml
                    val fallback = extractFromHtml(ref, scoped)
                    metaFromEmbed.copy(
                        directVideoUrl = metaFromEmbed.directVideoUrl.ifBlank { fallback.directVideoUrl },
                        thumbnailUrl = metaFromEmbed.thumbnailUrl.ifBlank { fallback.thumbnailUrl },
                        title = metaFromEmbed.title.ifBlank { fallback.title },
                        durationLabel = metaFromEmbed.durationLabel.ifBlank { fallback.durationLabel },
                    )
                } else {
                    metaFromEmbed
                }
            } else {
                metaFromEmbed
            }

            val note = when {
                finalMeta.directVideoUrl.isNotBlank() ->
                    "تم جلب الفيديو بنجاح! سيعمل مباشرة داخل مشغل التطبيق الاحترافي."
                finalMeta.thumbnailUrl.isNotBlank() || finalMeta.title.isNotBlank() ->
                    "تم جلب بيانات الرسالة من تيليجرام. سيتم تشغيله عبر مشغل تيليجرام المدمج داخل التطبيق."
                else ->
                    "تم التعرف على رابط تيليجرام. إذا لم يبدأ تلقائياً، يمكنك تسجيل الدخول أو تشغيله من داخل عارض التطبيق."
            }

            Result.success(finalMeta.copy(note = note))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractFromHtml(ref: TelegramVideoRef, html: String): TelegramVideoMeta {
        if (html.isBlank()) return TelegramVideoMeta(ref = ref)

        val unescapedHtml = html.replace("\\/", "/")
        val rawVideoUrl = VIDEO_SRC_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?: SOURCE_SRC_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?: TELESCOPE_MP4_REGEX.find(unescapedHtml)?.value
            .orEmpty()
        val directVideoUrl = decodeHtmlEntities(rawVideoUrl)
            .takeIf { it.startsWith("https://") || it.startsWith("http://") }
            .orEmpty()

        val rawThumb = THUMB_BG_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?: OG_IMAGE_REGEX.find(html)?.groupValues?.getOrNull(1)
            .orEmpty()
        val thumbUrl = decodeHtmlEntities(rawThumb)
            .takeIf { it.startsWith("https://") || it.startsWith("http://") }
            .orEmpty()

        val rawMsgText = MSG_TEXT_REGEX.find(html)?.groupValues?.getOrNull(1).orEmpty()
            .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
            .let { HTML_TAG_REGEX.replace(it, "") }
            .let(::decodeHtmlEntities)
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.length >= 2 }
            .orEmpty()

        val ogTitle = OG_TITLE_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?.let(::decodeHtmlEntities)
            ?.trim()
            ?.takeIf { it.length >= 2 && !it.startsWith("Telegram:", ignoreCase = true) }
            .orEmpty()

        val title = rawMsgText.ifBlank { ogTitle }.take(120)
        val duration = DURATION_REGEX.find(html)?.groupValues?.getOrNull(1)?.trim().orEmpty().take(20)

        return TelegramVideoMeta(
            ref = ref,
            directVideoUrl = directVideoUrl,
            thumbnailUrl = thumbUrl,
            title = title,
            durationLabel = duration,
        )
    }

    private fun slicePostBlock(html: String, dataPostKey: String): String? {
        val marker = """data-post="$dataPostKey""""
        val idx = html.indexOf(marker, ignoreCase = true)
        if (idx < 0) return null
        val start = (idx - 200).coerceAtLeast(0)
        val end = (idx + 6000).coerceAtMost(html.length)
        return html.substring(start, end)
    }

    private fun fetchHtml(urlString: String): Result<String> = runCatching {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 12_000
            instanceFollowRedirects = true
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36",
            )
            setRequestProperty("Accept", "text/html,application/xhtml+xml")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buffer = CharArray(8192)
                val sb = StringBuilder()
                var read = reader.read(buffer)
                while (read != -1 && sb.length < 300_000) {
                    sb.append(buffer, 0, read)
                    read = reader.read(buffer)
                }
                sb.toString()
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun decodeHtmlEntities(input: String): String =
        input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#039;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("&#(\\d+);")) { m ->
                m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
            }
}
