package com.example.utils

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.example.data.LibraryBook
import java.io.File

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

fun isValidHttpUrl(url: String): Boolean = SafeUrl.isSafeHttpUrl(url)

fun downloadPdfWithManager(context: Context, title: String, rawUrl: String): Result<Long> = runCatching {
    val directUrl = normalizePdfDownloadUrl(rawUrl)
    val safeUri = SafeUrl.parseSafeHttpUri(directUrl)
        ?: throw IllegalArgumentException("الرابط غير صالح — يجب أن يبدأ بـ https://")

    val safeFileName = title
        .replace(Regex("""[\\/:*?"<>|]"""), "_")
        .trim()
        .take(60)
        .ifBlank { "baccalaureate_book" }
        .let { if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf" }

    val request = DownloadManager.Request(safeUri).apply {
        setTitle(title.ifBlank { "ملف PDF دراسي" })
        setDescription("جاري تحميل الملزمة من مكتبة متراكم البكالوريا")
        setMimeType("application/pdf")
        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeFileName)
    }

    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    dm.enqueue(request)
}

fun openPdfUrlExternal(context: Context, rawUrl: String): Result<Unit> =
    SafeUrl.openExternalUrl(context, rawUrl)

fun sharePdfBook(context: Context, book: LibraryBook): Result<Unit> = runCatching {
    val shareText = buildString {
        appendLine("📚 ${book.title}")
        appendLine("المادة: ${book.subject} | ${book.grade}")
        appendLine("السنة: ${book.academicYear} • ${book.term}")
        if (book.pagesCount > 0L) {
            appendLine("عدد الصفحات: ${book.pagesCount}")
        }
        if (book.description.isNotBlank()) {
            appendLine()
            appendLine(book.description)
        }
        val validUrl = book.pdfUrl.trim().takeIf { SafeUrl.isSafeHttpUrl(it) }
        if (validUrl != null) {
            appendLine()
            appendLine("رابط التحميل:")
            appendLine(validUrl)
        } else if (book.hasDirectPdf) {
            appendLine()
            appendLine("متاح للقراءة والتحميل المباشر داخل التطبيق.")
        }
        appendLine()
        append("— من مكتبة تطبيق متراكم البكالوريا")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, book.title)
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(intent, "مشاركة الكتاب"))
}

fun shareLocalPdfFile(
    context: Context,
    file: File,
    title: String,
    extraText: String? = null,
): Result<Unit> = runCatching {
    require(file.exists() && file.length() > 0L) { "ملف PDF غير متاح حالياً للمشاركة." }
    val uri = androidx.core.content.FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file,
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, title)
        if (!extraText.isNullOrBlank()) {
            putExtra(Intent.EXTRA_TEXT, extraText)
        }
        clipData = android.content.ClipData.newRawUri(title, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "مشاركة ملف PDF"))
}

fun shareContentPdfUri(
    context: Context,
    uri: Uri,
    title: String,
): Result<Unit> = runCatching {
    val safeUri = if (uri.scheme == "file") {
        val file = File(uri.path ?: error("مسار الملف غير صالح"))
        return shareLocalPdfFile(context, file, title)
    } else {
        uri
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, safeUri)
        putExtra(Intent.EXTRA_SUBJECT, title)
        clipData = android.content.ClipData.newRawUri(title, safeUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "مشاركة ملف PDF"))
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

/** صفحات مختارة من كتاب PDF بعد ما اترندرت كصور، عشان الذكاء الاصطناعي يقراها. */
data class PdfPageSample(
    val totalPages: Int,
    val pages: List<Pair<Int, Bitmap>>,
)

/**
 * بيختار أرقام صفحات موزّعة على الكتاب كله (أول صفحتين + الباقي بالتساوي)،
 * عشان الأسئلة متبقاش كلها من المقدمة.
 */
fun samplePdfPageIndexes(totalPages: Int, wanted: Int): List<Int> {
    if (totalPages <= 0) return emptyList()
    val target = wanted.coerceAtLeast(1)
    if (totalPages <= target) return (0 until totalPages).toList()
    val picked = LinkedHashSet<Int>()
    picked.add(0)
    if (target >= 3) picked.add(1)
    val remaining = target - picked.size
    if (remaining > 0) {
        val step = (totalPages - 1).toFloat() / (remaining + 1).toFloat()
        for (i in 1..remaining) {
            picked.add((i * step).toInt().coerceIn(0, totalPages - 1))
        }
    }
    return picked.sorted()
}

/**
 * بيفتح الكتاب ويرندر الصفحات المختارة عند عرض معيّن.
 * الصفحات بتتحوّل لـ RGB_565 عشان الذاكرة، وبنرجّع (رقم الصفحة، الصورة).
 */
fun renderSampledPdfPages(
    context: Context,
    uriString: String,
    wantedPages: Int,
    targetWidthPx: Int = 1600,
): Result<PdfPageSample> = runCatching {
    require(uriString.isNotBlank()) { "مفيش نسخة من الكتاب على الجهاز." }
    val uri = Uri.parse(uriString)
    val descriptor = if (uri.scheme == "file") {
        val path = uri.path ?: error("مسار الكتاب غير صالح.")
        ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY)
    } else {
        context.contentResolver.openFileDescriptor(uri, "r") ?: error("تعذر فتح ملف الكتاب.")
    }
    descriptor.use { fd ->
        PdfRenderer(fd).use { renderer ->
            val total = renderer.pageCount
            if (total <= 0) error("الكتاب مفيهوش صفحات.")
            val indexes = samplePdfPageIndexes(total, wantedPages)
            val rendered = ArrayList<Pair<Int, Bitmap>>(indexes.size)
            indexes.forEach { index ->
                runCatching {
                    renderer.openPage(index).use { page ->
                        val ratio = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                        val width = targetWidthPx.coerceIn(600, 2400)
                        val height = (width * ratio).toInt().coerceIn(1, 6000)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        rendered.add((index + 1) to bitmap)
                    }
                }
            }
            if (rendered.isEmpty()) error("تعذر قراءة صفحات الكتاب.")
            PdfPageSample(totalPages = total, pages = rendered)
        }
    }
}
