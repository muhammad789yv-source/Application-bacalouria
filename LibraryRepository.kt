package com.example.data

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** One section of the library, for example البكالوريا. */
data class LibrarySection(
    val id: String,
    val name: String,
)

/** A subject inside a section, for example اللغة العربية. */
data class LibraryCategory(
    val id: String,
    val name: String,
    val sectionId: String,
)

/** A branch inside a subject, for example طب وعلوم حياة. */
data class LibrarySubsection(
    val id: String,
    val name: String,
    val categoryId: String,
)

/** One book or file in the library. */
data class LibraryBook(
    val id: String,
    val title: String,
    val description: String,
    val price: Long,
    val kind: String,
    val fileName: String,
    val categoryId: String,
    val subsectionId: String,
) {
    val isFree: Boolean get() = price <= 0L
    val isVideo: Boolean get() = fileName.endsWith(".mp4", true) || kind == "v"
    val mimeType: String get() = if (isVideo) "video/mp4" else "application/pdf"
}

/** The whole library, read from the books site. */
data class LibraryCatalog(
    val version: String,
    val sections: List<LibrarySection>,
    val categories: List<LibraryCategory>,
    val subsections: List<LibrarySubsection>,
    val books: List<LibraryBook>,
) {
    fun categoriesOf(sectionId: String): List<LibraryCategory> =
        categories.filter { it.sectionId == sectionId }

    fun subsectionsOf(categoryId: String): List<LibrarySubsection> =
        subsections.filter { it.categoryId == categoryId }

    fun booksOf(categoryId: String, subsectionId: String?): List<LibraryBook> =
        books.filter { book ->
            book.categoryId == categoryId &&
                (subsectionId == null || book.subsectionId == subsectionId)
        }

    fun search(query: String): List<LibraryBook> {
        val needle = query.trim()
        if (needle.isEmpty()) return emptyList()
        return books.filter { book ->
            book.title.contains(needle, ignoreCase = true) ||
                book.description.contains(needle, ignoreCase = true)
        }
    }
}

/**
 * Reads the library from the books site and downloads files through DownloadManager.
 * Nothing here is stored in Firestore: the site stays the only copy of the catalogue.
 */
object LibraryRepository {

    private const val API_BASE = "https://bacalouria-books-bot.vercel.app/api/miniapp"
    private const val CATALOG_URL = "$API_BASE?action=catalog"
    private const val DOWNLOAD_URL = "$API_BASE?action=dl&id="
    private const val USER_AGENT = "BaccalaureateTracker"
    private const val CACHE_FILE = "library-catalog.json"

    /** Reads the catalogue, falling back to the last cached copy when the network fails. */
    suspend fun loadCatalog(context: Context, forceRefresh: Boolean = false): LibraryCatalog? =
        withContext(Dispatchers.IO) {
            val cacheFile = File(context.cacheDir, CACHE_FILE)
            if (!forceRefresh && cacheFile.exists() && cacheFile.length() > 0L) {
                parse(cacheFile.readText())?.let { return@withContext it }
            }
            val fresh = fetch()
            if (fresh != null) {
                try {
                    cacheFile.writeText(fresh)
                } catch (_: Exception) {
                    // A cache that cannot be written is not a reason to fail.
                }
                parse(fresh) ?: cached(cacheFile)
            } else {
                cached(cacheFile)
            }
        }

    private fun cached(cacheFile: File): LibraryCatalog? =
        if (cacheFile.exists() && cacheFile.length() > 0L) parse(cacheFile.readText()) else null

    private fun fetch(): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(CATALOG_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 30000
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
            }
            if (connection.responseCode !in 200..299) null
            else connection.inputStream.bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun parse(raw: String): LibraryCatalog? = try {
        val root = JSONObject(raw)
        val sections = mutableListOf<LibrarySection>()
        root.optJSONArray("sections")?.let { array ->
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id")
                if (id.isBlank()) continue
                sections.add(LibrarySection(id, item.optString("name")))
            }
        }
        val categories = mutableListOf<LibraryCategory>()
        root.optJSONArray("categories")?.let { array ->
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id")
                if (id.isBlank()) continue
                categories.add(
                    LibraryCategory(id, item.optString("name"), item.optString("sectionId")),
                )
            }
        }
        val subsections = mutableListOf<LibrarySubsection>()
        root.optJSONArray("subsections")?.let { array ->
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id")
                if (id.isBlank()) continue
                subsections.add(
                    LibrarySubsection(id, item.optString("name"), item.optString("categoryId")),
                )
            }
        }
        val books = mutableListOf<LibraryBook>()
        root.optJSONArray("books")?.let { array ->
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id")
                val title = item.optString("t")
                if (id.isBlank() || title.isBlank()) continue
                books.add(
                    LibraryBook(
                        id = id,
                        title = title,
                        description = item.optString("d"),
                        price = item.optLong("p"),
                        kind = item.optString("k"),
                        fileName = item.optString("f"),
                        categoryId = item.optString("c"),
                        subsectionId = item.optString("s"),
                    ),
                )
            }
        }
        if (sections.isEmpty() && books.isEmpty()) {
            null
        } else {
            LibraryCatalog(
                version = root.optString("v"),
                sections = sections,
                categories = categories,
                subsections = subsections,
                books = books,
            )
        }
    } catch (_: Exception) {
        null
    }

    /** Starts a download and returns its id, or null when it could not be started. */
    fun startDownload(context: Context, book: LibraryBook): Long? = try {
        val fileName = book.fileName.ifBlank {
            if (book.isVideo) "${book.id}.mp4" else "${book.id}.pdf"
        }
        val request = DownloadManager.Request(Uri.parse(DOWNLOAD_URL + Uri.encode(book.id))).apply {
            setTitle(book.title)
            setDescription("جاري تنزيل الملف من المكتبة")
            setMimeType(book.mimeType)
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalFilesDir(
                context,
                Environment.DIRECTORY_DOWNLOADS,
                book.id + "-" + fileName,
            )
            setAllowedOverMetered(true)
            setAllowedOverRoaming(true)
        }
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        manager.enqueue(request)
    } catch (_: Exception) {
        null
    }

    /** Stops a download that is in progress. */
    fun cancelDownload(context: Context, downloadId: Long) {
        try {
            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            manager.remove(downloadId)
        } catch (_: Exception) {
            // Nothing to do.
        }
    }

    /** Opens a finished download with the phone's own viewer. */
    fun openDownloaded(context: Context, downloadId: Long, mimeType: String) {
        try {
            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val uri = manager.getUriForDownloadedFile(downloadId) ?: return
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        android.content.Intent.FLAG_ACTIVITY_NEW_TASK,
                )
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            // The file can still be opened from the notification.
        }
    }
}
