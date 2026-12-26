package com.example.utils

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Validates and safely launches external web URLs.
 * Rejects non-HTTP(S) schemes (e.g., javascript:, file:, content:, intent:) and malformed hosts.
 */
object SafeUrl {
    fun parseSafeHttpUri(rawUrl: String?, requireHttps: Boolean = false): Uri? {
        val cleaned = rawUrl?.trim().orEmpty()
        if (cleaned.isEmpty() || cleaned.length > 2048) return null
        val uri = runCatching { Uri.parse(cleaned) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase().orEmpty()
        val allowedScheme = if (requireHttps) {
            scheme == "https"
        } else {
            scheme == "https" || scheme == "http"
        }
        if (!allowedScheme) return null
        if (uri.host.isNullOrBlank()) return null
        return uri
    }

    fun isSafeHttpUrl(rawUrl: String?, requireHttps: Boolean = false): Boolean =
        parseSafeHttpUri(rawUrl, requireHttps) != null

    fun openExternalUrl(
        context: Context,
        rawUrl: String?,
        requireHttps: Boolean = false,
    ): Result<Unit> = runCatching {
        val uri = parseSafeHttpUri(rawUrl, requireHttps)
            ?: error("الرابط غير آمن أو غير صالح.")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        context.startActivity(intent)
    }
}
