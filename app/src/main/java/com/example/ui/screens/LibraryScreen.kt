package com.example.ui.screens

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LibraryBook
import com.example.data.LibraryCatalog
import com.example.data.LibraryRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val ADMIN_URL = "https://bacalouria-books-bot.vercel.app/admin"

private data class DownloadState(
    val id: Long,
    val downloaded: Long = 0L,
    val total: Long = 0L,
    val finished: Boolean = false,
    val failed: Boolean = false,
) {
    val percent: Int
        get() = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
}

@Composable
fun LibraryScreen(isOwner: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var catalog by remember { mutableStateOf<LibraryCatalog?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var sectionId by remember { mutableStateOf<String?>(null) }
    var categoryId by remember { mutableStateOf<String?>(null) }
    var subsectionId by remember { mutableStateOf<String?>(null) }
    var downloads by remember { mutableStateOf<Map<String, DownloadState>>(emptyMap()) }

    fun load(force: Boolean) {
        scope.launch {
            loading = true
            error = null
            val loaded = LibraryRepository.loadCatalog(context, forceRefresh = force)
            catalog = loaded
            loading = false
            if (loaded == null) {
                error = "تعذر تحميل المكتبة. اتأكد من الاتصال وجرّب تاني."
            }
        }
    }

    LaunchedEffect(Unit) {
        loading = true
        val loaded = LibraryRepository.loadCatalog(context)
        catalog = loaded
        loading = false
        if (loaded == null) {
            error = "تعذر تحميل المكتبة. اتأكد من الاتصال وجرّب تاني."
        }
    }

    // Watches every download that is still running, once a second.
    LaunchedEffect(downloads.keys.toList()) {
        if (downloads.isEmpty()) return@LaunchedEffect
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        while (true) {
            var stillRunning = false
            val updated = downloads.toMutableMap()
            for ((bookId, state) in downloads) {
                if (state.finished || state.failed) continue
                stillRunning = true
                val cursor = try {
                    manager.query(DownloadManager.Query().setFilterById(state.id))
                } catch (_: Exception) {
                    null
                }
                if (cursor == null) {
                    updated[bookId] = state.copy(failed = true)
                    continue
                }
                var status = -1
                var got = 0L
                var total = 0L
                if (cursor.moveToFirst()) {
                    val statusIndex = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                    val gotIndex = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                    val totalIndex = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                    if (statusIndex >= 0) status = cursor.getInt(statusIndex)
                    if (gotIndex >= 0) got = cursor.getLong(gotIndex)
                    if (totalIndex >= 0) total = cursor.getLong(totalIndex)
                }
                cursor.close()
                updated[bookId] = when (status) {
                    DownloadManager.STATUS_SUCCESSFUL ->
                        state.copy(downloaded = got, total = total, finished = true)
                    DownloadManager.STATUS_FAILED -> state.copy(failed = true)
                    -1 -> state.copy(failed = true)
                    else -> state.copy(downloaded = got, total = total)
                }
            }
            downloads = updated
            if (!stillRunning) break
            delay(1000)
        }
    }

    fun startDownload(book: LibraryBook) {
        val id = LibraryRepository.startDownload(context, book)
        downloads = if (id == null) {
            downloads + (book.id to DownloadState(id = -1L, failed = true))
        } else {
            downloads + (book.id to DownloadState(id = id))
        }
    }

    fun cancelDownload(book: LibraryBook) {
        val state = downloads[book.id] ?: return
        if (state.id > 0L) LibraryRepository.cancelDownload(context, state.id)
        downloads = downloads - book.id
    }

    BackHandler(enabled = sectionId != null) {
        when {
            subsectionId != null -> subsectionId = null
            categoryId != null -> categoryId = null
            else -> sectionId = null
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (sectionId != null) {
                IconButton(
                    onClick = {
                        when {
                            subsectionId != null -> subsectionId = null
                            categoryId != null -> categoryId = null
                            else -> sectionId = null
                        }
                    },
                ) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "رجوع")
                }
            }
            Text(
                text = "مكتبة البكالوريا",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (isOwner) {
                IconButton(
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(ADMIN_URL))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        } catch (_: Exception) {
                            // No browser available.
                        }
                    },
                ) {
                    Icon(Icons.Filled.OpenInNew, contentDescription = "إدارة الكتب")
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            singleLine = true,
            placeholder = { Text("ابحث باسم الكتاب") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "مسح البحث")
                    }
                }
            },
        )

        Spacer(modifier = Modifier.height(8.dp))

        val current = catalog
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            error != null -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(error ?: "", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = { load(force = true) }) { Text("حاول تاني") }
            }

            current == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("المكتبة فاضية حالياً.")
            }

            query.isNotBlank() -> {
                val results = current.search(query)
                if (results.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("مفيش كتاب بالاسم ده.")
                    }
                } else {
                    BookList(
                        books = results,
                        downloads = downloads,
                        onDownload = { startDownload(it) },
                        onCancel = { cancelDownload(it) },
                        onOpen = { book, state ->
                            LibraryRepository.openDownloaded(context, state.id, book.mimeType)
                        },
                    )
                }
            }

            sectionId == null -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(current.sections) { section ->
                    LibraryRow(
                        title = section.name,
                        subtitle = "${current.categoriesOf(section.id).size} مادة",
                    ) {
                        sectionId = section.id
                        categoryId = null
                        subsectionId = null
                    }
                }
            }

            categoryId == null -> {
                val section = current.sections.firstOrNull { it.id == sectionId }
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    item {
                        Text(
                            text = section?.name ?: "",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    items(current.categoriesOf(sectionId ?: "")) { category ->
                        LibraryRow(
                            title = category.name,
                            subtitle = "${current.booksOf(category.id, null).size} كتاب",
                        ) {
                            categoryId = category.id
                            subsectionId = null
                        }
                    }
                }
            }

            else -> {
                val category = current.categories.firstOrNull { it.id == categoryId }
                val subsections = current.subsectionsOf(categoryId ?: "")
                if (subsectionId == null && subsections.isNotEmpty()) {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            Text(
                                text = category?.name ?: "",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                        items(subsections) { subsection ->
                            LibraryRow(
                                title = subsection.name,
                                subtitle = "${current.booksOf(categoryId ?: "", subsection.id).size} كتاب",
                            ) { subsectionId = subsection.id }
                        }
                    }
                } else {
                    val books = current.booksOf(categoryId ?: "", subsectionId)
                    BookList(
                        books = books,
                        downloads = downloads,
                        onDownload = { startDownload(it) },
                        onCancel = { cancelDownload(it) },
                        onOpen = { book, state ->
                            LibraryRepository.openDownloaded(context, state.id, book.mimeType)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun BookList(
    books: List<LibraryBook>,
    downloads: Map<String, DownloadState>,
    onDownload: (LibraryBook) -> Unit,
    onCancel: (LibraryBook) -> Unit,
    onOpen: (LibraryBook, DownloadState) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(books) { book ->
            BookRow(
                book = book,
                state = downloads[book.id],
                onDownload = { onDownload(book) },
                onCancel = { onCancel(book) },
                onOpen = { state -> onOpen(book, state) },
            )
        }
    }
}

@Composable
private fun LibraryRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BookRow(
    book: LibraryBook,
    state: DownloadState?,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onOpen: (DownloadState) -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                book.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (book.description.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    book.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (book.isVideo) "فيديو" else "PDF",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .background(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            RoundedCornerShape(6.dp),
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
                Spacer(Modifier.weight(1f))
                when {
                    state == null -> TextButton(onClick = onDownload) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تحميل")
                    }

                    state.failed -> TextButton(onClick = onDownload) { Text("حاول تاني") }

                    state.finished -> TextButton(onClick = { onOpen(state) }) { Text("افتح") }

                    else -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (state.total > 0L) "${state.percent}%" else "بيتحمّل…",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Filled.Close, contentDescription = "إلغاء التنزيل")
                        }
                    }
                }
            }
        }
    }
}
