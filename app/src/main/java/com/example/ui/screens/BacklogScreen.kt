package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.example.ui.components.BacklogPayoffCalculatorCard
import com.example.ui.components.PriorityBadge
import com.example.ui.components.ProgressRing
import com.example.ui.components.StatusPill
import com.example.ui.components.SubjectChipBadge
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart
import com.example.utils.SafeUrl

private enum class BacklogSort(val labelAr: String) {
    PRIORITY("الأولوية"),
    SHORTEST("الأقصر وقتاً"),
    LONGEST("الأطول وقتاً"),
    SUBJECT("المادة"),
}

private fun formatMinutesAr(minutes: Long): String {
    if (minutes <= 0L) return "0 د"
    val hrs = minutes / 60L
    val rem = minutes % 60L
    return when {
        hrs > 0L && rem > 0L -> "$hrs س $rem د"
        hrs > 0L -> "$hrs س"
        else -> "$rem د"
    }
}

private fun priorityAccentColor(priority: LessonPriority): Color = when (priority) {
    LessonPriority.HIGH -> Color(0xFFE11D48)
    LessonPriority.MEDIUM -> Color(0xFFF59E0B)
    LessonPriority.LOW -> Color(0xFF10B981)
}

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
    dailyGoalMinutes: Long = 180L,
    examDateEpochDays: Long = 0L,
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf<LessonStatus?>(null) }
    var selectedSubjectFilter by remember { mutableStateOf<String?>(null) }
    var selectedPriorityFilter by remember { mutableStateOf<LessonPriority?>(null) }
    var sortMode by remember { mutableStateOf(BacklogSort.PRIORITY) }
    var showSheet by remember { mutableStateOf(false) }
    var editingLesson by remember { mutableStateOf<BacklogLesson?>(null) }
    var pendingDeleteLesson by remember { mutableStateOf<BacklogLesson?>(null) }

    val allLessons = (lessonsState as? UiState.Success)?.data.orEmpty()
    val completedCount = remember(allLessons) { allLessons.count { it.statusEnum == LessonStatus.COMPLETED } }
    val remainingLessons = remember(allLessons) { allLessons.filter { it.statusEnum != LessonStatus.COMPLETED } }
    val highPriorityRemaining = remember(remainingLessons) { remainingLessons.count { it.priorityEnum == LessonPriority.HIGH } }
    val remainingMinutes = remember(remainingLessons) { remainingLessons.sumOf { it.estimatedMinutes } }
    val completionProgress = if (allLessons.isEmpty()) 0f else completedCount.toFloat() / allLessons.size.toFloat()

    val subjectStats = remember(allLessons) {
        allLessons.groupBy { it.subject }
            .map { (subj, list) ->
                val done = list.count { it.statusEnum == LessonStatus.COMPLETED }
                val remMin = list.filter { it.statusEnum != LessonStatus.COMPLETED }.sumOf { it.estimatedMinutes }
                Triple(subj, done to list.size, remMin)
            }
            .sortedByDescending { it.second.second - it.second.first }
    }

    val filteredLessons = remember(
        allLessons,
        searchQuery,
        selectedStatusFilter,
        selectedSubjectFilter,
        selectedPriorityFilter,
        sortMode,
    ) {
        val base = allLessons.filter { lesson ->
            val matchQuery = searchQuery.isBlank() ||
                lesson.title.contains(searchQuery, ignoreCase = true) ||
                lesson.subject.contains(searchQuery, ignoreCase = true) ||
                lesson.unitName.contains(searchQuery, ignoreCase = true) ||
                lesson.notes.orEmpty().contains(searchQuery, ignoreCase = true)
            val matchStatus = selectedStatusFilter == null || lesson.statusEnum == selectedStatusFilter
            val matchSubject = selectedSubjectFilter == null || lesson.subject == selectedSubjectFilter
            val matchPriority = selectedPriorityFilter == null || lesson.priorityEnum == selectedPriorityFilter
            matchQuery && matchStatus && matchSubject && matchPriority
        }
        val statusRank: (LessonStatus) -> Int = {
            when (it) {
                LessonStatus.IN_PROGRESS -> 0
                LessonStatus.PENDING -> 1
                LessonStatus.COMPLETED -> 2
            }
        }
        val priorityRank: (LessonPriority) -> Int = {
            when (it) {
                LessonPriority.HIGH -> 0
                LessonPriority.MEDIUM -> 1
                LessonPriority.LOW -> 2
            }
        }
        when (sortMode) {
            BacklogSort.PRIORITY -> base.sortedWith(
                compareBy({ statusRank(it.statusEnum) }, { priorityRank(it.priorityEnum) }, { it.estimatedMinutes }),
            )
            BacklogSort.SHORTEST -> base.sortedWith(
                compareBy({ statusRank(it.statusEnum) }, { it.estimatedMinutes }),
            )
            BacklogSort.LONGEST -> base.sortedWith(
                compareBy({ statusRank(it.statusEnum) }, { -it.estimatedMinutes }),
            )
            BacklogSort.SUBJECT -> base.sortedWith(
                compareBy({ statusRank(it.statusEnum) }, { it.subject }, { priorityRank(it.priorityEnum) }),
            )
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
            ExtendedFloatingActionButton(
                onClick = {
                    editingLesson = null
                    showSheet = true
                },
                icon = { Icon(imageVector = Icons.Filled.Add, contentDescription = null) },
                text = { Text("درس جديد", fontWeight = FontWeight.Bold) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_lesson_fab"),
            )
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Hero Dashboard Banner
                item(key = "backlog_hero") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(HeroGradientStart, HeroGradientMid, HeroGradientEnd),
                                ),
                            )
                            .padding(18.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                ProgressRing(
                                    progress = completionProgress,
                                    size = 76.dp,
                                    strokeWidth = 8.dp,
                                    trackColor = Color.White.copy(alpha = 0.22f),
                                    progressColor = Color(0xFF5EEAD4),
                                ) {
                                    Text(
                                        text = "${(completionProgress * 100).toInt()}%",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = "متراكم الدروس الذكي",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                    )
                                    Text(
                                        text = when {
                                            allLessons.isEmpty() -> "ابدأ بتسجيل دروسك لتصفيتها بخطة واضحة"
                                            remainingLessons.isEmpty() -> "رائع! أنهيت كل الدروس المتراكمة"
                                            highPriorityRemaining > 0 -> "لديك $highPriorityRemaining دروس عاجلة تحتاج أولوية"
                                            else -> "تقدّم ممتاز — استمر حتى تصفية الكل"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.9f),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                BacklogKpiPill(
                                    label = "متبقي",
                                    value = "${remainingLessons.size}",
                                    modifier = Modifier.weight(1f),
                                )
                                BacklogKpiPill(
                                    label = "منجز",
                                    value = "$completedCount",
                                    modifier = Modifier.weight(1f),
                                )
                                BacklogKpiPill(
                                    label = "الوقت المتبقي",
                                    value = formatMinutesAr(remainingMinutes),
                                    modifier = Modifier.weight(1.2f),
                                )
                            }
                        }
                    }
                }

                // Smart Payoff Calculator Card
                if (remainingLessons.isNotEmpty()) {
                    item(key = "backlog_payoff_calc") {
                        BacklogPayoffCalculatorCard(
                            pendingLessons = remainingLessons,
                            dailyGoalMinutes = dailyGoalMinutes,
                            examDateEpochDays = examDateEpochDays,
                            onStartQuickestLesson = onStartFocusForLesson,
                        )
                    }
                }

                // Quick Subject Breakdown Cards
                if (subjectStats.isNotEmpty()) {
                    item(key = "backlog_subject_strip") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(subjectStats, key = { it.first }) { (subj, counts, remMin) ->
                                val (done, total) = counts
                                val selected = selectedSubjectFilter == subj
                                val subjColor = BaccalaureateDefaults.subjectColor(subj)
                                val frac = if (total == 0) 0f else done.toFloat() / total.toFloat()
                                Surface(
                                    onClick = {
                                        selectedSubjectFilter = if (selected) null else subj
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (selected) subjColor.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) subjColor else MaterialTheme.colorScheme.outlineVariant,
                                    ),
                                    modifier = Modifier.width(142.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = subj,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(subjColor),
                                            )
                                        }
                                        Text(
                                            text = "$done/$total منجز • ${formatMinutesAr(remMin)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                        LinearProgressIndicator(
                                            progress = { frac },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(999.dp)),
                                            color = subjColor,
                                            trackColor = subjColor.copy(alpha = 0.18f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Search Bar
                item(key = "backlog_search") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backlog_search_input"),
                        placeholder = { Text("ابحث عن درس أو مادة أو وحدة أو ملاحظة...") },
                        leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(imageVector = Icons.Filled.Clear, contentDescription = "مسح البحث")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                    )
                }

                // Status & Priority Filters
                item(key = "backlog_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            item {
                                FilterChip(
                                    selected = selectedPriorityFilter == LessonPriority.HIGH,
                                    onClick = {
                                        selectedPriorityFilter =
                                            if (selectedPriorityFilter == LessonPriority.HIGH) null
                                            else LessonPriority.HIGH
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.PriorityHigh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    label = { Text("عاجل ($highPriorityRemaining)") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFFE11D48).copy(alpha = 0.16f),
                                        selectedLabelColor = Color(0xFFBE123C),
                                        selectedLeadingIconColor = Color(0xFFBE123C),
                                    ),
                                )
                            }
                        }

                        // Sort strip
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Filled.Sort,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "ترتيب:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(BacklogSort.entries) { mode ->
                                    FilterChip(
                                        selected = sortMode == mode,
                                        onClick = { sortMode = mode },
                                        label = { Text(mode.labelAr, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                        }
                    }
                }

                // Clear active filters button
                if (selectedStatusFilter != null || selectedSubjectFilter != null || selectedPriorityFilter != null || searchQuery.isNotBlank()) {
                    item(key = "backlog_reset_filters") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "النتائج: ${filteredLessons.size} درس",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(
                                onClick = {
                                    selectedStatusFilter = null
                                    selectedSubjectFilter = null
                                    selectedPriorityFilter = null
                                    searchQuery = ""
                                },
                            ) {
                                Text("مسح الفلاتر")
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
                                            "لا توجد دروس مطابقة للفلاتر"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "اضغط على «درس جديد» لإضافة أي درس متراكم ومتابعته حتى الإنجاز.",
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
                                    onCycleStatus = {
                                        val next = when (lesson.statusEnum) {
                                            LessonStatus.PENDING -> LessonStatus.IN_PROGRESS
                                            LessonStatus.IN_PROGRESS -> LessonStatus.COMPLETED
                                            LessonStatus.COMPLETED -> LessonStatus.PENDING
                                        }
                                        onStatusChange(lesson.id, next)
                                    },
                                    onEdit = {
                                        editingLesson = lesson
                                        showSheet = true
                                    },
                                    onRequestDelete = { pendingDeleteLesson = lesson },
                                    onAskAi = { onAskAiAboutLesson(lesson) },
                                    onFocus = { onStartFocusForLesson(lesson) },
                                    onOpenResource = { url ->
                                        SafeUrl.openExternalUrl(context, url)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteLesson?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteLesson = null },
            title = { Text("حذف الدرس المتراكم", fontWeight = FontWeight.Bold) },
            text = { Text("هل أنت متأكد من حذف «${target.title}» من قائمة المتراكم؟") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteLesson(target.id)
                        pendingDeleteLesson = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteLesson = null }) {
                    Text("إلغاء")
                }
            },
        )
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
private fun BacklogKpiPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BacklogLessonCard(
    lesson: BacklogLesson,
    onToggleDone: () -> Unit,
    onCycleStatus: () -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit,
    onAskAi: () -> Unit,
    onFocus: () -> Unit,
    onOpenResource: (String) -> Unit,
) {
    val isDone = lesson.statusEnum == LessonStatus.COMPLETED
    val accent = if (isDone) Color(0xFF10B981) else priorityAccentColor(lesson.priorityEnum)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .clickable(onClick = onEdit)
            .testTag("lesson_card_${lesson.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDone) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = BorderStroke(
            width = if (lesson.priorityEnum == LessonPriority.HIGH && !isDone) 1.3.dp else 1.dp,
            color = if (lesson.priorityEnum == LessonPriority.HIGH && !isDone) {
                accent.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDone) 0.dp else 2.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            // Start-edge priority stripe
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(126.dp)
                    .background(accent),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        onClick = onToggleDone,
                        modifier = Modifier.testTag("toggle_lesson_${lesson.id}"),
                    ) {
                        Icon(
                            imageVector = if (isDone) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                            contentDescription = if (isDone) "تم إنجاز الدرس" else "تحديد كمنجز",
                            tint = if (isDone) Color(0xFF10B981) else accent,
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
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(onClick = onRequestDelete) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "حذف الدرس",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                // Badges row (tap status pill to cycle PENDING -> IN_PROGRESS -> COMPLETED)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item { SubjectChipBadge(subject = lesson.subject) }
                    item { PriorityBadge(priority = lesson.priorityEnum) }
                    item {
                        Box(modifier = Modifier.clickable(onClick = onCycleStatus)) {
                            StatusPill(status = lesson.statusEnum)
                        }
                    }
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
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = formatMinutesAr(lesson.estimatedMinutes),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        val safeUrl = lesson.resourceUrl?.takeIf { it.isNotBlank() }
                        if (safeUrl != null) {
                            IconButton(onClick = { onOpenResource(safeUrl) }) {
                                Icon(
                                    imageVector = Icons.Filled.Link,
                                    contentDescription = "فتح رابط الدرس",
                                    tint = Color(0xFF0F766E),
                                )
                            }
                        }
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

    val durationPresets = listOf(15L, 30L, 45L, 60L, 90L, 120L)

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
            fontWeight = FontWeight.ExtraBold,
        )

        Text("المادة", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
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

        Text("الوقت التقديري", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(durationPresets) { preset ->
                FilterChip(
                    selected = minutesText.toLongOrNull() == preset,
                    onClick = { minutesText = preset.toString() },
                    label = { Text(formatMinutesAr(preset)) },
                )
            }
        }
        OutlinedTextField(
            value = minutesText,
            onValueChange = { v -> minutesText = v.filter { it.isDigit() }.take(3) },
            label = { Text("أو اكتب المدة بالدقائق") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )

        Text("الأولوية", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LessonPriority.entries.forEach { p ->
                val pColor = priorityAccentColor(p)
                FilterChip(
                    selected = priority == p,
                    onClick = { priority = p },
                    label = { Text(p.labelAr, fontWeight = FontWeight.SemiBold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = pColor.copy(alpha = 0.16f),
                        selectedLabelColor = pColor,
                    ),
                )
            }
        }

        if (existing != null) {
            Text("الحالة", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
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
            placeholder = { Text("https://...") },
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
                        onSave(
                            subject,
                            title,
                            unitName,
                            priority,
                            status,
                            minutes,
                            notes.ifBlank { null },
                            resourceUrl.ifBlank { null },
                        )
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("save_lesson_button"),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("حفظ الدرس", fontWeight = FontWeight.Bold)
            }
        }
    }
}
