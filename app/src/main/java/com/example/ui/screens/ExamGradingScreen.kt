package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Grading
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Exam
import com.example.data.ExamAnswer
import com.example.data.ExamGradingStatus
import com.example.data.ExamSubmission
import com.example.data.UiState
import com.example.ui.components.QuestionHeaderImage

@Composable
fun ExamSubmissionsGradingScreen(
    exam: Exam,
    submissionsState: UiState<List<ExamSubmission>>,
    isSaving: Boolean,
    isGradingAi: Boolean,
    onDismiss: () -> Unit,
    onGradeSingleEssayAi: (ExamAnswer, (Int, String) -> Unit) -> Unit,
    onGradeAllAi: (ExamSubmission) -> Unit,
    onSaveManual: (ExamSubmission, List<ExamAnswer>, String) -> Unit,
    onDeleteAndReset: ((ExamSubmission) -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        var activeSubmission by remember { mutableStateOf<ExamSubmission?>(null) }

        val active = activeSubmission
        if (active != null) {
            BackHandler { activeSubmission = null }
            StudentSubmissionGradingPage(
                submission = active,
                isSaving = isSaving,
                isGradingAi = isGradingAi,
                onBack = { activeSubmission = null },
                onGradeSingleEssayAi = onGradeSingleEssayAi,
                onGradeAllAi = {
                    onGradeAllAi(active)
                    activeSubmission = null
                },
                onSaveManual = { updated, overall ->
                    onSaveManual(active, updated, overall)
                    activeSubmission = null
                },
                onDeleteAndReset = onDeleteAndReset?.let { cb ->
                    {
                        cb(active)
                        activeSubmission = null
                    }
                },
            )
            return@Dialog
        }

        BackHandler { onDismiss() }
        val context = LocalContext.current
        var statusFilter by remember { mutableStateOf("ALL") }
        var searchQuery by remember { mutableStateOf("") }

        val allSubs = (submissionsState as? UiState.Success)?.data.orEmpty()
        val pendingCount = allSubs.count { it.statusEnum == ExamGradingStatus.PENDING_REVIEW }
        val gradedCount = allSubs.size - pendingCount
        val filteredSubs = remember(allSubs, statusFilter, searchQuery) {
            val q = searchQuery.trim().lowercase()
            allSubs.filter { sub ->
                val matchesStatus = when (statusFilter) {
                    "PENDING" -> sub.statusEnum == ExamGradingStatus.PENDING_REVIEW
                    "GRADED" -> sub.statusEnum != ExamGradingStatus.PENDING_REVIEW
                    else -> true
                }
                val matchesQuery = q.isEmpty() || sub.userName.lowercase().contains(q)
                matchesStatus && matchesQuery
            }
        }

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing),
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(Color(0xFF0F766E), Color(0xFF4F46E5))))
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "رجوع", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تسليمات الطلاب والتصحيح",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = exam.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (allSubs.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                val avg = allSubs.map { it.percentage }.average().toInt()
                                val report = buildString {
                                    appendLine("تقرير نتائج امتحان: ${exam.title}")
                                    appendLine("المادة: ${exam.subject.ifBlank { "عام" }} • الدرجة العظمى: ${exam.totalPoints}")
                                    appendLine("عدد الطلاب: ${allSubs.size} • المتوسط العام: $avg%")
                                    appendLine("────────────────────────")
                                    allSubs.sortedByDescending { it.percentage }.forEachIndexed { idx, s ->
                                        val mins = s.elapsedSeconds / 60
                                        val secs = s.elapsedSeconds % 60
                                        append("${idx + 1}. ${s.userName.ifBlank { "طالب" }} — ${s.totalScore}/${s.maxScore} (${s.percentage}%) • %02d:%02d".format(mins, secs))
                                        if (s.leaveCount > 0) append(" • غادر الامتحان ${s.leaveCount} مرة")
                                        appendLine()
                                    }
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "تقرير امتحان: ${exam.title}")
                                    putExtra(Intent.EXTRA_TEXT, report)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "مشاركة وتصدير التقرير"))
                            },
                            modifier = Modifier.testTag("exam_export_report_button"),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "تصدير ومشاركة التقرير", tint = Color.White)
                        }
                    }
                    Icon(Icons.Filled.Grading, contentDescription = null, tint = Color.White, modifier = Modifier.padding(end = 12.dp))
                }
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .widthIn(max = 780.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "grading_stats") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GradingStatCard("الإجمالي", "${allSubs.size}", Color(0xFF0284C7), Modifier.weight(1f))
                        GradingStatCard("قيد المراجعة", "$pendingCount", Color(0xFFD97706), Modifier.weight(1f))
                        GradingStatCard("تم تصحيحه", "$gradedCount", Color(0xFF059669), Modifier.weight(1f))
                    }
                }
                item(key = "grading_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("ابحث باسم الطالب…") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "ALL" to "الكل",
                                "PENDING" to "قيد المراجعة",
                                "GRADED" to "مصحّح",
                            ).forEach { (key, label) ->
                                FilterChip(
                                    selected = statusFilter == key,
                                    onClick = { statusFilter = key },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                }
                when (submissionsState) {
                    is UiState.Loading -> item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(submissionsState.message, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(14.dp))
                        }
                    }
                    is UiState.Success -> {
                        if (filteredSubs.isEmpty()) {
                            item(key = "grading_empty") {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = if (allSubs.isEmpty()) "لا توجد تسليمات لهذا الامتحان بعد." else "لا توجد تسليمات مطابقة للبحث أو الفلتر.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(20.dp),
                                    )
                                }
                            }
                        } else {
                            items(filteredSubs, key = { it.id }) { sub ->
                                val isPending = sub.statusEnum == ExamGradingStatus.PENDING_REVIEW
                                val badgeColor = if (isPending) Color(0xFFD97706) else Color(0xFF059669)
                                Card(
                                    onClick = { activeSubmission = sub },
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.3f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = badgeColor.copy(alpha = 0.14f),
                                            modifier = Modifier.size(44.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "${sub.percentage}%",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = badgeColor,
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = sub.userName.ifBlank { "طالب" },
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = "${sub.totalScore}/${sub.maxScore} • ${sub.statusEnum.labelAr}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = badgeColor,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            if (sub.leaveCount > 0) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Filled.Warning,
                                                        contentDescription = null,
                                                        tint = Color(0xFFDC2626),
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                    Text(
                                                        text = "غادر الامتحان ${sub.leaveCount} مرة",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color(0xFFDC2626),
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                }
                                            }
                                        }
                                        FilledTonalButton(
                                            onClick = { activeSubmission = sub },
                                            shape = RoundedCornerShape(12.dp),
                                        ) {
                                            Text("تصحيح")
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
}

@Composable
private fun GradingStatCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun StudentSubmissionGradingPage(
    submission: ExamSubmission,
    isSaving: Boolean,
    isGradingAi: Boolean,
    onBack: () -> Unit,
    onGradeSingleEssayAi: (ExamAnswer, (Int, String) -> Unit) -> Unit,
    onGradeAllAi: () -> Unit,
    onSaveManual: (List<ExamAnswer>, String) -> Unit,
    onDeleteAndReset: (() -> Unit)? = null,
) {
    val editableAnswers = remember(submission.id) {
        mutableStateListOf<ExamAnswer>().apply { addAll(submission.answers) }
    }
    var overallFeedback by remember(submission.id) { mutableStateOf(submission.overallFeedback) }
    var confirmReset by remember { mutableStateOf(false) }
    val currentTotal = editableAnswers.sumOf { it.earnedPoints }
    val hasEssay = editableAnswers.any { it.isEssay }

    if (confirmReset && onDeleteAndReset != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("إعادة فتح محاولة للطالب؟", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف هذا التسليم من السجل والسماح للطالب (${submission.userName}) بدخول الامتحان مجدداً.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmReset = false
                        onDeleteAndReset()
                    },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("حذف وإتاحة محاولة") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmReset = false }) { Text("إلغاء") }
            },
        )
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(Color(0xFF0F766E), Color(0xFF0284C7))))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "رجوع", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "تصحيح: ${submission.userName.ifBlank { "طالب" }}",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "الدرجة الحالية: $currentTotal / ${submission.maxScore}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.88f),
                    )
                }
            }
        },
        bottomBar = {
            Surface(tonalElevation = 6.dp, shadowElevation = 8.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column {
                        Text("$currentTotal / ${submission.maxScore}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                        Text("الدرجة النهائية", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        enabled = !isSaving,
                        onClick = { onSaveManual(editableAnswers.toList(), overallFeedback) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(50.dp),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("جارٍ الحفظ…", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("حفظ الدرجات", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 780.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (hasEssay) {
                item(key = "grade_all_ai") {
                    Button(
                        enabled = !isGradingAi && !isSaving,
                        onClick = onGradeAllAi,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        if (isGradingAi) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("جارٍ التصحيح السريع بالـ AI…", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("صحّح كل المقالي بالذكاء الاصطناعي واحفظ", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            itemsIndexed(editableAnswers, key = { idx, ans -> "${ans.questionId}_$idx" }) { idx, ans ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "${idx + 1}. ${ans.questionText}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (ans.questionImageBase64.isNotBlank()) {
                            QuestionHeaderImage(imageBase64 = ans.questionImageBase64, maxHeight = 160.dp)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        if (ans.isEssay) {
                            Text(
                                text = "إجابة الطالب: ${ans.essayText.ifBlank { if (ans.essayImageBase64.isNotBlank()) "(إجابة مرفقة كصورة)" else "(فارغة)" }}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (ans.essayImageBase64.isNotBlank()) {
                                Text(
                                    text = "صورة إجابة الطالب (اضغط للتكبير):",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                QuestionHeaderImage(imageBase64 = ans.essayImageBase64, maxHeight = 220.dp)
                            }
                            if (ans.modelAnswer.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF059669).copy(alpha = 0.08f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "الإجابة النموذجية: ${ans.modelAnswer}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFF047857),
                                        modifier = Modifier.padding(10.dp),
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = ans.earnedPoints.toString(),
                                    onValueChange = { raw ->
                                        val v = (raw.filter(Char::isDigit).toIntOrNull() ?: 0).coerceIn(0, ans.maxPoints)
                                        editableAnswers[idx] = ans.copy(earnedPoints = v, gradedBy = "MANUAL")
                                    },
                                    label = { Text("من ${ans.maxPoints}") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.width(96.dp),
                                )
                                FilledTonalButton(
                                    enabled = !isGradingAi,
                                    onClick = {
                                        onGradeSingleEssayAi(ans) { score, fb ->
                                            editableAnswers[idx] = ans.copy(earnedPoints = score, feedback = fb, gradedBy = "AI")
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("صحّح بالـ AI")
                                }
                            }
                            OutlinedTextField(
                                value = ans.feedback,
                                onValueChange = { editableAnswers[idx] = ans.copy(feedback = it, gradedBy = "MANUAL") },
                                label = { Text("ملاحظة المدرس") },
                                maxLines = 3,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = if (ans.earnedPoints == ans.maxPoints) Color(0xFF059669) else MaterialTheme.colorScheme.error,
                                )
                                Text(
                                    text = "اختياري: ${ans.earnedPoints} / ${ans.maxPoints}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "overall_feedback") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = overallFeedback,
                        onValueChange = { overallFeedback = it },
                        label = { Text("ملاحظة عامة للطالب") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (onDeleteAndReset != null) {
                        androidx.compose.material3.OutlinedButton(
                            enabled = !isSaving,
                            onClick = { confirmReset = true },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text(
                                text = "حذف التسليم وإتاحة محاولة جديدة للطالب",
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}
