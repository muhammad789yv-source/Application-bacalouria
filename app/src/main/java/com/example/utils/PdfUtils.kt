package com.example.utils

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import com.example.data.LibraryBook

private val DRIVE_FILE_REGEX = Regex("""drive\.google\.com/file/d/([a-zA-Z0-9_-]+)""")
private val DRIVE_ID_PARAM_REGEX = Regex("""[?&]id=([a-zA-Z0-9_-]+)""")

fun normalizePdfDownloadUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    val id = extractDriveFileId(trimmed)
    return if (id != null && "uc?export=download" !in trimmed) {
        "https://drive.google.com/uc?export=download&id=$id"
    } else {
        trimmed
    }
}

fun normalizeCoverImageUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    val id = extractDriveFileId(trimmed)
    return if (id != null) {
        "https://drive.google.com/thumbnail?id=$id&sz=w1000"
    } else {
        trimmed
    }
}

/**
 * Returns ordered candidate URLs to try when loading a book cover image.
 * Google Drive share links often fail with `uc?export=view`, so we try thumbnail and lh3 endpoints first.
 */
fun coverImageCandidateUrls(raw: String?): List<String> {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isBlank() || !isValidHttpUrl(trimmed)) return emptyList()
    val id = extractDriveFileId(trimmed)
    return if (id != null) {
        listOf(
            "https://drive.google.com/thumbnail?id=$id&sz=w1000",
            "https://lh3.googleusercontent.com/d/$id=w1000",
            "https://drive.google.com/uc?export=view&id=$id",
            "https://drive.google.com/uc?export=download&id=$id",
        )
    } else {
        val httpsVariant = if (trimmed.startsWith("http://", ignoreCase = true)) {
            "https://" + trimmed.substring(7)
        } else {
            null
        }
        listOfNotNull(trimmed, httpsVariant).distinct()
    }
}

private fun extractDriveFileId(url: String): String? {
    if ("drive.google.com" !in url && "docs.google.com" !in url) return null
    DRIVE_FILE_REGEX.find(url)?.groupValues?.getOrNull(1)?.let { return it }
    DRIVE_ID_PARAM_REGEX.find(url)?.groupValues?.getOrNull(1)?.let { return it }
    return null
}

fun isValidHttpUrl(url: String): Boolean {
    val trimmed = url.trim().lowercase()
    return trimmed.startsWith("https://") || trimmed.startsWith("http://")
}

fun downloadPdfWithManager(context: Context, title: String, rawUrl: String): Result<Long> = runCatching {
    val directUrl = normalizePdfDownloadUrl(rawUrl)
    require(isValidHttpUrl(directUrl)) { "الرابط غير صالح — يجب أن يبدأ بـ https://" }

    val safeFileName = title
        .replace(Regex("""[\\/:*?"<>|]"""), "_")
        .trim()
        .take(60)
        .ifBlank { "baccalaureate_book" }
        .let { if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf" }

    val request = DownloadManager.Request(Uri.parse(directUrl)).apply {
        setTitle(title.ifBlank { "ملف PDF دراسي" })
        setDescription("جاري تحميل الملزمة من مكتبة متراكم البكالوريا")
        setMimeType("application/pdf")
        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeFileName)
    }

    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    dm.enqueue(request)
}

fun openPdfUrlExternal(context: Context, rawUrl: String): Result<Unit> = runCatching {
    val url = rawUrl.trim()
    require(isValidHttpUrl(url)) { "رابط الملف غير صالح" }
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

fun sharePdfBook(context: Context, book: LibraryBook) {
    val shareText = buildString {
        appendLine("📚 ${book.title}")
        appendLine("المادة: ${book.subject} | ${book.grade}")
        appendLine("السنة: ${book.academicYear} • ${book.term}")
        if (book.description.isNotBlank()) {
            appendLine()
            appendLine(book.description)
        }
        appendLine()
        appendLine("رابط التحميل:")
        append(book.pdfUrl)
        appendLine()
        append("— من مكتبة تطبيق متراكم البكالوريا")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "مشاركة ملف PDF"))
    }
}

fun resolveDocumentDisplayName(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name.removeSuffix(".pdf")
                    }
                }
            }
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.removeSuffix(".pdf")?.ifBlank { null }
        ?: "ملف PDF محلي"
}
