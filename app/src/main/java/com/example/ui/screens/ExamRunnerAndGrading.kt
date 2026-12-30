package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Exam
import com.example.data.ExamAnswer
import com.example.data.ExamGradingStatus
import com.example.data.ExamQuestion
import com.example.data.ExamQuestionType
import com.example.data.ExamSubmission
import com.example.data.UiState
import com.example.data.VideoCourse
import kotlinx.coroutines.delay

@Composable
fun ExamRunnerDialog(
    exam: Exam,
    isSubmitting: Boolean,
    isGradingAi: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (Map<String, Int>, Map<String, String>, Int, Boolean) -> Unit,
) {
    val selectedOptions = remember(exam.id) { mutableStateMapOf<String, Int>() }
    val essayTexts = remember(exam.id) { mutableStateMapOf<String, String>() }
    val flaggedIds = remember(exam.id) { mutableStateMapOf<String, Boolean>() }
    var elapsedSec by remember(exam.id) { mutableIntStateOf(0) }
    var autoAiGrade by remember(exam.id) { mutableStateOf(false) }
    var confirmUnansweredCount by remember { mutableIntStateOf(0) }
    val totalLimitSec = (exam.timeLimitMinutes * 60).coerceAtLeast(60)
    val scrollState = rememberScrollState()

    LaunchedEffect(exam.id) {
        while (elapsedSec < totalLimitSec) {
            delay(1000L)
            elapsedSec += 1
        }
        onSubmit(selectedOptions.toMap(), essayTexts.toMap(), elapsedSec, autoAiGrade)
    }

    val remaining = (totalLimitSec - elapsedSec).coerceAtLeast(0)
    val mins = remaining / 60
    val secs = remaining % 60
    val totalQ = exam.questions.size.coerceAtLeast(1)
    val answeredCount = exam.questions.indices.count { idx ->
        val q = exam.questions[idx]
        val qId = q.id.ifBlank { "q_${idx + 1}" }
        if (q.isEssay) !essayTexts[qId].isNullOrBlank() else selectedOptions.containsKey(qId)
    }
    val flaggedCount = flaggedIds.values.count { it }

    if (confirmUnansweredCount > 0) {
        AlertDialog(
            onDismissRequest = { confirmUnansweredCount = 0 },
            title = { Text("تأكيد تسليم الامتحان", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "لديك $confirmUnansweredCount سؤال لم تُجب عليه بعد" +
                        (if (flaggedCount > 0) " و$flaggedCount سؤال معلّم للمراجعة" else "") +
                        ". هل تريد تسليم الامتحان الآن؟",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmUnansweredCount = 0
                        onSubmit(selectedOptions.toMap(), essayTexts.toMap(), elapsedSec, autoAiGrade)
                    },
                ) { Text("تسليم الآن") }
            },
            dismissButton = {
                TextButton(onClick = { confirmUnansweredCount = 0 }) { Text("العودة للمراجعة") }
            },
        )
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(exam.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (remaining < 60) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("%02d:%02d".format(mins, secs), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { (answeredCount.toFloat() / totalQ.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "تمت الإجابة: $answeredCount من $totalQ" + if (flaggedCount > 0) " • معلّم للمراجعة: $flaggedCount" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (exam.description.isNotBlank()) {
                    Text(exam.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // Compact status pills for each question
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    exam.questions.forEachIndexed { idx, q ->
                        val qId = q.id.ifBlank { "q_${idx + 1}" }
                        val isAnswered = if (q.isEssay) !essayTexts[qId].isNullOrBlank() else selectedOptions.containsKey(qId)
                        val isFlagged = flaggedIds[qId] == true
                        val pillColor = when {
                            isFlagged -> Color(0xFFD97706).copy(alpha = 0.22f)
                            isAnswered -> Color(0xFF059669).copy(alpha = 0.2f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val pillText = when {
                            isFlagged -> Color(0xFFB45309)
                            isAnswered -> Color(0xFF047857)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = pillColor,
                        ) {
                            Text(
                                text = if (isFlagged) "${idx + 1}★" else "${idx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = pillText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
                exam.questions.forEachIndexed { idx, q ->
                    val qId = q.id.ifBlank { "q_${idx + 1}" }
                    val isFlagged = flaggedIds[qId] == true
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = if (isFlagged) BorderStroke(1.dp, Color(0xFFD97706)) else null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "${idx + 1}. ${q.question} (${q.points} د)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = { flaggedIds[qId] = !isFlagged },
                                ) {
                                    Text(
                                        text = if (isFlagged) "★ مراجعة" else "☆ علّم",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isFlagged) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (q.isEssay) {
                                OutlinedTextField(
                                    value = essayTexts[qId].orEmpty(),
                                    onValueChange = { essayTexts[qId] = it },
                                    label = { Text("إجابتك المقالية") },
                                    minLines = 3,
                                    maxLines = 6,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                q.options.forEachIndexed { optIdx, optText ->
                                    val chosen = selectedOptions[qId] == optIdx
                                    Surface(
                                        onClick = { selectedOptions[qId] = optIdx },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        ) {
                                            RadioButton(selected = chosen, onClick = { selectedOptions[qId] = optIdx })
                                            Text(optText, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (exam.hasEssay) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF4F46E5).copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFF4F46E5))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "صحّح الأسئلة المقالية بالذكاء الاصطناعي فوراً عند التسليم",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(checked = autoAiGrade, onCheckedChange = { autoAiGrade = it })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting,
                onClick = {
                    val unanswered = totalQ - answeredCount
                    if (unanswered > 0) {
                        confirmUnansweredCount = unanswered
                    } else {
                        onSubmit(selectedOptions.toMap(), essayTexts.toMap(), elapsedSec, autoAiGrade)
                    }
                },
                modifier = Modifier.testTag("exam_submit_button"),
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isGradingAi) "جارٍ التصحيح بالـ AI..." else "جارٍ التسليم...")
                } else {
                    Text("تسليم الامتحان")
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !isSubmitting, onClick = onDismiss) { Text("خروج") }
        },
    )
}

@Composable
fun ExamAnswerReviewDialog(
    exam: Exam,
    selectedOptions: Map<String, Int>,
    essayTexts: Map<String, String>,
    scoreSummary: String,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("مراجعة الإجابات النموذجية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(scoreSummary, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                exam.questions.forEachIndexed { idx, q ->
                    val qId = q.id.ifBlank { "q_${idx + 1}" }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${idx + 1}. ${q.question}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            if (q.isEssay) {
                                Text("إجابتك: ${essayTexts[qId].orEmpty().ifBlank { "(بدون إجابة)" }}", style = MaterialTheme.typography.labelSmall)
                                if (q.modelAnswer.isNotBlank()) {
                                    Text(
                                        "الإجابة النموذجية: ${q.modelAnswer}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF047857),
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            } else {
                                val chosen = selectedOptions[qId] ?: -1
                                val isRight = chosen == q.correctIndex
                                val chosenText = q.options.getOrNull(chosen) ?: "(لم تختر)"
                                val rightText = q.options.getOrNull(q.correctIndex).orEmpty()
                                Text(
                                    text = "إجابتك: $chosenText ${if (isRight) "✓" else "✕"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isRight) Color(0xFF047857) else MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (!isRight && rightText.isNotBlank()) {
                                    Text("الصحيحة: $rightText", style = MaterialTheme.typography.labelSmall, color = Color(0xFF047857))
                                }
                                if (q.explanation.isNotBlank()) {
                                    Text("التفسير: ${q.explanation}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("تم") } },
    )
}

@Composable
fun AiExamGeneratorDialog(
    courses: List<VideoCourse>,
    initialCourseId: String,
    isGenerating: Boolean,
    onDismiss: () -> Unit,
    onGenerate: (String, String, Int, Int, String, ByteArray?, String, Bitmap?, String) -> Unit,
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("فيزياء") }
    var mcqCountText by remember { mutableStateOf("5") }
    var essayCountText by remember { mutableStateOf("2") }
    var extraText by remember { mutableStateOf("") }
    var pickedFileName by remember { mutableStateOf("") }
    var pickedMime by remember { mutableStateOf("") }
    var pickedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pickedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var fileError by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        fileError = null
        runCatching {
            val mime = context.contentResolver.getType(uri).orEmpty()
            var displayName = "ملف مرفق"
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) displayName = c.getString(idx) ?: displayName
            }
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("تعذر قراءة الملف.")
            if (rawBytes.size > 15 * 1024 * 1024) {
                throw IllegalArgumentException("حجم الملف أكبر من 15 ميجابايت — اختر ملفاً أصغر.")
            }
            pickedFileName = displayName
            pickedMime = mime
            when {
                mime.startsWith("image/") -> {
                    pickedBitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                    pickedBytes = null
                }
                mime.startsWith("text/") || displayName.endsWith(".txt", ignoreCase = true) -> {
                    extraText = rawBytes.toString(Charsets.UTF_8).take(18_000)
                    pickedBytes = null
                    pickedBitmap = null
                }
                else -> {
                    pickedBytes = rawBytes
                    pickedBitmap = null
                }
            }
        }.onFailure { err ->
            fileError = err.message ?: "تعذر قراءة الملف."
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isGenerating) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("توليد امتحان من ملف بالـ AI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "ارفع ملف PDF أو صورة صفحة أو ملف نصي (أو الصق النص)، والذكاء الاصطناعي هيجهّزلك الأسئلة والاختيارات والإجابات النموذجية.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان الامتحان") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("المادة") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = mcqCountText,
                        onValueChange = { mcqCountText = it.filter(Char::isDigit).take(2) },
                        label = { Text("عدد الاختياري") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = essayCountText,
                        onValueChange = { essayCountText = it.filter(Char::isDigit).take(2) },
                        label = { Text("عدد المقالي") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("application/pdf", "image/*", "text/plain")) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("ai_exam_pick_file_button"),
                ) {
                    Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (pickedFileName.isBlank()) "اختيار ملف (PDF / صورة / TXT)" else "تم اختيار: $pickedFileName")
                }
                if (fileError != null) {
                    Text(fileError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = extraText,
                    onValueChange = { extraText = it },
                    label = { Text("أو الصق محتوى الدرس / ملاحظات إضافية") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isGenerating && (pickedBytes != null || pickedBitmap != null || extraText.isNotBlank()),
                onClick = {
                    val mcq = mcqCountText.toIntOrNull() ?: 5
                    val essay = essayCountText.toIntOrNull() ?: 2
                    onGenerate(
                        subject.ifBlank { "عام" },
                        title.trim(),
                        mcq,
                        essay,
                        extraText.trim(),
                        pickedBytes,
                        pickedMime,
                        pickedBitmap,
                        initialCourseId,
                    )
                },
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(6.dp))
                    Text("جارٍ التوليد...")
                } else {
                    Text("توليد الامتحان")
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !isGenerating, onClick = onDismiss) { Text("إلغاء") }
        },
    )
}

@Composable
fun ExamEditorDialog(
    existing: Exam?,
    initialTitle: String,
    initialSubject: String,
    initialQuestions: List<ExamQuestion>,
    initialCourseId: String,
    courses: List<VideoCourse>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Int, Int, Boolean, Boolean, List<ExamQuestion>) -> Unit,
) {
    var title by remember { mutableStateOf(existing?.title ?: initialTitle) }
    var subject by remember { mutableStateOf(existing?.subject ?: initialSubject.ifBlank { "فيزياء" }) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var selectedCourseId by remember { mutableStateOf(existing?.courseId ?: initialCourseId) }
    var timeLimitText by remember { mutableStateOf((existing?.timeLimitMinutes ?: 20).toString()) }
    var passingText by remember { mutableStateOf((existing?.passingPercent ?: 50).toString()) }
    var allowRetake by remember { mutableStateOf(existing?.allowRetake ?: true) }
    var published by remember { mutableStateOf(existing?.published ?: true) }
    val questions = remember {
        mutableStateListOf<ExamQuestion>().apply {
            addAll(existing?.questions ?: initialQuestions)
        }
    }

    var qDraftText by remember { mutableStateOf("") }
    var qDraftEssay by remember { mutableStateOf(false) }
    var qDraftOpt0 by remember { mutableStateOf("") }
    var qDraftOpt1 by remember { mutableStateOf("") }
    var qDraftOpt2 by remember { mutableStateOf("") }
    var qDraftOpt3 by remember { mutableStateOf("") }
    var qDraftCorrect by remember { mutableIntStateOf(0) }
    var qDraftModelAns by remember { mutableStateOf("") }
    var qDraftPoints by remember { mutableStateOf("2") }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(
                if (existing == null) "إنشاء / مراجعة الامتحان" else "تعديل الامتحان",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان الامتحان") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("المادة") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف مختصر (اختياري)") },
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = timeLimitText,
                        onValueChange = { timeLimitText = it.filter(Char::isDigit).take(3) },
                        label = { Text("المدة (دقيقة)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = passingText,
                        onValueChange = { passingText = it.filter(Char::isDigit).take(3) },
                        label = { Text("النجاح (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                }
                if (courses.isNotEmpty()) {
                    Text("ربط بكورس (اختياري):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(
                            selected = selectedCourseId.isBlank(),
                            onClick = { selectedCourseId = "" },
                            label = { Text("عام") },
                        )
                        courses.take(8).forEach { c ->
                            FilterChip(
                                selected = selectedCourseId == c.id,
                                onClick = { selectedCourseId = c.id },
                                label = { Text(c.title.take(18)) },
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("السماح بالإعادة", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = allowRetake, onCheckedChange = { allowRetake = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("منشور للطلاب", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = published, onCheckedChange = { published = it })
                }
                HorizontalDivider()
                Text("الأسئلة المضافة (${questions.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                questions.forEachIndexed { idx, q ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${idx + 1}. [${q.typeEnum.labelAr}] ${q.question}", style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                Text("${q.points} درجة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { questions.removeAt(idx) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "حذف سؤال", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                HorizontalDivider()
                Text("إضافة سؤال جديد", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !qDraftEssay, onClick = { qDraftEssay = false }, label = { Text("اختياري") })
                    FilterChip(selected = qDraftEssay, onClick = { qDraftEssay = true }, label = { Text("مقالي") })
                }
                OutlinedTextField(
                    value = qDraftText,
                    onValueChange = { qDraftText = it },
                    label = { Text("نص السؤال") },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (qDraftEssay) {
                    OutlinedTextField(
                        value = qDraftModelAns,
                        onValueChange = { qDraftModelAns = it },
                        label = { Text("الإجابة النموذجية (لتصحيح الـ AI / المدرس)") },
                        minLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    listOf(
                        0 to (qDraftOpt0 to { v: String -> qDraftOpt0 = v }),
                        1 to (qDraftOpt1 to { v: String -> qDraftOpt1 = v }),
                        2 to (qDraftOpt2 to { v: String -> qDraftOpt2 = v }),
                        3 to (qDraftOpt3 to { v: String -> qDraftOpt3 = v }),
                    ).forEach { (i, pair) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = qDraftCorrect == i, onClick = { qDraftCorrect = i })
                            OutlinedTextField(
                                value = pair.first,
                                onValueChange = pair.second,
                                label = { Text("اختيار ${i + 1}") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = qDraftPoints,
                        onValueChange = { qDraftPoints = it.filter(Char::isDigit).take(2) },
                        label = { Text("الدرجة") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.width(90.dp),
                    )
                    FilledTonalButton(
                        onClick = {
                            if (qDraftText.isBlank()) return@FilledTonalButton
                            val opts = listOf(qDraftOpt0, qDraftOpt1, qDraftOpt2, qDraftOpt3).map { it.trim() }.filter { it.isNotBlank() }
                            if (!qDraftEssay && opts.size < 2) return@FilledTonalButton
                            questions.add(
                                ExamQuestion(
                                    id = "q_${questions.size + 1}_${System.currentTimeMillis() % 1000}",
                                    type = if (qDraftEssay) ExamQuestionType.ESSAY.key else ExamQuestionType.MCQ.key,
                                    question = qDraftText.trim(),
                                    options = if (qDraftEssay) emptyList() else opts,
                                    correctIndex = if (qDraftEssay) 0 else qDraftCorrect.coerceIn(0, (opts.size - 1).coerceAtLeast(0)),
                                    modelAnswer = qDraftModelAns.trim(),
                                    points = (qDraftPoints.toIntOrNull() ?: 1).coerceIn(1, 100),
                                ),
                            )
                            qDraftText = ""
                            qDraftOpt0 = ""
                            qDraftOpt1 = ""
                            qDraftOpt2 = ""
                            qDraftOpt3 = ""
                            qDraftModelAns = ""
                        },
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة السؤال")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving && title.trim().length >= 2 && questions.isNotEmpty(),
                onClick = {
                    val cTitle = courses.firstOrNull { it.id == selectedCourseId }?.title.orEmpty()
                    onSave(
                        title.trim(),
                        subject.trim().ifBlank { "عام" },
                        description.trim(),
                        selectedCourseId,
                        cTitle,
                        (timeLimitText.toIntOrNull() ?: 20).coerceIn(1, 240),
                        (passingText.toIntOrNull() ?: 50).coerceIn(1, 100),
                        allowRetake,
                        published,
                        questions.toList(),
                    )
                },
            ) {
                Text(if (isSaving) "جارٍ الحفظ..." else "حفظ الامتحان")
            }
        },
        dismissButton = { TextButton(enabled = !isSaving, onClick = onDismiss) { Text("إلغاء") } },
    )
}

@Composable
fun ExamSubmissionsGradingDialog(
    exam: Exam,
    submissionsState: UiState<List<ExamSubmission>>,
    isSaving: Boolean,
    isGradingAi: Boolean,
    onDismiss: () -> Unit,
    onGradeSingleEssayAi: (ExamAnswer, (Int, String) -> Unit) -> Unit,
    onGradeAllAi: (ExamSubmission) -> Unit,
    onSaveManual: (ExamSubmission, List<ExamAnswer>, String) -> Unit,
) {
    var activeSubmission by remember { mutableStateOf<ExamSubmission?>(null) }

    activeSubmission?.let { sub ->
        val editableAnswers = remember(sub.id) { mutableStateListOf<ExamAnswer>().apply { addAll(sub.answers) } }
        var overallFeedback by remember(sub.id) { mutableStateOf(sub.overallFeedback) }
        AlertDialog(
            onDismissRequest = { activeSubmission = null },
            title = { Text("تصحيح: ${sub.userName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        enabled = !isGradingAi && !isSaving,
                        onClick = { onGradeAllAi(sub); activeSubmission = null },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isGradingAi) "جارٍ التصحيح بالـ AI..." else "صحّح كل المقالي بالذكاء الاصطناعي واحفظ")
                    }
                    editableAnswers.forEachIndexed { idx, ans ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${idx + 1}. ${ans.questionText}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                if (ans.isEssay) {
                                    Text("إجابة الطالب: ${ans.essayText.ifBlank { "(فارغة)" }}", style = MaterialTheme.typography.bodySmall)
                                    if (ans.modelAnswer.isNotBlank()) {
                                        Text("الإجابة النموذجية: ${ans.modelAnswer}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedTextField(
                                            value = ans.earnedPoints.toString(),
                                            onValueChange = { raw ->
                                                val v = (raw.filter(Char::isDigit).toIntOrNull() ?: 0).coerceIn(0, ans.maxPoints)
                                                editableAnswers[idx] = ans.copy(earnedPoints = v, gradedBy = "MANUAL")
                                            },
                                            label = { Text("من ${ans.maxPoints}") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.width(88.dp),
                                        )
                                        FilledTonalButton(
                                            enabled = !isGradingAi,
                                            onClick = {
                                                onGradeSingleEssayAi(ans) { score, fb ->
                                                    editableAnswers[idx] = ans.copy(earnedPoints = score, feedback = fb, gradedBy = "AI")
                                                }
                                            },
                                        ) {
                                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("صحّح بالـ AI")
                                        }
                                    }
                                    OutlinedTextField(
                                        value = ans.feedback,
                                        onValueChange = { editableAnswers[idx] = ans.copy(feedback = it, gradedBy = "MANUAL") },
                                        label = { Text("ملاحظة المدرس") },
                                        maxLines = 2,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (ans.earnedPoints == ans.maxPoints) Color(0xFF059669) else MaterialTheme.colorScheme.error)
                                        Text("اختياري: ${ans.earnedPoints}/${ans.maxPoints}", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = overallFeedback,
                        onValueChange = { overallFeedback = it },
                        label = { Text("ملاحظة عامة للطالب") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSaving,
                    onClick = {
                        onSaveManual(sub, editableAnswers.toList(), overallFeedback)
                        activeSubmission = null
                    },
                ) { Text("حفظ الدرجات") }
            },
            dismissButton = { TextButton(onClick = { activeSubmission = null }) { Text("إلغاء") } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تسليمات: ${exam.title}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (submissionsState) {
                    is UiState.Loading -> CircularProgressIndicator()
                    is UiState.Error -> Text(submissionsState.message, color = MaterialTheme.colorScheme.error)
                    is UiState.Success -> {
                        if (submissionsState.data.isEmpty()) {
                            Text("لا توجد تسليمات لهذا الامتحان بعد.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            submissionsState.data.forEach { sub ->
                                Surface(
                                    onClick = { activeSubmission = sub },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(sub.userName.ifBlank { "طالب" }, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                "${sub.totalScore}/${sub.maxScore} (${sub.percentage}%) • ${sub.statusEnum.labelAr}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        TextButton(onClick = { activeSubmission = sub }) { Text("تصحيح") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } },
    )
}
