package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.AiScheduleSuggestion
import com.example.data.BaccalaureateDefaults
import com.example.data.BacklogLesson
import com.example.data.DailyPlan
import com.example.data.LessonStatus
import com.example.data.ScheduleItem
import com.example.data.ScheduleStatus
import com.example.data.UiState
import com.example.ui.components.SubjectChipBadge
import com.example.utils.currentEpochDay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    schedulesState: UiState<List<ScheduleItem>>,
    lessonsState: UiState<List<BacklogLesson>>,
    dailyGoalMinutes: Long,
    aiEnabled: Boolean,
    aiPlanState: UiState<List<AiScheduleSuggestion>>?,
    onAddSchedule: (day: Int, startTime: String, duration: Long, subject: String, title: String, notes: String?) -> Unit,
    onToggleScheduleDone: (id: String, done: Boolean) -> Unit,
    onDeleteSchedule: (id: String) -> Unit,
    onGenerateAiPlan: (List<BacklogLesson>, Long) -> Unit,
    onImportAiPlan: (List<AiScheduleSuggestion>) -> Unit,
    onClearAiPlan: () -> Unit,
    dailyPlan: DailyPlan?,
    planLoading: Boolean,
    planGenerating: Boolean,
    planError: String?,
    examDateEpochDays: Long,
    onGenerateDailyPlan: () -> Unit,
    onTogglePlanTask: (Int) -> Unit,
    onSetExamDate: (Long) -> Unit,
) {
    var selectedDay by remember { mutableIntStateOf(1) }
    var showAddSheet by remember { mutableStateOf(false) }

    val allSchedules = (schedulesState as? UiState.Success)?.data.orEmpty()
    val pendingLessons = (lessonsState as? UiState.Success)?.data
        .orEmpty()
        .filter { it.statusEnum != LessonStatus.COMPLETED }
    val dayItems = remember(allSchedules, selectedDay) {
        allSchedules.filter { it.dayOfWeek.toInt() == selectedDay }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_schedule_fab"),
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = "إضافة حصة للجدول")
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
                    DailyPlanCard(
                        plan = dailyPlan,
                        loading = planLoading,
                        generating = planGenerating,
                        error = planError,
                        examDateEpochDays = examDateEpochDays,
                        onGenerate = onGenerateDailyPlan,
                        onToggleTask = onTogglePlanTask,
                        onSetExamDate = onSetExamDate,
                    )
                }

                item {
                    Column {
                        Text(
                            text = "الجدول الأسبوعي الذكي",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "نظّم حصصك اليومية أو اطلب من الذكاء الاصطناعي توزيع المتراكم تلقائياً",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // AI Auto-Schedule Card
                if (aiEnabled) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "مولد الجدول الذكي لتصفية المتراكم",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "يقرأ دروسك المتراكمة (${pendingLessons.size}) ويقترح جدولاً متوازناً.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                        )
                                    }
                                }

                                Button(
                                    onClick = { onGenerateAiPlan(pendingLessons, dailyGoalMinutes) },
                                    enabled = aiPlanState !is UiState.Loading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("generate_ai_schedule_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                    ),
                                ) {
                                    if (aiPlanState is UiState.Loading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp,
                                        )
                                        Spacer(modifier = Modifier.size(8.dp))
                                        Text("جاري بناء خطتك الذكية...")
                                    } else {
                                        Icon(imageVector = Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.size(8.dp))
                                        Text("توليد جدول ذكي الآن")
                                    }
                                }
                            }
                        }
                    }
                }

                // AI Suggestions Preview
                when (aiPlanState) {
                    is UiState.Error -> {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Text(
                                    text = aiPlanState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }

                    is UiState.Success -> {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "الخطة المقترحة من الذكاء الاصطناعي (${aiPlanState.data.size} جلسات)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    aiPlanState.data.forEach { s ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(10.dp),
                                            ) {
                                                Text(
                                                    text = "${BaccalaureateDefaults.dayName(s.dayOfWeek)} • ${s.startTime} (${s.durationMinutes} د) — ${s.subject}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(text = s.title, style = MaterialTheme.typography.bodyMedium)
                                                if (s.tip.isNotBlank()) {
                                                    Text(
                                                        text = "نصيحة: ${s.tip}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = onClearAiPlan,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp),
                                        ) {
                                            Text("تجاهل")
                                        }
                                        Button(
                                            onClick = {
                                                onImportAiPlan(aiPlanState.data)
                                                onClearAiPlan()
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("import_ai_schedule_button"),
                                        ) {
                                            Text("اعتماد وإضافة")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> Unit
                }

                // 7-day strip
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BaccalaureateDefaults.dayLabels) { (dayNum, dayName) ->
                            val count = allSchedules.count { it.dayOfWeek.toInt() == dayNum }
                            val selected = selectedDay == dayNum
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier
                                    .clickable { selectedDay = dayNum }
                                    .testTag("day_tab_$dayNum"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = dayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (count == 0) "فارغ" else "$count حصص",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                when (schedulesState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            Text(
                                text = schedulesState.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }

                    is UiState.Success -> {
                        if (dayItems.isEmpty()) {
                            item {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Schedule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(36.dp),
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "لا توجد حصص يوم ${BaccalaureateDefaults.dayName(selectedDay)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "أضف حصة يدوياً من زر (+) أو استخدم مولد الجدول الذكي.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        } else {
                            items(dayItems, key = { it.id }) { item ->
                                ScheduleBlockCard(
                                    item = item,
                                    onToggle = {
                                        onToggleScheduleDone(item.id, item.statusEnum != ScheduleStatus.DONE)
                                    },
                                    onDelete = { onDeleteSchedule(item.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = sheetState,
        ) {
            AddScheduleSheet(
                initialDay = selectedDay,
                onDismiss = { showAddSheet = false },
                onSave = { day, startTime, duration, subject, title, notes ->
                    onAddSchedule(day, startTime, duration, subject, title, notes)
                    selectedDay = day
                    showAddSheet = false
                },
            )
        }
    }
}

@Composable
private fun ScheduleBlockCard(
    item: ScheduleItem,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val isDone = item.statusEnum == ScheduleStatus.DONE
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDone) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onToggle) {
                Icon(
                    imageVector = if (isDone) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = if (isDone) "تمت الحصة" else "تحديد كمنجزة",
                    tint = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(26.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = item.startTime,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "• ${item.durationMinutes} دقيقة",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SubjectChipBadge(subject = item.subject)
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                )
                if (!item.notes.isNullOrBlank()) {
                    Text(
                        text = item.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "حذف الحصة",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun AddScheduleSheet(
    initialDay: Int,
    onDismiss: () -> Unit,
    onSave: (day: Int, startTime: String, duration: Long, subject: String, title: String, notes: String?) -> Unit,
) {
    var day by remember { mutableIntStateOf(initialDay) }
    var subject by remember { mutableStateOf(BaccalaureateDefaults.subjects.first()) }
    var title by remember { mutableStateOf("") }
    var startTime by remember { mutableStateOf("16:00") }
    var durationText by remember { mutableStateOf("60") }
    var notes by remember { mutableStateOf("") }
    var titleError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "إضافة حصة إلى الجدول",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(BaccalaureateDefaults.dayLabels) { (num, name) ->
                FilterChip(selected = day == num, onClick = { day = num }, label = { Text(name) })
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(BaccalaureateDefaults.subjects) { subj ->
                FilterChip(selected = subject == subj, onClick = { subject = subj }, label = { Text(subj) })
            }
        }
        OutlinedTextField(
            value = title,
            onValueChange = {
                title = it
                titleError = false
            },
            label = { Text("عنوان الحصة / الدرس *") },
            isError = titleError,
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("schedule_title_input"),
            shape = RoundedCornerShape(14.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = startTime,
                onValueChange = { startTime = it.take(8) },
                label = { Text("الوقت (مثال 16:00)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = durationText,
                onValueChange = { durationText = it.filter(Char::isDigit).take(3) },
                label = { Text("المدة (د)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
            )
        }
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("ملاحظات (اختياري)") },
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
            ) { Text("إلغاء") }
            Button(
                onClick = {
                    if (title.trim().isEmpty()) {
                        titleError = true
                    } else {
                        val duration = durationText.toLongOrNull()?.coerceIn(10L, 360L) ?: 60L
                        onSave(day, startTime.ifBlank { "16:00" }, duration, subject, title, notes.ifBlank { null })
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("save_schedule_button"),
            ) { Text("حفظ الحصة") }
        }
    }
}


/**
 * كارت «خطة النهاردة»: بيقرأ خطة اليوم المحفوظة، وبيعرض المهام اللي المستخدم بيعلّم عليها،
 * ولو مفيش تاريخ امتحان بيطلبه هنا نفسه بدل ما يخترع مدة من عنده.
 */
@Composable
private fun DailyPlanCard(
    plan: DailyPlan?,
    loading: Boolean,
    generating: Boolean,
    error: String?,
    examDateEpochDays: Long,
    onGenerate: () -> Unit,
    onToggleTask: (Int) -> Unit,
    onSetExamDate: (Long) -> Unit,
) {
    val todayEpoch = remember { currentEpochDay() }
    val daysLeft = if (examDateEpochDays > 0L) (examDateEpochDays - todayEpoch).coerceAtLeast(0L) else null
    var daysText by remember { mutableStateOf("") }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_plan_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.EventNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "خطة النهاردة",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "على حسب متراكمك وآخر 7 أيام",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (daysLeft != null) {
                    Text(
                        text = "فاضل $daysLeft يوم",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            when {
                plan != null -> {
                    if (plan.headline.isNotBlank()) {
                        Text(
                            text = plan.headline,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = "${plan.doneCount} من ${plan.tasks.size} مهام • ${plan.totalMinutes} دقيقة",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    plan.tasks.forEachIndexed { index, task ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onToggleTask(index) }
                                .padding(vertical = 8.dp, horizontal = 6.dp)
                                .testTag("plan_task_$index"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = if (task.done) {
                                    Icons.Filled.CheckCircle
                                } else {
                                    Icons.Filled.RadioButtonUnchecked
                                },
                                contentDescription = if (task.done) "تم" else "لسه",
                                tint = if (task.done) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.subject,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = task.topic,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None,
                                )
                                if (task.reason.isNotBlank()) {
                                    Text(
                                        text = task.reason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                text = "${task.minutes} د",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (plan.tip.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = plan.tip,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onGenerate,
                        enabled = !generating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("regenerate_daily_plan_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (generating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("بنعمل خطة جديدة...")
                        } else {
                            Text("خطة جديدة")
                        }
                    }
                }

                loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = "بنجهّز خطة النهاردة...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                else -> {
                    if (error != null) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    if (daysLeft == null) {
                        Text(
                            text = "حدّد فاضل كام يوم على الامتحان عشان الخطة تبقى على أساسه.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = daysText,
                                onValueChange = { daysText = it.filter(Char::isDigit).take(3) },
                                label = { Text("فاضل كام يوم؟") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("plan_exam_days_field"),
                            )
                            Button(
                                onClick = {
                                    val days = daysText.toLongOrNull()?.coerceIn(1L, 730L)
                                    if (days != null) onSetExamDate(todayEpoch + days)
                                },
                                enabled = daysText.toLongOrNull() != null,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("plan_exam_days_save"),
                            ) {
                                Text("حفظ")
                            }
                        }
                    }
                    Button(
                        onClick = onGenerate,
                        enabled = !generating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_daily_plan_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (generating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("بنجهّز الخطة...")
                        } else {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(if (error != null) "حاول تاني" else "اعمل خطة النهاردة")
                        }
                    }
                }
            }
        }
    }
}
