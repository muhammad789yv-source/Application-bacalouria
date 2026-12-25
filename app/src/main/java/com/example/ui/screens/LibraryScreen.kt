package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AiRepository
import com.example.data.BaccalaureateDefaults
import com.example.data.FileBlobRepository
import com.example.data.LibraryBook
import com.example.data.LibraryDefaults
import com.example.data.LocalPdfItem
import com.example.data.SavedBook
import com.example.data.UiState
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart
import com.example.utils.downloadPdfWithManager
import com.example.utils.openPdfUrlExternal
import com.example.utils.resolveDocumentDisplayName
import com.example.utils.sharePdfBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun LibraryScreen(
    booksState: UiState<List<LibraryBook>>,
    savedBooksState: UiState<List<SavedBook>>,
    localPdfs: List<LocalPdfItem>,
    onAddLocalPdf: (uriString: String, title: String) -> Unit,
    onRemoveLocalPdf: (uriString: String) -> Unit,
    onToggleBookmark: (bookId: String, currentlySaved: Boolean) -> Unit,
    onRecordDownload: (LibraryBook) -> Unit,
    onAskAiAboutBook: (LibraryBook) -> Unit,
    onAddBookToBacklog: (LibraryBook) -> Unit,
    onNotify: (String) -> Unit,
    blobRepository: FileBlobRepository? = null,
    aiRepository: AiRepository? = null,
    onOpenAiPrompt: ((subject: String?, topic: String?, prompt: String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val inPreview = LocalInspectionMode.current

    var activeTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedYear by remember { mutableStateOf("الكل") }
    var selectedGrade by remember { mutableStateOf("الكل") }
    var selectedTerm by remember { mutableStateOf("الكل") }
    var selectedSubject by remember { mutableStateOf("الكل") }
    var selectedCategory by remember { mutableStateOf("الكل") }
    var sortMode by remember { mutableStateOf("الأحدث") }
    var selectedBook by remember { mutableStateOf<LibraryBook?>(null) }
    var viewingLocalPdf by remember { mutableStateOf<LocalPdfItem?>(null) }
    var isDownloadingDirect by remember { mutableStateOf(false) }
    var directDownloadProgress by remember { mutableStateOf<Float?>(null) }

    // Zero-permission system document picker for local PDF reading
    val openPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val title = resolveDocumentDisplayName(context, uri)
            val item = LocalPdfItem(uriString = uri.toString(), title = title)
            onAddLocalPdf(item.uriString, item.title)
            viewingLocalPdf = item
            activeTab = 2
        }
    }

    val allBooks = (booksState as? UiState.Success)?.data.orEmpty()
    val savedIds = remember(savedBooksState) {
        (savedBooksState as? UiState.Success)?.data?.map { it.bookId }?.toSet().orEmpty()
    }

    val yearsFilter = remember(allBooks) {
        (listOf("الكل") + LibraryDefaults.academicYears + allBooks.map { it.academicYear }).distinct()
    }

    val filteredBooks = remember(
        allBooks,
        savedIds,
        activeTab,
        searchQuery,
        selectedYear,
        selectedGrade,
        selectedTerm,
        selectedSubject,
        selectedCategory,
        sortMode,
    ) {
        val base = if (activeTab == 1) allBooks.filter { it.id in savedIds } else allBooks
        val q = searchQuery.trim()
        val matched = base.filter { book ->
            val matchYear = selectedYear == "الكل" || book.academicYear == selectedYear
            val matchGrade = selectedGrade == "الكل" ||
                LibraryDefaults.normalizeGrade(book.grade) == LibraryDefaults.normalizeGrade(selectedGrade)
            val matchTerm = selectedTerm == "الكل" || book.term == selectedTerm
            val matchSubj = selectedSubject == "الكل" || book.subject == selectedSubject
            val matchCat = selectedCategory == "الكل" || book.category == selectedCategory
            val matchSearch = q.isEmpty() ||
                book.title.contains(q, ignoreCase = true) ||
                book.subject.contains(q, ignoreCase = true) ||
                book.description.contains(q, ignoreCase = true) ||
                book.academicYear.contains(q, ignoreCase = true) ||
                book.grade.contains(q, ignoreCase = true) ||
                book.term.contains(q, ignoreCase = true)
            matchYear && matchGrade && matchTerm && matchSubj && matchCat && matchSearch
        }
        when (sortMode) {
            "الأكثر تحميلاً" -> matched.sortedByDescending { it.downloadCount }
            "الاسم" -> matched.sortedBy { it.title.lowercase() }
            else -> matched.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 780.dp)
                .align(Alignment.TopCenter),
        ) {
            // Illustrated Digital Library Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(HeroGradientStart, HeroGradientMid, HeroGradientEnd),
                        ),
                    ),
            ) {
                if (!inPreview) {
                    AsyncImage(
                        model = R.drawable.img_library_banner_1798186154014,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xE61E1B4B),
                                    Color(0x99312E81),
                                    Color(0x660F766E),
                                ),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "المكتبة الرقمية وملازم PDF",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "كتب • ملخصات • امتحانات مصنّفة بالسنة والصف والترم",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.2f),
                        ) {
                            Text(
                                text = "${allBooks.size} ملف",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = HeroGradientStart,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_local_pdf_button"),
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("فتح PDF من جهازي", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        if (savedIds.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.2f),
                                modifier = Modifier.clickable { activeTab = 1 },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Filled.Bookmark, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(16.dp))
                                    Text("${savedIds.size} محفوظ", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            PrimaryTabRow(selectedTabIndex = activeTab) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("المكتبة (${allBooks.size})", maxLines = 1) },
                    icon = { Icon(Icons.Filled.LibraryBooks, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("محفوظاتي (${savedIds.size})", maxLines = 1) },
                    icon = { Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
                Tab(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    text = { Text("جهازي (${localPdfs.size})", maxLines = 1) },
                    icon = { Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
                Tab(
                    selected = activeTab == 3,
                    onClick = { activeTab = 3 },
                    text = { Text("بوتي", maxLines = 1) },
                    icon = { Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
            }

            if (activeTab == 2) {
                LocalPdfsTab(
                    items = localPdfs,
                    onPickPdf = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                    onOpenPdf = { viewingLocalPdf = it },
                    onRemovePdf = onRemoveLocalPdf,
                )
            } else if (activeTab == 3) {
                BotLibraryTab(onNotify = onNotify)
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Search bar
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("ابحث باسم الكتاب، المادة، السنة أو الترم...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "مسح البحث")
                                    }
                                }
                            } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("library_search_input"),
                        )
                    }

                    // Filters: Sort, Year, Grade, Term, Category, Subject
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilterRow("ترتيب", listOf("الأحدث", "الأكثر تحميلاً", "الاسم"), sortMode) { sortMode = it }
                            FilterRow("السنة", yearsFilter, selectedYear) { selectedYear = it }
                            FilterRow("الصف", listOf("الكل") + LibraryDefaults.grades, selectedGrade) { selectedGrade = it }
                            FilterRow("الترم", listOf("الكل") + LibraryDefaults.terms, selectedTerm) { selectedTerm = it }
                            FilterRow("النوع", listOf("الكل") + LibraryDefaults.categories, selectedCategory) { selectedCategory = it }
                            FilterRow("المادة", listOf("الكل") + BaccalaureateDefaults.subjects, selectedSubject) { selectedSubject = it }
                        }
                    }

                    when (booksState) {
                        UiState.Loading -> item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 40.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(strokeWidth = 2.5.dp)
                            }
                        }

                        is UiState.Error -> item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = booksState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        }

                        is UiState.Success -> {
                            if (filteredBooks.isEmpty()) {
                                item {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 36.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.LibraryBooks,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                            modifier = Modifier.size(52.dp),
                                        )
                                        Text(
                                            text = if (activeTab == 1) "لم تحفظ أي كتاب في مكتبتك بعد" else "لا توجد ملفات PDF مطابقة للبحث",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "يمكن للمالك إضافة الكتب والملازم بروابطها من لوحة التحكم، أو فتح أي ملف PDF من جهازك الآن.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            } else {
                                // Clean 2-column grid rows
                                val rows = filteredBooks.chunked(2)
                                items(rows, key = { row -> row.joinToString("_") { it.id } }) { rowBooks ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        rowBooks.forEach { book ->
                                            val saved = book.id in savedIds
                                            LibraryBookCard(
                                                book = book,
                                                isBookSaved = saved,
                                                blobRepository = blobRepository,
                                                onOpenDetail = { selectedBook = book },
                                                onToggleSave = { onToggleBookmark(book.id, saved) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        if (rowBooks.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedBook?.let { book ->
        val isSaved = book.id in savedIds
        LibraryBookDetailDialog(
            book = book,
            isBookSaved = isSaved,
            blobRepository = blobRepository,
            isDownloadingDirect = isDownloadingDirect,
            downloadProgress = directDownloadProgress,
            onDismiss = {
                if (!isDownloadingDirect) {
                    selectedBook = null
                }
            },
            onReadDirect = {
                val blobId = book.pdfBlobId
                if (blobRepository == null || blobId.isNullOrBlank()) {
                    onNotify("تعذر تحميل الكتاب مباشرة.")
                    return@LibraryBookDetailDialog
                }
                scope.launch {
                    isDownloadingDirect = true
                    directDownloadProgress = 0f
                    blobRepository.downloadBlobToCache(
                        context = context,
                        blobId = blobId,
                        fileNameHint = "${book.title}.pdf",
                        onProgress = { done, total ->
                            directDownloadProgress = if (total > 0) done.toFloat() / total.toFloat() else 1f
                        },
                    ).onSuccess { file ->
                        onRecordDownload(book)
                        selectedBook = null
                        viewingLocalPdf = LocalPdfItem(
                            uriString = Uri.fromFile(file).toString(),
                            title = book.title,
                        )
                    }.onFailure { err ->
                        onNotify(err.localizedMessage ?: "تعذر تحميل ملف الكتاب")
                    }
                    isDownloadingDirect = false
                    directDownloadProgress = null
                }
            },
            onDownload = {
                downloadPdfWithManager(context, book.title, book.pdfUrl)
                    .onSuccess {
                        onRecordDownload(book)
                        onNotify("بدأ تحميل «${book.title}» — راجع شريط الإشعارات")
                    }
                    .onFailure {
                        openPdfUrlExternal(context, book.pdfUrl)
                            .onSuccess {
                                onRecordDownload(book)
                                onNotify("تم فتح رابط التحميل في المتصفح")
                            }
                            .onFailure { err ->
                                onNotify(err.localizedMessage ?: "تعذر تحميل الملف")
                            }
                    }
            },
            onOpenExternal = {
                openPdfUrlExternal(context, book.pdfUrl)
                    .onFailure { onNotify("تعذر فتح الرابط") }
            },
            onToggleSave = { onToggleBookmark(book.id, isSaved) },
            onShare = {
                if (book.hasDirectPdf && blobRepository != null && !book.pdfBlobId.isNullOrBlank()) {
                    scope.launch {
                        isDownloadingDirect = true
                        blobRepository.downloadBlobToCache(
                            context = context,
                            blobId = book.pdfBlobId,
                            fileNameHint = "${book.title}.pdf",
                        ).onSuccess { file ->
                            runCatching {
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    putExtra(Intent.EXTRA_SUBJECT, book.title)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(send, "مشاركة ملف الكتاب"))
                            }.onFailure {
                                onNotify("تعذر مشاركة ملف PDF")
                            }
                        }.onFailure { err ->
                            onNotify(err.localizedMessage ?: "تعذر تجهيز الكتاب للمشاركة")
                        }
                        isDownloadingDirect = false
                    }
                } else {
                    sharePdfBook(context, book)
                }
            },
            onAskAi = {
                selectedBook = null
                onAskAiAboutBook(book)
            },
            onAddToBacklog = {
                selectedBook = null
                onAddBookToBacklog(book)
            },
        )
    }

    viewingLocalPdf?.let { item ->
        val matchedBook = allBooks.firstOrNull { it.title == item.title }
        PdfViewerDialog(
            uri = Uri.parse(item.uriString),
            title = item.title,
            subject = matchedBook?.subject,
            aiRepository = aiRepository,
            onAskInFullAi = onOpenAiPrompt?.let { callback ->
                { prompt -> callback(matchedBook?.subject, item.title, prompt) }
            },
            onDismiss = { viewingLocalPdf = null },
        )
    }
}

@Composable
private fun FilterRow(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item {
            Text(
                text = "$label:",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 2.dp),
            )
        }
        items(options) { option ->
            FilterChip(
                selected = selected == option,
                onClick = { onSelect(option) },
                label = { Text(option, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
            )
        }
    }
}

@Composable
private fun LocalPdfsTab(
    items: List<LocalPdfItem>,
    onPickPdf: () -> Unit,
    onOpenPdf: (LocalPdfItem) -> Unit,
    onRemovePdf: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "قارئ PDF المدمج (بدون إنترنت)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "اختر أي كتاب أو ملزمة PDF من هاتفك لتصفحها مباشرة داخل التطبيق بأمان ودون صلاحيات تخزين واسعة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    OutlinedButton(
                        onClick = onPickPdf,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إضافة / فتح ملف PDF من الهاتف")
                    }
                }
            }
        }

        if (items.isEmpty()) {
            item {
                Text(
                    text = "لم تضف أي ملفات محلية في هذه الجلسة بعد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        } else {
            items(items, key = { it.uriString }) { pdf ->
                Card(
                    onClick = { onOpenPdf(pdf) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pdf.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("ملف محلي • اضغط للقراءة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onRemovePdf(pdf.uriString) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "إزالة الملف من القائمة", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

// ==================== «بوتي» — كتالوج كتب البوت على تيليجرام ====================

/** كتاب واحد من كتالوج البوت. */
private data class BotBook(
    val id: String,
    val title: String,
    val description: String,
    val categoryName: String,
    val sectionName: String,
    val isVideo: Boolean,
)

/**
 * يقرأ كتالوج البوت من موقع البوت نفسه (طلب GET عام، من غير أي كتابة في قاعدة البيانات)
 * ويحفظه في الذاكرة بعد أول تحميل، فإعادة فتح التاب مش بتنزّل تاني.
 */
private object BotCatalogueApi {
    private const val ENDPOINT = "https://bacalouria-books-bot.vercel.app/api/miniapp?action=catalog"
    private const val BOT_LINK_PREFIX = "https://t.me/Bacalouriabot?start=book_"

    @Volatile
    private var cached: List<BotBook>? = null

    fun deepLinkFor(bookId: String): String = BOT_LINK_PREFIX + Uri.encode(bookId)

    suspend fun load(forceRefresh: Boolean = false): Result<List<BotBook>> = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            cached?.let { return@withContext Result.success(it) }
        }
        runCatching {
            val connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 25_000
                setRequestProperty("Accept", "application/json")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    error("تعذر تحميل كتالوج البوت (كود $code). جرّب تاني بعد شوية.")
                }
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                parse(body)
            } finally {
                runCatching { connection.disconnect() }
            }
        }
    }

    private fun parse(raw: String): List<BotBook> {
        val root = JSONObject(raw)

        val sectionNames = HashMap<String, String>()
        val sections = root.optJSONArray("sections")
        if (sections != null) {
            for (i in 0 until sections.length()) {
                val item = sections.optJSONObject(i) ?: continue
                val id = item.optString("id")
                if (id.isNotEmpty()) sectionNames[id] = item.optString("name")
            }
        }

        val categoryNames = HashMap<String, String>()
        val categorySection = HashMap<String, String>()
        val categories = root.optJSONArray("categories")
        if (categories != null) {
            for (i in 0 until categories.length()) {
                val item = categories.optJSONObject(i) ?: continue
                val id = item.optString("id")
                if (id.isEmpty()) continue
                categoryNames[id] = item.optString("name")
                categorySection[id] = item.optString("sectionId")
            }
        }

        val booksArray = root.optJSONArray("books") ?: JSONArray()
        val result = ArrayList<BotBook>(booksArray.length())
        for (i in 0 until booksArray.length()) {
            val item = booksArray.optJSONObject(i) ?: continue
            val id = item.optString("id").trim()
            val title = item.optString("t").trim()
            if (id.isEmpty() || title.isEmpty()) continue
            val categoryId = item.optString("c")
            result.add(
                BotBook(
                    id = id,
                    title = title,
                    description = item.optString("d").trim(),
                    categoryName = categoryNames[categoryId].orEmpty().ifBlank { "كتب عامة" },
                    sectionName = sectionNames[categorySection[categoryId].orEmpty()].orEmpty()
                        .ifBlank { "البكالوريا" },
                    isVideo = item.optString("k") == "v",
                ),
            )
        }
        val sorted = result.sortedBy { it.title }
        cached = sorted
        return sorted
    }
}

@Composable
private fun ColumnScope.BotLibraryTab(onNotify: (String) -> Unit) {
    val context = LocalContext.current
    var catalogueState by remember { mutableStateOf<UiState<List<BotBook>>>(UiState.Loading) }
    var query by remember { mutableStateOf("") }
    var selectedSection by remember { mutableStateOf("الكل") }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadKey) {
        catalogueState = UiState.Loading
        BotCatalogueApi.load(forceRefresh = reloadKey > 0)
            .onSuccess { catalogueState = UiState.Success(it) }
            .onFailure {
                catalogueState = UiState.Error(
                    it.localizedMessage ?: "تعذر تحميل كتالوج البوت. اتأكد من الإنترنت وجرّب تاني.",
                )
            }
    }

    val currentState = catalogueState
    val allBooks = (currentState as? UiState.Success)?.data.orEmpty()
    val sectionFilters = remember(allBooks) {
        listOf("الكل") + allBooks.map { it.sectionName }.distinct()
    }
    val visibleBooks = remember(allBooks, query, selectedSection) {
        val q = query.trim()
        allBooks.filter { book ->
            val matchSection = selectedSection == "الكل" || book.sectionName == selectedSection
            val matchQuery = q.isEmpty() ||
                book.title.contains(q, ignoreCase = true) ||
                book.description.contains(q, ignoreCase = true) ||
                book.categoryName.contains(q, ignoreCase = true) ||
                book.sectionName.contains(q, ignoreCase = true)
            matchSection && matchQuery
        }
    }

    val openInBot: (BotBook) -> Unit = { book ->
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(BotCatalogueApi.deepLinkFor(book.id)))
        runCatching { context.startActivity(intent) }
            .onFailure { onNotify("مفيش تطبيق على الجهاز يفتح تيليجرام. نزّل تيليجرام الأول.") }
    }

    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Send,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "كتب بوتي على تيليجرام",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Text(
                        text = "كل كتب البوت في مكان واحد. اضغط على أي كتاب وهيفتحلك البوت على طول عشان تنزّله من تيليجرام، وبعدها افتحه من تاب «جهازي» في المكتبة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    if (allBooks.isNotEmpty()) {
                        Text(
                            text = "${allBooks.size} كتاب متاح دلوقتي",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("ابحث باسم الكتاب أو المادة...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "مسح البحث")
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bot_search_input"),
            )
        }

        if (sectionFilters.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(sectionFilters) { section ->
                        FilterChip(
                            selected = selectedSection == section,
                            onClick = { selectedSection = section },
                            label = { Text(section) },
                        )
                    }
                }
            }
        }

        when (currentState) {
            UiState.Loading -> item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(strokeWidth = 2.5.dp)
                }
            }

            is UiState.Error -> item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = currentState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        OutlinedButton(
                            onClick = { reloadKey += 1 },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("جرّب تاني")
                        }
                    }
                }
            }

            is UiState.Success -> {
                if (visibleBooks.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LibraryBooks,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                modifier = Modifier.size(52.dp),
                            )
                            Text(
                                text = "مفيش كتاب مطابق للبحث",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "جرّب كلمة تانية أو اختار «الكل» في الفلتر.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(visibleBooks, key = { it.id }) { book ->
                        BotBookCard(book = book, onOpen = { openInBot(book) })
                    }
                }
            }
        }
    }
}

@Composable
private fun BotBookCard(book: BotBook, onOpen: () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = book.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (book.description.isNotBlank()) {
                Text(
                    text = book.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BotTag(book.categoryName)
                BotTag(book.sectionName)
                if (book.isVideo) BotTag("فيديو")
            }
            Button(
                onClick = onOpen,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("افتح في تيليجرام", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun BotTag(text: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}
