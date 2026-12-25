package com.example.ui.screens

import android.graphics.Bitmap
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BaccalaureateDefaults
import com.example.data.FileBlobRepository
import com.example.data.LibraryBook
import com.example.data.LibraryDefaults
import com.example.data.UiState
import com.example.utils.decodeSafeBitmapFromUri
import com.example.utils.resolveDocumentDisplayName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
fun OwnerLibraryTab(
    booksState: UiState<List<LibraryBook>>,
    onSaveBook: (
        existingBookId: String?,
        title: String,
        subject: String,
        academicYear: String,
        grade: String,
        term: String,
        track: String,
        category: String,
        description: String,
        pdfUrl: String,
        pdfBlobId: String?,
        coverUrl: String?,
        coverBlobId: String?,
        coverTheme: String,
        fileSizeLabel: String?,
        pagesCount: Long,
        published: Boolean,
        onDone: () -> Unit,
    ) -> Unit,
    onTogglePublished: (LibraryBook) -> Unit,
    onDeleteBook: (String) -> Unit,
    blobRepository: FileBlobRepository? = null,
    onNotify: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var editingBookId by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf(BaccalaureateDefaults.subjects.first()) }
    var academicYear by remember { mutableStateOf(LibraryDefaults.academicYears.first()) }
    var grade by remember { mutableStateOf(LibraryDefaults.grades.first()) }
    var term by remember { mutableStateOf(LibraryDefaults.terms.first()) }
    var track by remember { mutableStateOf(LibraryDefaults.tracks.first()) }
    var category by remember { mutableStateOf(LibraryDefaults.categories[1]) }
    var description by remember { mutableStateOf("") }
    var pdfUrl by remember { mutableStateOf("") }
    var pdfBlobId by remember { mutableStateOf<String?>(null) }
    var uploadedPdfName by remember { mutableStateOf<String?>(null) }
    var coverUrl by remember { mutableStateOf("") }
    var coverBlobId by remember { mutableStateOf<String?>(null) }
    var uploadedCoverName by remember { mutableStateOf<String?>(null) }
    var coverTheme by remember { mutableStateOf(LibraryDefaults.coverThemes.first().key) }
    var fileSizeLabel by remember { mutableStateOf("") }
    var pagesText by remember { mutableStateOf("") }
    var published by remember { mutableStateOf(true) }
    var listFilter by remember { mutableStateOf("الكل") }
    var viewingPdf by remember { mutableStateOf<Pair<Uri, String>?>(null) }
    var openingBookId by remember { mutableStateOf<String?>(null) }

    // فتح الكتاب جوه التطبيق، سواء كان مرفوع على السحابة أو رابط مباشر.
    viewingPdf?.let { entry ->
        PdfViewerDialog(
            uri = entry.first,
            title = entry.second,
            onDismiss = { viewingPdf = null },
        )
    }

    var isUploadingCover by remember { mutableStateOf(false) }
    var isUploadingPdf by remember { mutableStateOf(false) }
    var pdfUploadProgress by remember { mutableStateOf<Float?>(null) }

    val coverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri == null || blobRepository == null) return@rememberLauncherForActivityResult
        scope.launch {
            isUploadingCover = true
            runCatching {
                val baseName = resolveDocumentDisplayName(context, uri)
                    .substringBeforeLast(".")
                    .ifBlank { "cover" }
                val displayName = "${baseName}.jpg".take(140)
                val bytes = withContext(Dispatchers.IO) {
                    val decoded = decodeSafeBitmapFromUri(context, uri, maxDimension = 1200)
                        ?: error("تعذر قراءة صورة الغلاف. جرّب اختيار صورة بصيغة JPG أو PNG.")
                    val out = ByteArrayOutputStream()
                    decoded.compress(Bitmap.CompressFormat.JPEG, 86, out)
                    decoded.recycle()
                    val encoded = out.toByteArray()
                    require(encoded.isNotEmpty()) { "تعذر ضغط صورة الغلاف." }
                    encoded
                }
                val uploaded = blobRepository.uploadBytes(
                    kind = "BOOK_COVER",
                    name = displayName,
                    mime = "image/jpeg",
                    bytes = bytes,
                ).getOrThrow()
                blobRepository.preCacheUploadedBlob(context, uploaded.blobId, uploaded.name, bytes)
                coverBlobId = uploaded.blobId
                uploadedCoverName = uploaded.name
                onNotify("تم رفع صورة الغلاف بنجاح ✨")
            }.onFailure { err ->
                onNotify(err.localizedMessage ?: "تعذر رفع صورة الغلاف")
            }
            isUploadingCover = false
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null || blobRepository == null) return@rememberLauncherForActivityResult
        scope.launch {
            isUploadingPdf = true
            pdfUploadProgress = 0f
            runCatching {
                val displayName = resolveDocumentDisplayName(context, uri).ifBlank { "book.pdf" }
                val mime = context.contentResolver.getType(uri) ?: "application/pdf"
                val uploaded = blobRepository.uploadUri(
                    context = context,
                    uri = uri,
                    kind = "BOOK_PDF",
                    displayName = displayName,
                    mime = mime,
                    onProgress = { done, total ->
                        pdfUploadProgress = if (total > 0) done.toFloat() / total.toFloat() else 1f
                    },
                ).getOrThrow()
                pdfBlobId = uploaded.blobId
                uploadedPdfName = uploaded.name
                fileSizeLabel = FileBlobRepository.formatBytes(uploaded.sizeBytes)
                if (title.isBlank()) {
                    title = displayName.substringBeforeLast(".").take(140)
                }
                onNotify("تم رفع ملف الكتاب (${FileBlobRepository.formatBytes(uploaded.sizeBytes)}) بنجاح 📚")
            }.onFailure { err ->
                onNotify(err.localizedMessage ?: "تعذر رفع ملف PDF")
            }
            isUploadingPdf = false
            pdfUploadProgress = null
        }
    }

    val resetForm = {
        editingBookId = null
        title = ""
        description = ""
        pdfUrl = ""
        pdfBlobId = null
        uploadedPdfName = null
        coverUrl = ""
        coverBlobId = null
        uploadedCoverName = null
        fileSizeLabel = ""
        pagesText = ""
        published = true
    }

    val loadBookForEdit: (LibraryBook) -> Unit = { book ->
        editingBookId = book.id
        title = book.title
        subject = book.subject
        academicYear = book.academicYear
        grade = book.grade
        term = book.term
        track = book.track
        category = book.category
        description = book.description
        pdfUrl = book.pdfUrl
        pdfBlobId = book.pdfBlobId?.takeIf { it.isNotBlank() }
        uploadedPdfName = if (!book.pdfBlobId.isNullOrBlank()) "ملف PDF مرفوع مسبقاً" else null
        coverUrl = book.coverUrl.orEmpty()
        coverBlobId = book.coverBlobId?.takeIf { it.isNotBlank() }
        uploadedCoverName = if (!book.coverBlobId.isNullOrBlank()) "غلاف مرفوع مسبقاً" else null
        coverTheme = book.coverTheme
        fileSizeLabel = book.fileSizeLabel.orEmpty()
        pagesText = if (book.pagesCount > 0) book.pagesCount.toString() else ""
        published = book.published
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = if (editingBookId == null) "إضافة كتاب أو ملزمة PDF جديدة" else "تعديل بيانات الكتاب المحدد",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )

        // Live cover preview card
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BookCoverArt(
                title = title.ifBlank { "عنوان الكتاب" },
                subject = subject,
                academicYear = academicYear,
                category = category,
                coverUrl = coverUrl.ifBlank { null },
                coverBlobId = coverBlobId,
                blobRepository = blobRepository,
                coverThemeKey = coverTheme,
                showRetryOnFailure = true,
                modifier = Modifier
                    .width(96.dp)
                    .aspectRatio(0.72f),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("معاينة الغلاف المباشرة", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "ارفع صورة الغلاف مباشرة من جهازك أو اختر لون الغلاف أو ضع رابط صورة.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LibraryDefaults.coverThemes) { preset ->
                        val isSelected = coverTheme == preset.key
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(preset.startColor, preset.endColor)))
                                .then(
                                    if (isSelected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                    else Modifier,
                                )
                                .clickable { coverTheme = preset.key },
                        )
                    }
                }
            }
        }

        // Direct Upload Cover & PDF Action Cards
        if (blobRepository != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "رفع مباشر من جهازك (حتى 50 ميجابايت)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                coverPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            enabled = !isUploadingCover && !isUploadingPdf,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("owner_upload_cover_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            if (isUploadingCover) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (coverBlobId != null) "تغيير الغلاف" else "رفع الغلاف",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        Button(
                            onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                            enabled = !isUploadingPdf && !isUploadingCover,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("owner_upload_pdf_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            if (isUploadingPdf) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (pdfBlobId != null) "تغيير PDF" else "رفع ملف PDF",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    if (isUploadingPdf) {
                        val pct = ((pdfUploadProgress ?: 0f) * 100f).toInt().coerceIn(0, 100)
                        Text(
                            text = "جاري رفع الكتاب إلى السحابة... $pct%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        LinearProgressIndicator(
                            progress = { (pdfUploadProgress ?: 0f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (!coverBlobId.isNullOrBlank()) {
                        UploadedBadgeRow(
                            icon = Icons.Filled.Image,
                            label = uploadedCoverName ?: "غلاف مرفوع من الجهاز",
                            onClear = {
                                coverBlobId = null
                                uploadedCoverName = null
                            },
                        )
                    }
                    if (!pdfBlobId.isNullOrBlank()) {
                        UploadedBadgeRow(
                            icon = Icons.Filled.PictureAsPdf,
                            label = buildString {
                                append(uploadedPdfName ?: "ملف PDF مرفوع")
                                if (fileSizeLabel.isNotBlank()) append(" ($fileSizeLabel)")
                            },
                            onClear = {
                                pdfBlobId = null
                                uploadedPdfName = null
                            },
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { if (it.length <= 140) title = it },
            label = { Text("اسم الكتاب / الملزمة *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("owner_book_title_input"),
            shape = RoundedCornerShape(14.dp),
        )

        OutlinedTextField(
            value = pdfUrl,
            onValueChange = { if (it.length <= 800) pdfUrl = it },
            label = {
                Text(
                    if (pdfBlobId != null) "رابط تحميل بديل (اختياري)"
                    else "أو رابط تحميل PDF / Google Drive",
                )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("owner_book_url_input"),
            shape = RoundedCornerShape(14.dp),
        )

        OutlinedTextField(
            value = coverUrl,
            onValueChange = { if (it.length <= 800) coverUrl = it },
            label = { Text("رابط صورة الغلاف (اختياري إذا لم ترفع غلافاً)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )

        Text("السنة الدراسية", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(LibraryDefaults.academicYears) { y ->
                FilterChip(selected = academicYear == y, onClick = { academicYear = y }, label = { Text(y) })
            }
        }
        OutlinedTextField(
            value = academicYear,
            onValueChange = { if (it.length <= 24) academicYear = it },
            label = { Text("أو اكتب السنة الدراسية (مثال: 2025/2026)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )

        Text("الصف الدراسي", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(LibraryDefaults.grades) { g ->
                FilterChip(selected = grade == g, onClick = { grade = g }, label = { Text(g) })
            }
        }

        Text("الترم", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(LibraryDefaults.terms) { t ->
                FilterChip(selected = term == t, onClick = { term = t }, label = { Text(t) })
            }
        }

        Text("المادة", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(BaccalaureateDefaults.subjects) { s ->
                FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
            }
        }

        Text("النوع", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(LibraryDefaults.categories) { c ->
                FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
            }
        }

        Text("الشعبة", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(LibraryDefaults.tracks) { tr ->
                FilterChip(selected = track == tr, onClick = { track = tr }, label = { Text(tr) })
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = pagesText,
                onValueChange = { pagesText = it.filter(Char::isDigit).take(4) },
                label = { Text("عدد الصفحات") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = fileSizeLabel,
                onValueChange = { if (it.length <= 30) fileSizeLabel = it },
                label = { Text("الحجم (مثال 12 MB)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
            )
        }

        OutlinedTextField(
            value = description,
            onValueChange = { if (it.length <= 600) description = it },
            label = { Text("وصف مختصر لمحتوى الملف") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )

        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("مين يقدر يشوف الملف ده؟", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !published,
                    onClick = { published = false },
                    label = { Text("خاص — محفوظ عندي") },
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.weight(1f).testTag("owner_book_private_chip"),
                )
                FilterChip(
                    selected = published,
                    onClick = { published = true },
                    label = { Text("عام — لكل الطلبة") },
                    leadingIcon = { Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.weight(1f).testTag("owner_book_public_chip"),
                )
            }
            Text(
                text = if (published) {
                    "كل الطلبة هيقدروا ينزّلوا الملف ويقرّوه من المكتبة."
                } else {
                    "بيتحفظ في حسابك لوحدك، الطلبة مش هيشوفوه، ومش بيتحذف غير لما تحذفه انت بنفسك."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val pages = pagesText.toLongOrNull()?.coerceIn(0L, 5000L) ?: 0L
                    onSaveBook(
                        editingBookId,
                        title,
                        subject,
                        academicYear,
                        grade,
                        term,
                        track,
                        category,
                        description,
                        pdfUrl,
                        pdfBlobId,
                        coverUrl.ifBlank { null },
                        coverBlobId,
                        coverTheme,
                        fileSizeLabel.ifBlank { null },
                        pages,
                        published,
                        resetForm,
                    )
                },
                enabled = !isUploadingCover && !isUploadingPdf,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("owner_save_book_button"),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (editingBookId == null) "إضافة للمكتبة" else "حفظ التعديلات")
            }
            if (editingBookId != null) {
                OutlinedButton(
                    onClick = resetForm,
                    modifier = Modifier.height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("إلغاء")
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

        when (booksState) {
            UiState.Loading -> Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
            is UiState.Error -> Text(booksState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            is UiState.Success -> {
                val books = booksState.data
                val privateCount = books.count { !it.published }
                val publicCount = books.size - privateCount
                Text("الكتب والملازم المضافة (${books.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("الكل", "عام", "خاص").forEach { option ->
                        FilterChip(
                            selected = listFilter == option,
                            onClick = { listFilter = option },
                            label = {
                                Text(
                                    when (option) {
                                        "عام" -> "عام ($publicCount)"
                                        "خاص" -> "خاص ($privateCount)"
                                        else -> "الكل (${books.size})"
                                    },
                                )
                            },
                        )
                    }
                }
                val shownBooks = when (listFilter) {
                    "عام" -> books.filter { it.published }
                    "خاص" -> books.filter { !it.published }
                    else -> books
                }
                if (books.isEmpty()) {
                    Text(
                        text = "لم تضف أي ملف PDF بعد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (shownBooks.isEmpty()) {
                    Text(
                        text = if (listFilter == "خاص") "مفيش ملفات خاصة عندك." else "مفيش ملفات عامة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    shownBooks.forEach { book ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                BookCoverArt(
                                    title = book.title,
                                    subject = book.subject,
                                    academicYear = book.academicYear,
                                    category = book.category,
                                    coverUrl = book.coverUrl,
                                    coverBlobId = book.coverBlobId,
                                    blobRepository = blobRepository,
                                    coverThemeKey = book.coverTheme,
                                    modifier = Modifier
                                        .width(50.dp)
                                        .aspectRatio(0.72f),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(book.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${book.subject} • ${book.academicYear} • ${book.term}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = buildString {
                                            append(if (book.published) "عام • لكل الطلبة (${book.downloadCount} تحميل)" else "خاص • محفوظ عندك فقط")
                                            if (book.hasDirectPdf) append(" • مرفوع مباشرة")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (book.published) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                    )
                                }
                                IconButton(
                                    enabled = openingBookId != book.id,
                                    onClick = {
                                        val blobId = book.pdfBlobId
                                        val repository = blobRepository
                                        when {
                                            !blobId.isNullOrBlank() && repository != null -> {
                                                openingBookId = book.id
                                                scope.launch {
                                                    repository.downloadBlobToCache(
                                                        context = context,
                                                        blobId = blobId,
                                                        fileNameHint = "${book.title}.pdf",
                                                        onProgress = { _, _ -> },
                                                    ).onSuccess { file ->
                                                        viewingPdf = Uri.fromFile(file) to book.title
                                                    }.onFailure { err ->
                                                        onNotify(err.localizedMessage ?: "تعذر فتح الملف")
                                                    }
                                                    openingBookId = null
                                                }
                                            }

                                            book.pdfUrl.isNotBlank() -> {
                                                try {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(book.pdfUrl)),
                                                    )
                                                } catch (_: Exception) {
                                                    onNotify("تعذر فتح رابط الملف")
                                                }
                                            }

                                            else -> onNotify("الملف ده مش مرفوع، ارفع PDF الأول.")
                                        }
                                    },
                                ) {
                                    if (openingBookId == book.id) {
                                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                    } else {
                                        Icon(Icons.Filled.PictureAsPdf, contentDescription = "افتح الملف", tint = MaterialTheme.colorScheme.secondary)
                                    }
                                }
                                IconButton(onClick = { onTogglePublished(book) }) {
                                    Icon(
                                        imageVector = if (book.published) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                        contentDescription = if (book.published) "إخفاء الكتاب" else "نشر الكتاب",
                                    )
                                }
                                IconButton(onClick = { loadBookForEdit(book) }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "تعديل الكتاب", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onDeleteBook(book.id) }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف الكتاب", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UploadedBadgeRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClear: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Filled.CloudDone, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClear) {
                Icon(Icons.Filled.Close, contentDescription = "إزالة الملف المرفوع", modifier = Modifier.size(18.dp))
            }
        }
    }
}
