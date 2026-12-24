package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BaccalaureateDefaults
import com.example.data.BacklogLesson
import com.example.data.LessonPriority
import com.example.data.LessonStatus
import com.example.data.UiState
import com.example.ui.components.PriorityBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.SubjectChipBadge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BacklogScreen(
    lessonsState: UiState<List<BacklogLesson>>,
    onAddLesson: (subject: String, title: String, unitName: String, priority: LessonPriority, minutes: Long, notes: String?, url: String?) -> Unit,
    onUpdateLesson: (id: String, subject: String, title: String, unitName: String, priority: LessonPriority, status: LessonStatus, minutes: Long, notes: String?, url: String?) -> Unit,
    onStatusChange: (id: String, status: LessonStatus) -> Unit,
    onDeleteLesson: (id: String) -> Unit,
    onAskAiAboutLesson: (BacklogLesson) -> Unit,
    onStartFocusForLesson: (BacklogLesson) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf<LessonStatus?>(null) }
    var selectedSubjectFilter by remember { mutableStateOf<String?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    var editingLesson by remember { mutableStateOf<BacklogLesson?>(null) }

    val allLessons = (lessonsState as? UiState.Success)?.data.orEmpty()
    val filteredLessons = remember(allLessons, searchQuery, selectedStatusFilter, selectedSubjectFilter) {
        allLessons.filter { lesson ->
            val matchQuery = searchQuery.isBlank() ||
                lesson.title.contains(searchQuery, ignoreCase = true) ||
                lesson.subject.contains(searchQuery, ignoreCase = true) ||
                lesson.unitName.contains(searchQuery, ignoreCase = true)
            val matchStatus = selectedStatusFilter == null || lesson.statusEnum == selectedStatusFilter
            val matchSubject = selectedSubjectFilter == null || lesson.subject == selectedSubjectFilter
            matchQuery && matchStatus && matchSubject
        }
    }

    val emptyPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_backlog_1798133471212)
    } else {
        null
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingLesson = null
                    showSheet = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_lesson_fab"),
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = "إضافة درس متراكم")
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column {
                        Text(
                            text = "متراكم الدروس",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "سجّل كل الدروس المتراكمة ورتّبها بالأولوية لتصفيتها بذكاء",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Search bar
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backlog_search_input"),
                        placeholder = { Text("ابحث عن درس أو مادة أو وحدة...") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                    )
                }

                // Status filters
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedStatusFilter == null,
                                onClick = { selectedStatusFilter = null },
                                label = { Text("الكل (${allLessons.size})") },
                            )
                        }
                        items(LessonStatus.entries) { status ->
                            val count = allLessons.count { it.statusEnum == status }
                            FilterChip(
                                selected = selectedStatusFilter == status,
                                onClick = {
                                    selectedStatusFilter = if (selectedStatusFilter == status) null else status
                                },
                                label = { Text("${status.labelAr} ($count)") },
                            )
                        }
                    }
                }

                // Subject filters (only subjects present + quick browse)
                val presentSubjects = allLessons.map { it.subject }.distinct()
                if (presentSubjects.isNotEmpty()) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(presentSubjects) { subject ->
                                FilterChip(
                                    selected = selectedSubjectFilter == subject,
                                    onClick = {
                                        selectedSubjectFilter = if (selectedSubjectFilter == subject) null else subject
                                    },
                                    label = { Text(subject) },
                                )
                            }
                        }
                    }
                }

                when (lessonsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Text(
                                    text = lessonsState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    }

                    is UiState.Success -> {
                        if (filteredLessons.isEmpty()) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    AsyncImage(
                                        model = R.drawable.img_empty_backlog_1798133471212,
                                        contentDescription = "لا توجد دروس متراكمة",
                                        placeholder = emptyPainter,
                                        error = emptyPainter,
                                        modifier = Modifier
                                            .fillMaxWidth(0.75f)
                                            .aspectRatio(4f / 3f)
                                            .clip(RoundedCornerShape(20.dp)),
                                        contentScale = ContentScale.Crop,
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = if (allLessons.isEmpty()) {
                                            "سجلّك نظيف الآن!"
                                        } else {
                                            "لا توجد دروس مطابقة للبحث"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "اضغط على زر (+) لإضافة أي درس متراكم ومتابعته حتى الإنجاز.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else {
                            items(filteredLessons, key = { it.id }) { lesson ->
                                BacklogLessonCard(
                                    lesson = lesson,
                                    onToggleDone = {
                                        val next = if (lesson.statusEnum == LessonStatus.COMPLETED) {
                                            LessonStatus.PENDING
                                        } else {
                                            LessonStatus.COMPLETED
                                        }
                                        onStatusChange(lesson.id, next)
                                    },
                                    onEdit = {
                                        editingLesson = lesson
                                        showSheet = true
                                    },
                                    onDelete = { onDeleteLesson(lesson.id) },
                                    onAskAi = { onAskAiAboutLesson(lesson) },
                                    onFocus = { onStartFocusForLesson(lesson) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = sheetState,
        ) {
            LessonEditorSheet(
                existing = editingLesson,
                onDismiss = { showSheet = false },
                onSave = { subject, title, unit, priority, status, minutes, notes, url ->
                    val current = editingLesson
                    if (current == null) {
                        onAddLesson(subject, title, unit, priority, minutes, notes, url)
                    } else {
                        onUpdateLesson(current.id, subject, title, unit, priority, status, minutes, notes, url)
                    }
                    showSheet = false
                },
            )
        }
    }
}

@Composable
private fun BacklogLessonCard(
    lesson: BacklogLesson,
    onToggleDone: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAskAi: () -> Unit,
    onFocus: () -> Unit,
) {
    val isDone = lesson.statusEnum == LessonStatus.COMPLETED
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .testTag("lesson_card_${lesson.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDone) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = onToggleDone,
                    modifier = Modifier.testTag("toggle_lesson_${lesson.id}"),
                ) {
                    Icon(
                        imageVector = if (isDone) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                        contentDescription = if (isDone) "تم إنجاز الدرس" else "تحديد كمنجز",
                        tint = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = lesson.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (lesson.unitName.isNotBlank()) {
                        Text(
                            text = lesson.unitName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "حذف الدرس",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }

            // Badges row
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { SubjectChipBadge(subject = lesson.subject) }
                item { PriorityBadge(priority = lesson.priorityEnum) }
                item { StatusPill(status = lesson.statusEnum) }
            }

            if (!lesson.notes.isNullOrBlank()) {
                Text(
                    text = lesson.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Action strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "${lesson.estimatedMinutes} دقيقة",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onFocus) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "بدء جلسة تركيز لهذا الدرس",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(onClick = onAskAi) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "تلخيص وشرح بالذكاء الاصطناعي",
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "تعديل الدرس",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonEditorSheet(
    existing: BacklogLesson?,
    onDismiss: () -> Unit,
    onSave: (subject: String, title: String, unit: String, priority: LessonPriority, status: LessonStatus, minutes: Long, notes: String?, url: String?) -> Unit,
) {
    var subject by remember { mutableStateOf(existing?.subject ?: BaccalaureateDefaults.subjects.first()) }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var unitName by remember { mutableStateOf(existing?.unitName ?: "") }
    var priority by remember { mutableStateOf(existing?.priorityEnum ?: LessonPriority.HIGH) }
    var status by remember { mutableStateOf(existing?.statusEnum ?: LessonStatus.PENDING) }
    var minutesText by remember { mutableStateOf((existing?.estimatedMinutes ?: 60L).toString()) }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var resourceUrl by remember { mutableStateOf(existing?.resourceUrl ?: "") }
    var titleError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = if (existing == null) "إضافة درس متراكم" else "تعديل بيانات الدرس",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )

        Text("المادة", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(BaccalaureateDefaults.subjects) { subj ->
                FilterChip(
                    selected = subject == subj,
                    onClick = { subject = subj },
                    label = { Text(subj) },
                )
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = {
                title = it
                titleError = false
            },
            label = { Text("عنوان الدرس *") },
            isError = titleError,
            supportingText = if (titleError) {
                { Text("يرجى إدخال عنوان الدرس") }
            } else null,
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("lesson_title_input"),
            shape = RoundedCornerShape(14.dp),
        )

        OutlinedTextField(
            value = unitName,
            onValueChange = { unitName = it },
            label = { Text("الوحدة / الباب (اختياري)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = minutesText,
                onValueChange = { v -> minutesText = v.filter { it.isDigit() }.take(3) },
                label = { Text("المدة (دقيقة)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
            )
        }

        Text("الأولوية", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LessonPriority.entries.forEach { p ->
                FilterChip(
                    selected = priority == p,
                    onClick = { priority = p },
                    label = { Text(p.labelAr) },
                )
            }
        }

        if (existing != null) {
            Text("الحالة", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LessonStatus.entries.forEach { s ->
                    FilterChip(
                        selected = status == s,
                        onClick = { status = s },
                        label = { Text(s.labelAr) },
                    )
                }
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("ملاحظاتك (اختياري)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )

        OutlinedTextField(
            value = resourceUrl,
            onValueChange = { resourceUrl = it },
            label = { Text("رابط فيديو / ملف الشرح (اختياري)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("إلغاء")
            }
            Button(
                onClick = {
                    if (title.trim().isEmpty()) {
                        titleError = true
                    } else {
                        val minutes = minutesText.toLongOrNull()?.coerceIn(5L, 600L) ?: 45L
                        onSave(subject, title, unitName, priority, status, minutes, notes.ifBlank { null }, resourceUrl.ifBlank { null })
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("save_lesson_button"),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("حفظ الدرس")
            }
        }
    }
}
