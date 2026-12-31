package com.example.ui.screens

import android.content.Intent
import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.utils.shareLocalPdfFile
import com.example.utils.sharePdfBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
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
    onSaveAiToVault: ((title: String, body: String, subject: String) -> Unit)? = null,
    onOpenVideos: (() -> Unit)? = null,
    onRetryBooks: (() -> Unit)? = null,
    /** امتحان من كتاب بوتي: بتبعت بيانات الكتاب ومسار النسخة المنزّلة لفوق عشان يتولّد الأسئلة. */
    onQuizBotBook: ((
        title: String,
        description: String,
        category: String,
        section: String,
        uriString: String,
    ) -> Unit)? = null,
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
    var showAllFilters by remember { mutableStateOf(false) }
    var selectedBook by remember { mutableStateOf<LibraryBook?>(null) }
    var viewingLocalPdf by remember { mutableStateOf<LocalPdfItem?>(null) }
    var isDownloadingDirect by remember { mutableStateOf(false) }
    var directDownloadProgress by remember { mutableStateOf<Float?>(null) }
    var unifiedSourceFilter by remember { mutableStateOf("الكل") }

    // Unified Bot Catalogue cache & download state shared across tab 0 (unified hub) and tab 3 (organized view)
    val botCachedSnapshot = remember(context) { BotCatalogueCache.read(context) }
    var botCatalogue by remember { mutableStateOf<List<BotBook>>(emptyList()) }
    var botLoading by remember { mutableStateOf(botCachedSnapshot == null) }
    var botRefreshKey by remember { mutableIntStateOf(0) }
    var botSavedBooks by remember { mutableStateOf<List<BotSavedBook>>(emptyList()) }
    var botDownloadingId by remember { mutableStateOf<String?>(null) }
    var botDownloadProgress by remember { mutableStateOf(0f) }
    var botTooBigIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var botPendingBook by remember { mutableStateOf<BotBook?>(null) }
    var botQuizAfterDownload by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        botSavedBooks = BotDownloadsStore.load(context)
        val snapshot = botCachedSnapshot ?: return@LaunchedEffect
        val parsed = withContext(Dispatchers.IO) { BotCatalogueApi.parseCached(snapshot.raw) }
        if (botCatalogue.isEmpty() && parsed.isNotEmpty()) {
            botCatalogue = parsed
            botLoading = false
        }
    }
    LaunchedEffect(botRefreshKey) {
        if (botCatalogue.isEmpty()) botLoading = true
        BotCatalogueApi.load(context, forceRefresh = botRefreshKey > 0)
            .onSuccess {
                botCatalogue = it
            }
        botLoading = false
    }

    val openBotSaved: (BotSavedBook) -> Unit = { saved ->
        val exists = runCatching {
            context.contentResolver.openFileDescriptor(Uri.parse(saved.uriString), "r")?.use { true } ?: false
        }.getOrDefault(false)
        if (exists) {
            viewingLocalPdf = LocalPdfItem(uriString = saved.uriString, title = saved.title)
        } else {
            botSavedBooks = botSavedBooks.filterNot { it.id == saved.id }
            BotDownloadsStore.save(context, botSavedBooks)
            onNotify("ملف «${saved.title}» مش موجود في التنزيلات. نزّله تاني.")
        }
    }
    val openInTelegramBot: (BotBook) -> Unit = { _ ->
        onNotify("التنزيل متاح داخل التطبيق مباشرة بدون تحويل للبوت.")
    }
    val startBotDownload: (BotBook) -> Unit = { book ->
        if (botDownloadingId == null) {
            scope.launch {
                botDownloadingId = book.id
                botDownloadProgress = 0f
                BotCatalogueApi.download(context, book) { value -> botDownloadProgress = value }
                    .onSuccess { saved ->
                        botSavedBooks = listOf(saved) + botSavedBooks.filterNot { it.id == saved.id }
                        BotDownloadsStore.save(context, botSavedBooks)
                        onNotify("تم تنزيل «${saved.title}» في مجلد التنزيلات")
                        if (botQuizAfterDownload == saved.id) {
                            botQuizAfterDownload = null
                            onQuizBotBook?.invoke(
                                saved.title,
                                book.description,
                                book.categoryName,
                                book.sectionName,
                                saved.uriString,
                            )
                        } else {
                            viewingLocalPdf = LocalPdfItem(uriString = saved.uriString, title = saved.title)
                        }
                    }
                    .onFailure { error ->
                        if (error is BotBookTooBigException) {
                            botTooBigIds = botTooBigIds + book.id
                            onNotify("تعذر تنزيل هذا الملف حالياً بسبب حد الخادم. يمكنك إعادة المحاولة داخل التطبيق.")
                        } else {
                            onNotify(error.localizedMessage ?: "تعذر تحميل الكتاب. جرّب تاني.")
                        }
                    }
                botDownloadingId = null
                botDownloadProgress = 0f
            }
        }
    }
    val botStoragePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val book = botPendingBook
        botPendingBook = null
        if (granted && book != null) {
            startBotDownload(book)
        } else if (!granted) {
            onNotify("من غير صلاحية التخزين مش هنقدر نحفظ الكتاب في مجلد التنزيلات.")
        }
    }
    val requestBotDownload: (BotBook) -> Unit = { book ->
        val needsLegacyPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        if (needsLegacyPermission) {
            botPendingBook = book
            botStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            startBotDownload(book)
        }
    }
    val startBotQuiz: (BotBook) -> Unit = { book ->
        val saved = botSavedBooks.firstOrNull { it.id == book.id }
        when {
            saved != null -> onQuizBotBook?.invoke(
                book.title,
                book.description,
                book.categoryName,
                book.sectionName,
                saved.uriString,
            )
            botDownloadingId == null -> {
                botQuizAfterDownload = book.id
                requestBotDownload(book)
            }
            else -> onNotify("استنى التنزيل اللي شغال يخلص الأول.")
        }
    }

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

    val filteredBotBooks = remember(botCatalogue, searchQuery, selectedSubject) {
        val q = searchQuery.trim()
        botCatalogue.filter { book ->
            val matchSubj = selectedSubject == "الكل" ||
                book.categoryName.contains(selectedSubject, ignoreCase = true) ||
                book.sectionName.contains(selectedSubject, ignoreCase = true) ||
                book.title.contains(selectedSubject, ignoreCase = true)
            val matchSearch = q.isEmpty() ||
                book.title.contains(q, ignoreCase = true) ||
                book.description.contains(q, ignoreCase = true) ||
                book.categoryName.contains(q, ignoreCase = true) ||
                book.sectionName.contains(q, ignoreCase = true)
            matchSubj && matchSearch
        }
            .distinctBy { it.id }
            .sortedBy { it.title }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 780.dp)
                .align(Alignment.TopCenter),
        ) {
            // Spacious Editorial Digital Library Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(28.dp))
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
                        modifier = Modifier.matchParentSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xEB0F2557),
                                    Color(0xCC1D4ED8),
                                    Color(0xB30F766E),
                                ),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = "📚 مكتبة البكالوريا الرقمية",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFCD34D),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            Text(
                                text = "كتب وملازم وامتحانات PDF",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "مكتبة السحابة وبوتي مدموجتان في مكان واحد مع قارئ ذكي للرسم والتلخيص",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Action pills row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_local_pdf_button"),
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("فتح PDF", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        if (onOpenVideos != null) {
                            Surface(
                                onClick = onOpenVideos,
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("library_open_videos_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Filled.PlayCircleOutline, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Text("فيديوهات", style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.26f),
                        ) {
                            Text(
                                text = "${allBooks.size + botCatalogue.size} كتاب",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            // Sleek Segmented Pill Tabs — Tab 0 merges Cloud Library + Bot Books seamlessly
            val tabItems = remember(allBooks.size, botCatalogue.size, savedIds.size, localPdfs.size) {
                listOf(
                    Triple(0, "الكل (${allBooks.size + botCatalogue.size})", Icons.Filled.LibraryBooks),
                    Triple(1, "المحفوظة (${savedIds.size})", Icons.Filled.Bookmark),
                    Triple(2, "جهازي (${localPdfs.size})", Icons.Filled.FolderOpen),
                    Triple(3, "بوتي منظم", Icons.Filled.Send),
                )
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(tabItems, key = { it.first }) { (index, label, icon) ->
                    val selected = activeTab == index
                    Surface(
                        onClick = { activeTab = index },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        shadowElevation = if (selected) 2.dp else 0.dp,
                        modifier = Modifier.height(48.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (activeTab == 2) {
                LocalPdfsTab(
                    items = localPdfs,
                    onPickPdf = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                    onOpenPdf = { viewingLocalPdf = it },
                    onRemovePdf = onRemoveLocalPdf,
                )
            } else if (activeTab == 3) {
                BotLibraryTab(
                    onNotify = onNotify,
                    onOpenLocalPdf = { viewingLocalPdf = it },
                    onQuizBook = onQuizBotBook,
                    onAskAi = onOpenAiPrompt?.let { ask ->
                        { book ->
                            ask(
                                book.categoryName.ifBlank { null },
                                book.title,
                                "عايز أذاكر كتاب «${book.title}» (${book.categoryName} - ${book.sectionName}). اعملي ملخص لأهم أفكاره ونصايح مذاكرة له.",
                            )
                        }
                    },
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Search bar + sleek filter toggle
                    item {
                        val activeFiltersCount = listOf(
                            selectedYear != "الكل",
                            selectedGrade != "الكل",
                            selectedTerm != "الكل",
                            selectedSubject != "الكل",
                            selectedCategory != "الكل",
                            sortMode != "الأحدث",
                        ).count { it }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("ابحث باسم الكتاب أو المادة أو السنة...") },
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
                                    .weight(1f)
                                    .testTag("library_search_input"),
                            )
                            Surface(
                                onClick = { showAllFilters = !showAllFilters },
                                shape = RoundedCornerShape(16.dp),
                                color = if (showAllFilters || activeFiltersCount > 0) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                },
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("library_toggle_filters_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.Tune,
                                        contentDescription = "تصفية الكتب",
                                        tint = if (showAllFilters || activeFiltersCount > 0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                    if (activeFiltersCount > 0) {
                                        Text(
                                            text = "$activeFiltersCount",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Always-accessible unified source chips + subject strip + expandable full filter panel
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (activeTab == 0) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val sources = listOf(
                                        Triple("الكل", "الكل (${filteredBooks.size + filteredBotBooks.size})", Icons.Filled.LibraryBooks),
                                        Triple("السحابة", "مكتبة التطبيق (${filteredBooks.size})", Icons.Filled.MenuBook),
                                        Triple("بوتي", "مكتبة بوتي (${filteredBotBooks.size})", Icons.Filled.Send),
                                    )
                                    items(sources, key = { it.first }) { (key, label, icon) ->
                                        val isSelected = unifiedSourceFilter == key
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { unifiedSourceFilter = key },
                                            leadingIcon = {
                                                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                            },
                                            label = { Text(label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                        )
                                    }
                                }
                            }
                            FilterRow("المادة", listOf("الكل") + BaccalaureateDefaults.subjects, selectedSubject) { selectedSubject = it }
                            if (showAllFilters) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        FilterRow("ترتيب", listOf("الأحدث", "الأكثر تحميلاً", "الاسم"), sortMode) { sortMode = it }
                                        FilterRow("السنة", yearsFilter, selectedYear) { selectedYear = it }
                                        FilterRow("الصف", listOf("الكل") + LibraryDefaults.grades, selectedGrade) { selectedGrade = it }
                                        FilterRow("الترم", listOf("الكل") + LibraryDefaults.terms, selectedTerm) { selectedTerm = it }
                                        FilterRow("النوع", listOf("الكل") + LibraryDefaults.categories, selectedCategory) { selectedCategory = it }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End,
                                        ) {
                                            TextButton(
                                                onClick = {
                                                    selectedYear = "الكل"
                                                    selectedGrade = "الكل"
                                                    selectedTerm = "الكل"
                                                    selectedSubject = "الكل"
                                                    selectedCategory = "الكل"
                                                    sortMode = "الأحدث"
                                                    searchQuery = ""
                                                },
                                            ) {
                                                Text("مسح الفلاتر")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Featured Horizontal Showcase Shelf on Main Library Tab
                    if (activeTab == 0 && searchQuery.isBlank() && allBooks.isNotEmpty()) {
                        val hasSaved = savedIds.isNotEmpty()
                        val shelfBooks = if (hasSaved) {
                            allBooks.filter { it.id in savedIds }.take(6)
                        } else {
                            allBooks.sortedByDescending { it.downloadCount }.take(5)
                        }
                        if (shelfBooks.isNotEmpty()) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = if (hasSaved) "متابعة القراءة والمحفوظات" else "الأكثر تحميلاً بين الطلاب",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (hasSaved) {
                                            TextButton(onClick = { activeTab = 1 }) {
                                                Text("عرض الكل (${savedIds.size})", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(shelfBooks, key = { "shelf_${it.id}" }) { book ->
                                            val saved = book.id in savedIds
                                            LibraryBookCard(
                                                book = book,
                                                isBookSaved = saved,
                                                blobRepository = blobRepository,
                                                onOpenDetail = { selectedBook = book },
                                                onToggleSave = { onToggleBookmark(book.id, saved) },
                                                modifier = Modifier.width(156.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Section header before Cloud books grid
                    val showCloudSection = activeTab == 1 || unifiedSourceFilter != "بوتي"
                    val showBotSection = activeTab == 0 && unifiedSourceFilter != "السحابة"

                    if (showCloudSection && filteredBooks.isNotEmpty() && booksState is UiState.Success) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (activeTab == 1) "الكتب المحفوظة" else "مكتبة التطبيق السحابية",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${filteredBooks.size} نتيجة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (showCloudSection) {
                        when (booksState) {
                            UiState.Loading -> item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp),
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
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = booksState.message,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (onRetryBooks != null) {
                                            OutlinedButton(onClick = onRetryBooks) {
                                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("إعادة")
                                            }
                                        }
                                    }
                                }
                            }

                            is UiState.Success -> {
                                if (filteredBooks.isEmpty() && (!showBotSection || filteredBotBooks.isEmpty())) {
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
                                } else if (filteredBooks.isNotEmpty()) {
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

                    // Unified Bot Library shelf right inside Tab 0
                    if (showBotSection) {
                        item(key = "unified_bot_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Send,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Column {
                                        Text(
                                            text = "كتب مكتبة بوتي",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = if (botLoading && botCatalogue.isEmpty()) "جاري التحديث…" else "${filteredBotBooks.size} كتاب مدمج مع البحث",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                TextButton(onClick = { activeTab = 3 }) {
                                    Text("عرض بالأقسام")
                                }
                                IconButton(
                                    onClick = { botRefreshKey += 1 },
                                    enabled = !botLoading,
                                    modifier = Modifier.testTag("unified_bot_refresh_button"),
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "تحديث كتب بوتي")
                                }
                            }
                        }
                        if (botLoading && botCatalogue.isEmpty()) {
                            item(key = "unified_bot_loading") {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                                }
                            }
                        } else if (filteredBotBooks.isNotEmpty()) {
                            val shownUnifiedBot = if (unifiedSourceFilter == "بوتي") {
                                filteredBotBooks
                            } else {
                                filteredBotBooks.take(12)
                            }
                            items(shownUnifiedBot, key = { "unified_bot_${it.id}" }) { book ->
                                BotBookCard(
                                    book = book,
                                    isDownloaded = botSavedBooks.any { it.id == book.id },
                                    isTooBig = book.id in botTooBigIds,
                                    isDownloading = botDownloadingId == book.id,
                                    progress = if (botDownloadingId == book.id) botDownloadProgress else 0f,
                                    onDownload = { requestBotDownload(book) },
                                    onOpen = {
                                        botSavedBooks.firstOrNull { it.id == book.id }?.let(openBotSaved)
                                    },
                                    onOpenInBot = { openInTelegramBot(book) },
                                    onRetryDownload = {
                                        botTooBigIds = botTooBigIds - book.id
                                        requestBotDownload(book)
                                    },
                                    onQuiz = if (onQuizBotBook != null) {
                                        { startBotQuiz(book) }
                                    } else null,
                                    onAskAi = onOpenAiPrompt?.let { ask ->
                                        {
                                            ask(
                                                book.categoryName.ifBlank { null },
                                                book.title,
                                                "عايز أذاكر كتاب «${book.title}» (${book.categoryName} - ${book.sectionName}). اعملي ملخص لأهم أفكاره ونصايح مذاكرة له.",
                                            )
                                        }
                                    },
                                )
                            }
                            if (unifiedSourceFilter != "بوتي" && filteredBotBooks.size > 12) {
                                item(key = "unified_bot_more") {
                                    OutlinedButton(
                                        onClick = { unifiedSourceFilter = "بوتي" },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                    ) {
                                        Text("عرض كل كتب بوتي (${filteredBotBooks.size})", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else if (unifiedSourceFilter == "بوتي") {
                            item(key = "unified_bot_empty") {
                                Text(
                                    text = "لا توجد كتب من بوتي مطابقة للبحث.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 20.dp),
                                )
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
                            val caption = "📚 ${book.title} (${book.subject} • ${book.grade})\n— من مكتبة متراكم البكالوريا"
                            shareLocalPdfFile(context, file, book.title, extraText = caption)
                                .onFailure {
                                    // Fallback to text share if the receiving app refuses binary PDF
                                    sharePdfBook(context, book)
                                        .onFailure { onNotify("تعذر مشاركة ملف PDF") }
                                }
                        }.onFailure { err ->
                            onNotify(err.localizedMessage ?: "تعذر تجهيز الكتاب للمشاركة")
                        }
                        isDownloadingDirect = false
                    }
                } else {
                    sharePdfBook(context, book)
                        .onFailure { onNotify("تعذر مشاركة الكتاب") }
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
            onSaveAiToVault = onSaveAiToVault,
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

// ==================== «بوتي» — مكتبة البوت جوه التطبيق ====================

/** كتاب واحد من كتالوج البوت. */
private data class BotBook(
    val id: String,
    val title: String,
    val description: String,
    val categoryName: String,
    val sectionName: String,
    val isVideo: Boolean,
    val fileName: String,
)

/** كتاب اتحمّل على الجهاز واتحفظ في مجلد التنزيلات. */
private data class BotSavedBook(
    val id: String,
    val title: String,
    val uriString: String,
    val fileName: String,
    val savedAt: Long,
)

/** الملف تجاوز حد الخادم المؤقت للتنزيل المباشر. */
private class BotBookTooBigException : Exception("تعذر تنزيل الملف حالياً من الخادم. أعد المحاولة داخل التطبيق.")

/**
 * فهرس بسيط للكتب اللي التطبيق نزّلها، عشان قسم «اللي نزّلته» يفضل موجود بعد قفل التطبيق.
 * الملفات نفسها بتتحفظ في مجلد التنزيلات العام، مش هنا.
 */
private object BotDownloadsStore {
    private const val INDEX_FILE = "bot_downloads.json"

    fun load(context: Context): List<BotSavedBook> = runCatching {
        val file = File(context.filesDir, INDEX_FILE)
        if (!file.exists()) return emptyList()
        val array = JSONArray(file.readText(Charsets.UTF_8))
        val result = ArrayList<BotSavedBook>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optString("id")
            val uri = item.optString("uri")
            if (id.isEmpty() || uri.isEmpty()) continue
            result.add(
                BotSavedBook(
                    id = id,
                    title = item.optString("title"),
                    uriString = uri,
                    fileName = item.optString("name"),
                    savedAt = item.optLong("at"),
                ),
            )
        }
        result
    }.getOrDefault(emptyList())

    fun save(context: Context, books: List<BotSavedBook>) {
        runCatching {
            val array = JSONArray()
            books.forEach { book ->
                array.put(
                    JSONObject().apply {
                        put("id", book.id)
                        put("title", book.title)
                        put("uri", book.uriString)
                        put("name", book.fileName)
                        put("at", book.savedAt)
                    },
                )
            }
            File(context.filesDir, INDEX_FILE).writeText(array.toString(), Charsets.UTF_8)
        }
    }
}

/**
 * كتالوج البوت وتحميل الكتب، من موقع البوت نفسه:
 * - action=catalog بيرجّع كل الكتب، وبيتقرأ كل مرة عشان أي إضافة أو تعديل أو حذف يبان فوراً.
 * - action=dl&id=... بيرجّع ملف الكتاب نفسه، من غير تسجيل دخول.
 * الكتاب بيتنزّل في ملف مؤقت، وبعدين بيتحفظ في مجلد التنزيلات العام باسمه الحقيقي:
 * MediaStore على أندرويد 10 وأحدث، ومسار التنزيلات القديم قبل كده.
 */
private object BotCatalogueApi {
    private const val ENDPOINT = "https://bacalouria-books-bot.vercel.app/api/miniapp"
    private const val CACHE_TTL_MS = 2 * 60 * 1000L

    @Volatile
    private var cached: List<BotBook>? = null

    @Volatile
    private var cachedAt: Long = 0L

    /** يقرأ كتالوج محفوظ على الجهاز من غير ما يلمس النت. */
    fun parseCached(raw: String): List<BotBook> = runCatching { parse(raw) }.getOrDefault(emptyList())

    suspend fun load(context: Context, forceRefresh: Boolean): Result<List<BotBook>> = withContext(Dispatchers.IO) {
        val snapshot = cached
        val fresh = snapshot != null && System.currentTimeMillis() - cachedAt < CACHE_TTL_MS
        if (!forceRefresh && fresh && snapshot != null) return@withContext Result.success(snapshot)
        runCatching {
            val connection = (URL("$ENDPOINT?action=catalog").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Accept", "application/json")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) error("تعذر تحديث كتالوج البوت (كود $code). جرّب تاني.")
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val parsed = parse(body)
                cached = parsed
                cachedAt = System.currentTimeMillis()
                // نسخة على الجهاز عشان القسم يفتح بيها لو النت قطع.
                BotCatalogueCache.write(context, body)
                parsed
            } finally {
                runCatching { connection.disconnect() }
            }
        }
    }

    /** ينزّل الكتاب ويحفظه في مجلد التنزيلات العام باسمه الحقيقي. */
    suspend fun download(
        context: Context,
        book: BotBook,
        onProgress: (Float) -> Unit,
    ): Result<BotSavedBook> = withContext(Dispatchers.IO) {
        runCatching {
            val extension = when {
                book.isVideo -> ".mp4"
                book.fileName.endsWith(".mp4", ignoreCase = true) -> ".mp4"
                else -> ".pdf"
            }
            val displayName = buildDisplayName(book, extension)
            val mimeType = if (extension == ".mp4") "video/mp4" else "application/pdf"

            val downloadsDir = File(context.cacheDir, "bot_downloads").apply { mkdirs() }
            val safeId = com.example.data.FileBlobRepository.sanitizeFileName(book.id)
            val temp = com.example.data.FileBlobRepository.resolveConfinedFile(downloadsDir, "bot_${safeId}$extension")
            val primaryUrl = URL("$ENDPOINT?action=dl&id=${Uri.encode(book.id)}")
            var connection = (primaryUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 20_000
                readTimeout = 300_000
            }
            try {
                var code = connection.responseCode
                if (code == 413) {
                    runCatching { connection.disconnect() }
                    val fallbackUrl = URL("$ENDPOINT?action=dl&id=${Uri.encode(book.id)}&direct=1")
                    connection = (fallbackUrl.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 20_000
                        readTimeout = 300_000
                    }
                    code = connection.responseCode
                }
                if (code == 413) throw BotBookTooBigException()
                if (code !in 200..299) error("تعذر تحميل الكتاب (كود $code). جرّب تاني.")
                val total = connection.contentLength.toLong()
                connection.inputStream.use { input ->
                    temp.outputStream().use { out ->
                        val buffer = ByteArray(64 * 1024)
                        var written = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            out.write(buffer, 0, read)
                            written += read
                            if (total > 0L) {
                                onProgress((written.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
            } finally {
                runCatching { connection.disconnect() }
            }

            if (temp.length() <= 0L) {
                temp.delete()
                error("الملف اللي رجع من السيرفر فاضي. جرّب تاني.")
            }

            val saved = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    publishToMediaStore(context, temp, displayName, mimeType)
                } else {
                    publishToLegacyDownloads(context, temp, displayName)
                }
            } finally {
                temp.delete()
            }
            onProgress(1f)
            BotSavedBook(
                id = book.id,
                title = book.title,
                uriString = saved.toString(),
                fileName = displayName,
                savedAt = System.currentTimeMillis(),
            )
        }
    }

    private fun buildDisplayName(book: BotBook, extension: String): String {
        val raw = book.title.ifBlank { book.fileName.ifBlank { book.id } }
        val cleaned = raw
            .replace('/', ' ')
            .replace('\\', ' ')
            .replace(':', ' ')
            .replace('*', ' ')
            .replace('?', ' ')
            .replace('"', ' ')
            .replace('<', ' ')
            .replace('>', ' ')
            .replace('|', ' ')
            .trim()
            .take(80)
            .ifBlank { "book_${book.id}" }
        return cleaned + extension
    }

    /** أندرويد 10 وأحدث: مجلد التنزيلات العام عن طريق MediaStore، من غير أي صلاحية. */
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun publishToMediaStore(
        context: Context,
        source: File,
        desiredName: String,
        mimeType: String,
    ): Uri {
        val resolver = context.contentResolver
        val finalName = uniqueMediaStoreName(resolver, desiredName)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, finalName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val uri = resolver.insert(collection, values) ?: error("تعذر إنشاء الملف في مجلد التنزيلات.")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { input -> input.copyTo(out, 64 * 1024) }
            } ?: error("تعذر الكتابة في مجلد التنزيلات.")
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
        return uri
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun uniqueMediaStoreName(resolver: android.content.ContentResolver, desiredName: String): String {
        var candidate = desiredName
        var counter = 1
        while (mediaStoreNameTaken(resolver, candidate) && counter < 50) {
            counter += 1
            candidate = withCounterSuffix(desiredName, counter)
        }
        return candidate
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun mediaStoreNameTaken(resolver: android.content.ContentResolver, name: String): Boolean {
        val projection = arrayOf(MediaStore.MediaColumns._ID)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
        return runCatching {
            resolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                arrayOf(name),
                null,
            )?.use { cursor -> cursor.moveToFirst() } ?: false
        }.getOrDefault(false)
    }

    /** قبل أندرويد 10: مسار التنزيلات القديم، ومحتاج صلاحية الكتابة. */
    private fun publishToLegacyDownloads(
        context: Context,
        source: File,
        desiredName: String,
    ): Uri {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!downloads.exists()) downloads.mkdirs()
        var target = File(downloads, desiredName)
        var counter = 1
        while (target.exists() && counter < 50) {
            counter += 1
            target = File(downloads, withCounterSuffix(desiredName, counter))
        }
        source.copyTo(target, overwrite = false)
        runCatching {
            MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), null, null)
        }
        return Uri.fromFile(target)
    }

    private fun withCounterSuffix(name: String, counter: Int): String {
        val dot = name.lastIndexOf('.')
        return if (dot <= 0) {
            "$name ($counter)"
        } else {
            name.substring(0, dot) + " ($counter)" + name.substring(dot)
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
            val fileName = item.optString("f").trim()
            if (id.isEmpty() || title.isEmpty()) continue
            // موقع البوت نفسه بيستبعد صفحات HTML من قائمة الكتب، فبنعمل زيه بالظبط.
            if (fileName.endsWith(".html", ignoreCase = true) || fileName.endsWith(".htm", ignoreCase = true)) {
                continue
            }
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
                    fileName = fileName,
                ),
            )
        }
        return result.sortedBy { it.title }
    }
}

@Composable
private fun ColumnScope.BotLibraryTab(
    onNotify: (String) -> Unit,
    onOpenLocalPdf: (LocalPdfItem) -> Unit,
    onQuizBook: ((
        title: String,
        description: String,
        category: String,
        section: String,
        uriString: String,
    ) -> Unit)? = null,
    onAskAi: ((BotBook) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var quizAfterDownload by remember { mutableStateOf<String?>(null) }

    // المقدمة بتظهر مرة واحدة بس في أول استخدام، وبعد كده التاب بيفتح على قائمة الكتب على طول.
    val botPrefs = remember(context) {
        context.getSharedPreferences("bot_library_prefs", Context.MODE_PRIVATE)
    }
    // آخر نسخة من الكتالوج محفوظة على الجهاز: التاب بيفتح بيها فوراً من غير نت،
    // وبعدين بيحدّث نفسه في الخلفية.
    val cachedSnapshot = remember(context) { BotCatalogueCache.read(context) }
    var started by remember { mutableStateOf(botPrefs.getBoolean("started", false)) }
    var catalogue by remember { mutableStateOf<List<BotBook>>(emptyList()) }
    var isLoading by remember { mutableStateOf(cachedSnapshot == null) }
    var lastUpdatedAt by remember { mutableStateOf(cachedSnapshot?.savedAt ?: 0L) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var selectedSection by remember { mutableStateOf("الكل") }
    var selectedCategory by remember { mutableStateOf("الكل") }
    var sortMode by remember { mutableStateOf(BotSortMode.ALPHABETICAL) }
    var showAllSaved by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var downloadProgress by remember { mutableStateOf(0f) }
    var savedBooks by remember { mutableStateOf<List<BotSavedBook>>(emptyList()) }
    var tooBigIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingBook by remember { mutableStateOf<BotBook?>(null) }

    LaunchedEffect(Unit) { savedBooks = BotDownloadsStore.load(context) }

    // النسخة المحفوظة بتتقرأ ونشتغل عليها برة الـ main thread، عشان التاب يفتح من غير تهنيج.
    LaunchedEffect(Unit) {
        val snapshot = cachedSnapshot ?: return@LaunchedEffect
        val books = withContext(Dispatchers.IO) { BotCatalogueApi.parseCached(snapshot.raw) }
        if (catalogue.isEmpty()) catalogue = books
        // كاش فاضي أو تالف: نسيب السبينر لحد ما النت يرجّع القائمة.
        if (books.isNotEmpty()) isLoading = false
    }

    LaunchedEffect(refreshKey) {
        // لو عندنا نسخة محفوظة بنعرضها على طول ومش بنغطي الشاشة بسبينر.
        if (catalogue.isEmpty()) isLoading = true
        errorText = null
        BotCatalogueApi.load(context, forceRefresh = refreshKey > 0)
            .onSuccess {
                catalogue = it
                lastUpdatedAt = System.currentTimeMillis()
                errorText = null
            }
            .onFailure {
                errorText = it.localizedMessage ?: "تعذر تحميل كتالوج البوت. اتأكد من الإنترنت وجرّب تاني."
            }
        isLoading = false
    }

    val openSaved: (BotSavedBook) -> Unit = { saved ->
        // ممكن الطالب يمسح الملف من التنزيلات، فبنشوفه موجود فعلاً قبل ما نفتح.
        val exists = runCatching {
            context.contentResolver.openFileDescriptor(Uri.parse(saved.uriString), "r")?.use { true } ?: false
        }.getOrDefault(false)
        if (exists) {
            onOpenLocalPdf(LocalPdfItem(uriString = saved.uriString, title = saved.title))
        } else {
            savedBooks = savedBooks.filterNot { it.id == saved.id }
            BotDownloadsStore.save(context, savedBooks)
            onNotify("ملف «${saved.title}» مش موجود في التنزيلات. نزّله تاني.")
        }
    }

    val openInBot: (BotBook) -> Unit = { _ ->
        onNotify("التنزيل متاح داخل التطبيق مباشرة بدون تحويل للبوت.")
    }

    val startDownload: (BotBook) -> Unit = { book ->
        if (downloadingId == null) {
            scope.launch {
                downloadingId = book.id
                downloadProgress = 0f
                BotCatalogueApi.download(context, book) { value -> downloadProgress = value }
                    .onSuccess { saved ->
                        savedBooks = (listOf(saved) + savedBooks.filterNot { it.id == saved.id })
                        BotDownloadsStore.save(context, savedBooks)
                        onNotify("تم تنزيل «${saved.title}» في مجلد التنزيلات")
                        if (quizAfterDownload == saved.id) {
                            quizAfterDownload = null
                            onQuizBook?.invoke(
                                saved.title,
                                book.description,
                                book.categoryName,
                                book.sectionName,
                                saved.uriString,
                            )
                        } else {
                            onOpenLocalPdf(LocalPdfItem(uriString = saved.uriString, title = saved.title))
                        }
                    }
                    .onFailure { error ->
                        if (error is BotBookTooBigException) {
                            tooBigIds = tooBigIds + book.id
                            onNotify("تعذر تنزيل هذا الملف حالياً بسبب حد الخادم. يمكنك إعادة المحاولة داخل التطبيق.")
                        } else {
                            onNotify(error.localizedMessage ?: "تعذر تحميل الكتاب. جرّب تاني.")
                        }
                    }
                downloadingId = null
                downloadProgress = 0f
            }
        }
    }

    // قبل أندرويد 10 لازم صلاحية الكتابة عشان الكتاب يوصل لمجلد التنزيلات العام.
    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val book = pendingBook
        pendingBook = null
        if (granted && book != null) {
            startDownload(book)
        } else if (!granted) {
            onNotify("من غير صلاحية التخزين مش هنقدر نحفظ الكتاب في مجلد التنزيلات.")
        }
    }

    val requestDownload: (BotBook) -> Unit = { book ->
        val needsLegacyPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        if (needsLegacyPermission) {
            pendingBook = book
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            startDownload(book)
        }
    }

    // امتحان من الكتاب: لو النسخة مش منزّلة، بننزّلها الأول وبعدين نبدأ الأسئلة.
    val startQuiz: (BotBook) -> Unit = { book ->
        val saved = savedBooks.firstOrNull { it.id == book.id }
        when {
            saved != null -> onQuizBook?.invoke(
                book.title,
                book.description,
                book.categoryName,
                book.sectionName,
                saved.uriString,
            )
            downloadingId == null -> {
                quizAfterDownload = book.id
                requestDownload(book)
            }
            else -> onNotify("استنى التنزيل اللي شغال يخلص الأول.")
        }
    }

    val sectionFilters = remember(catalogue) {
        listOf("الكل") + catalogue
            .groupBy { it.sectionName }
            .entries
            .sortedByDescending { it.value.size }
            .map { it.key }
    }
    val sectionCounts = remember(catalogue) { catalogue.groupingBy { it.sectionName }.eachCount() }
    // المواد بتتغيّر مع القسم المختار، فبنعرض مواد القسم اللي هو فاتحه بس.
    val categoryFilters = remember(catalogue, selectedSection) {
        val base = if (selectedSection == "الكل") {
            catalogue
        } else {
            catalogue.filter { it.sectionName == selectedSection }
        }
        listOf("الكل") + base
            .groupBy { it.categoryName }
            .entries
            .sortedByDescending { it.value.size }
            .map { it.key }
    }
    val categoryCounts = remember(catalogue, selectedSection) {
        val base = if (selectedSection == "الكل") {
            catalogue
        } else {
            catalogue.filter { it.sectionName == selectedSection }
        }
        base.groupingBy { it.categoryName }.eachCount()
    }
    val visibleBooks = remember(catalogue, query, selectedSection, selectedCategory) {
        val q = query.trim()
        catalogue.filter { book ->
            val matchSection = selectedSection == "الكل" || book.sectionName == selectedSection
            val matchCategory = selectedCategory == "الكل" || book.categoryName == selectedCategory
            val matchQuery = q.isEmpty() ||
                book.title.contains(q, ignoreCase = true) ||
                book.description.contains(q, ignoreCase = true) ||
                book.categoryName.contains(q, ignoreCase = true) ||
                book.sectionName.contains(q, ignoreCase = true)
            matchSection && matchCategory && matchQuery
        }
            // لو الكتالوج فيه كتابين بنفس الـ id، القائمة كانت هتقع بسبب تكرار الـ key.
            .distinctBy { it.id }
            .sortedBy { it.title }
    }
    // لما الترتيب يكون «حسب القسم» أو «حسب المادة» بنقسم القائمة لمجموعات بعناوين.
    val visibleGroups = remember(visibleBooks, sortMode) {
        when (sortMode) {
            BotSortMode.ALPHABETICAL -> emptyList()
            BotSortMode.BY_SECTION -> visibleBooks
                .groupBy { it.sectionName }
                .entries
                .sortedBy { it.key }
                .map { it.key to it.value }
            BotSortMode.BY_CATEGORY -> visibleBooks
                .groupBy { it.categoryName }
                .entries
                .sortedBy { it.key }
                .map { it.key to it.value }
        }
    }

    val bookCard: @Composable (BotBook) -> Unit = { book ->
        BotBookCard(
            book = book,
            isDownloaded = savedBooks.any { it.id == book.id },
            isTooBig = book.id in tooBigIds,
            isDownloading = downloadingId == book.id,
            progress = if (downloadingId == book.id) downloadProgress else 0f,
            onDownload = { requestDownload(book) },
            onOpen = {
                savedBooks.firstOrNull { it.id == book.id }?.let(openSaved)
            },
            onOpenInBot = { openInBot(book) },
            onRetryDownload = {
                tooBigIds = tooBigIds - book.id
                requestDownload(book)
            },
            onQuiz = if (onQuizBook != null) {
                { startQuiz(book) }
            } else {
                null
            },
            onAskAi = onAskAi?.let { ask -> { ask(book) } },
        )
    }

    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // المقدمة بقت بانر بيتقفل، مش بوابة: الكتب بتظهر تحته على طول.
        if (!started) {
            item(key = "bot_intro") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Send,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "مكتبة بوتي",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Text(
                            text = "كل الكتب تُنزّل وتُقرأ داخل التطبيق مباشرة بدون تحويل لأي بوت خارجي: ابحث واضغط تنزيل، ويُحفظ الملف على جهازك وتفتحه هنا فوراً.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        TextButton(
                            onClick = {
                                started = true
                                botPrefs.edit().putBoolean("started", true).apply()
                                if (catalogue.isEmpty()) refreshKey += 1
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("bot_start_button"),
                        ) {
                            Text("تمام، فهمت", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }
        }

        item(key = "bot_header") {
            val subtitle = when {
                catalogue.isNotEmpty() && lastUpdatedAt > 0L ->
                    "${catalogue.size} كتاب • آخر تحديث ${BotCatalogueCache.ageLabel(lastUpdatedAt)}"
                catalogue.isNotEmpty() -> "${catalogue.size} كتاب"
                isLoading -> "بنحدّث القائمة…"
                else -> "لسه مفيش قائمة محفوظة"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "مكتبة بوتي",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = { refreshKey += 1 },
                    shape = RoundedCornerShape(14.dp),
                    enabled = !isLoading,
                    modifier = Modifier.height(48.dp),
                ) {
                    if (isLoading && catalogue.isNotEmpty()) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تحديث")
                    }
                }
            }
        }

        item(key = "bot_search") {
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
            item(key = "bot_sections") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(sectionFilters) { section ->
                        val count = if (section == "الكل") catalogue.size else sectionCounts[section] ?: 0
                        FilterChip(
                            selected = selectedSection == section,
                            onClick = {
                                selectedSection = section
                                // المواد بتخص القسم، فبنرجّع اختيار المادة لأول ما القسم يتغيّر.
                                selectedCategory = "الكل"
                            },
                            label = { Text("$section ($count)") },
                        )
                    }
                }
            }
        }

        if (categoryFilters.size > 1) {
            item(key = "bot_categories") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categoryFilters) { category ->
                        val count = if (category == "الكل") {
                            categoryCounts.values.sum()
                        } else {
                            categoryCounts[category] ?: 0
                        }
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            label = { Text("$category ($count)") },
                        )
                    }
                }
            }
        }

        if (catalogue.isNotEmpty()) {
            item(key = "bot_sort") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "ترتيب:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BotSortMode.entries.toList()) { mode ->
                            FilterChip(
                                selected = sortMode == mode,
                                onClick = { sortMode = mode },
                                label = { Text(mode.label) },
                            )
                        }
                    }
                }
            }
        }

        if (savedBooks.isNotEmpty()) {
            item(key = "bot_saved_header") {
                Text(
                    text = "اللي نزّلته على جهازك (${savedBooks.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            val shownSaved = if (showAllSaved) savedBooks else savedBooks.take(3)
            items(shownSaved, key = { "saved_${it.id}" }) { saved ->
                BotSavedCard(saved = saved, onOpen = { openSaved(saved) })
            }
            if (savedBooks.size > 3) {
                item(key = "bot_saved_toggle") {
                    TextButton(
                        onClick = { showAllSaved = !showAllSaved },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (showAllSaved) "أقل" else "عرض الكل (${savedBooks.size})",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
            item(key = "bot_all_books") {
                Text(
                    text = "كل الكتب",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        when {
            isLoading && catalogue.isEmpty() -> {
                item(key = "bot_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.5.dp)
                    }
                }
            }

            errorText != null && catalogue.isEmpty() -> {
                item(key = "bot_error") {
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
                                text = errorText.orEmpty(),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            OutlinedButton(
                                onClick = { refreshKey += 1 },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text("جرّب تاني")
                            }
                        }
                    }
                }
            }

            visibleBooks.isEmpty() -> {
                item(key = "bot_empty") {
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
            }

            else -> {
                // لو التحديث فشل وعندنا نسخة محفوظة، بنكمل بيها وبنقول للمستخدم إنها قديمة.
                if (errorText != null) {
                    item(key = "bot_stale_notice") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "بنعرض نسخة محفوظة ${BotCatalogueCache.ageLabel(lastUpdatedAt)} — التحديث فشل.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { refreshKey += 1 }) {
                                    Text("تحديث")
                                }
                            }
                        }
                    }
                }

                if (sortMode == BotSortMode.ALPHABETICAL) {
                    items(visibleBooks, key = { it.id }) { book -> bookCard(book) }
                } else {
                    visibleGroups.forEach { (label, books) ->
                        item(key = "bot_group_$label") {
                            BotGroupHeader(label = label, count = books.size)
                        }
                        items(books, key = { it.id }) { book -> bookCard(book) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BotBookCard(
    book: BotBook,
    isDownloaded: Boolean,
    isTooBig: Boolean,
    isDownloading: Boolean,
    progress: Float,
    onDownload: () -> Unit,
    onOpen: () -> Unit,
    onOpenInBot: () -> Unit,
    onRetryDownload: () -> Unit = {},
    onQuiz: (() -> Unit)? = null,
    onAskAi: (() -> Unit)? = null,
) {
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
            Row(verticalAlignment = Alignment.Top) {
                BotBookInitial(title = book.title, isVideo = book.isVideo)
                Spacer(modifier = Modifier.width(10.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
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
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BotTag(book.categoryName)
                BotTag(book.sectionName)
                if (book.isVideo) BotTag("فيديو")
                Spacer(modifier = Modifier.weight(1f))
                BotStatusPill(
                    isDownloaded = isDownloaded,
                    isTooBig = isTooBig,
                    isDownloading = isDownloading,
                )
            }

            if (isDownloading) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "بننزّل… ${(progress.coerceIn(0f, 1f) * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else if (isDownloaded) {
                Button(
                    onClick = onOpen,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("افتح الكتاب", fontWeight = FontWeight.Bold)
                }
            } else if (isTooBig) {
                Button(
                    onClick = onRetryDownload,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إعادة التنزيل داخل التطبيق", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onDownload,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تنزيل", fontWeight = FontWeight.Bold)
                }
            }

            // اختبر نفسك أو اسأل المساعد الذكي عن الكتاب بضغطة واحدة
            if (!book.isVideo && (onQuiz != null || onAskAi != null)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (onQuiz != null) {
                        OutlinedButton(
                            onClick = onQuiz,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Icon(Icons.Filled.Quiz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("اختبرني", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    if (onAskAi != null) {
                        OutlinedButton(
                            onClick = onAskAi,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("اسأل AI", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BotSavedCard(saved: BotSavedBook, onOpen: () -> Unit) {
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
                text = saved.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "محفوظ في مجلد التنزيلات: ${saved.fileName}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            OutlinedButton(
                onClick = onOpen,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("افتح الكتاب", fontWeight = FontWeight.Bold)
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


/** أول حرف من اسم الكتاب في دايرة ملوّنة — بيدّي الكارت شكل كتاب مش بلوك نص. */
@Composable
private fun BotBookInitial(title: String, isVideo: Boolean) {
    val letter = title.trim().firstOrNull()?.toString().orEmpty()
    Surface(
        shape = CircleShape,
        color = if (isVideo) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        },
        modifier = Modifier.size(42.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (letter.isEmpty()) {
                Icon(
                    imageVector = if (isVideo) Icons.Filled.PlayCircleOutline else Icons.Filled.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                Text(
                    text = letter,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** حالة الكتاب على الكارت: منزّل / بيتنزّل / متاح من البوت / متاح. */
@Composable
private fun BotStatusPill(isDownloaded: Boolean, isTooBig: Boolean, isDownloading: Boolean) {
    val (label, container, content) = when {
        isDownloaded -> Triple(
            "منزّل",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
        isDownloading -> Triple(
            "بيتنزّل",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
        isTooBig -> Triple(
            "إعادة المحاولة",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
        )
        else -> Triple(
            "متاح",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Surface(shape = RoundedCornerShape(999.dp), color = container) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = content,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

/** عنوان مجموعة لما الترتيب يكون حسب القسم أو المادة. */
@Composable
private fun BotGroupHeader(label: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "($count)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** طرق ترتيب كتب بوتي. */
private enum class BotSortMode(val label: String) {
    ALPHABETICAL("أبجدي"),
    BY_SECTION("حسب القسم"),
    BY_CATEGORY("حسب المادة"),
}
