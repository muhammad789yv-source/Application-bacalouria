package com.example.ui.screens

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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BaccalaureateDefaults
import com.example.data.LibraryBook
import com.example.data.LibraryDefaults
import com.example.data.UiState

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
        coverUrl: String?,
        coverTheme: String,
        fileSizeLabel: String?,
        pagesCount: Long,
        published: Boolean,
        onDone: () -> Unit,
    ) -> Unit,
    onTogglePublished: (LibraryBook) -> Unit,
    onDeleteBook: (String) -> Unit,
) {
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
    var coverUrl by remember { mutableStateOf("") }
    var coverTheme by remember { mutableStateOf(LibraryDefaults.coverThemes.first().key) }
    var fileSizeLabel by remember { mutableStateOf("") }
    var pagesText by remember { mutableStateOf("") }
    var published by remember { mutableStateOf(true) }

    val resetForm = {
        editingBookId = null
        title = ""
        description = ""
        pdfUrl = ""
        coverUrl = ""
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
        coverUrl = book.coverUrl.orEmpty()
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
                coverThemeKey = coverTheme,
                modifier = Modifier
                    .width(96.dp)
                    .aspectRatio(0.72f),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("معاينة الغلاف المباشرة", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "اختر لون الغلاف أو ضع رابط صورة غلاف مباشرة (يدعم روابط Google Drive).",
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
            label = { Text("رابط تحميل PDF مباشر أو Google Drive *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("owner_book_url_input"),
            shape = RoundedCornerShape(14.dp),
        )

        OutlinedTextField(
            value = coverUrl,
            onValueChange = { if (it.length <= 800) coverUrl = it },
            label = { Text("رابط صورة الغلاف (اختياري)") },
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("نشر للطلاب فوراً", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = published, onCheckedChange = { published = it })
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
                        coverUrl.ifBlank { null },
                        coverTheme,
                        fileSizeLabel.ifBlank { null },
                        pages,
                        published,
                        resetForm,
                    )
                },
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
                Text("الكتب والملازم المضافة (${books.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (books.isEmpty()) {
                    Text(
                        text = "لم تضف أي ملف PDF بعد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    books.forEach { book ->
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
                                        text = if (book.published) "منشور (${book.downloadCount} تحميل)" else "مخفي (مسودة)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (book.published) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                    )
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
