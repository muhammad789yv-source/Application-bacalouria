package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.ui.components.QuestionHeaderImage
import com.example.ui.components.encodeCompactExamImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ExamRunnerDialog(
    exam: Exam,
    isSubmitting: Boolean,
    isGradingAi: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (Map<String, Int>, Map<String, String>, Map<String, String>, Int, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val selectedOptions = remember(exam.id) { mutableStateMapOf<String, Int>() }
    val essayTexts = remember(exam.id) { mutableStateMapOf<String, String>() }
    val essayImages = remember(exam.id) { mutableStateMapOf<String, String>() }
    val flaggedIds = remember(exam.id) { mutableStateMapOf<String, Boolean>() }
    var elapsedSec by remember(exam.id) { mutableIntStateOf(0) }
    var autoAiGrade by remember(exam.id) { mutableStateOf(false) }
    var confirmUnansweredCount by remember { mutableIntStateOf(0) }
    var pendingEssayPhotoQId by remember(exam.id) { mutableStateOf<String?>(null) }
    var encodingEssayQId by remember(exam.id) { mutableStateOf<String?>(null) }
    var imagePickError by remember(exam.id) { mutableStateOf<String?>(null) }
    val totalLimitSec = (exam.timeLimitMinutes * 60).coerceAtLeast(60)
    val scrollState = rememberScrollState()

    val essayImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        val targetQId = pendingEssayPhotoQId
        pendingEssayPhotoQId = null
        if (uri == null || targetQId.isNullOrBlank()) return@rememberLauncherForActivityResult
        imagePickError = null
        encodingEssayQId = targetQId
        scope.launch {
            encodeCompactExamImage(context, uri, maxDimension = 720, maxBytes = 85_000)
                .onSuccess { b64 -> essayImages[targetQId] = b64 }
                .onFailure { err -> imagePickError = err.message ?: "تعذر تجهيز الصورة." }
            encodingEssayQId = null
        }
    }

    LaunchedEffect(exam.id) {
        while (elapsedSec < totalLimitSec) {
            delay(1000L)
            elapsedSec += 1
        }
        onSubmit(selectedOptions.toMap(), essayTexts.toMap(), essayImages.toMap(), elapsedSec, autoAiGrade)
    }

    val remaining = (totalLimitSec - elapsedSec).coerceAtLeast(0)
    val mins = remaining / 60
    val secs = remaining % 60
    val totalQ = exam.questions.size.coerceAtLeast(1)
    val answeredCount = exam.questions.indices.count { idx ->
        val q = exam.questions[idx]
        val qId = q.id.ifBlank { "q_${idx + 1}" }
        if (q.isEssay) {
            !essayTexts[qId].isNullOrBlank() || !essayImages[qId].isNullOrBlank()
        } else {
            selectedOptions.containsKey(qId)
        }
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
                        onSubmit(selectedOptions.toMap(), essayTexts.toMap(), essayImages.toMap(), elapsedSec, autoAiGrade)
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
                if (exam.coverBase64.isNotBlank()) {
                    ExamCoverImageBanner(
                        coverBase64 = exam.coverBase64,
                        title = exam.title,
                        height = 132.dp,
                    )
                }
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
                        val isAnswered = if (q.isEssay) {
                            !essayTexts[qId].isNullOrBlank() || !essayImages[qId].isNullOrBlank()
                        } else {
                            selectedOptions.containsKey(qId)
                        }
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
                            if (q.imageBase64.isNotBlank() || q.imageUrl.isNotBlank()) {
                                QuestionHeaderImage(
                                    imageBase64 = q.imageBase64,
                                    imageUrl = q.imageUrl,
                                    maxHeight = 190.dp,
                                )
                            }
                            if (q.isEssay) {
                                OutlinedTextField(
                                    value = essayTexts[qId].orEmpty(),
                                    onValueChange = { essayTexts[qId] = it },
                                    label = { Text("إجابتك المقالية (أو ارفع صورة بالأسفل)") },
                                    minLines = 3,
                                    maxLines = 6,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                val attachedPhoto = essayImages[qId].orEmpty()
                                val isEncodingThis = encodingEssayQId == qId
                                if (attachedPhoto.isNotBlank()) {
                                    QuestionHeaderImage(
                                        imageBase64 = attachedPhoto,
                                        maxHeight = 180.dp,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        OutlinedButton(
                                            enabled = !isEncodingThis,
                                            onClick = {
                                                pendingEssayPhotoQId = qId
                                                essayImagePicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                                )
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("تغيير الصورة", style = MaterialTheme.typography.labelMedium)
                                        }
                                        TextButton(
                                            enabled = !isEncodingThis,
                                            onClick = { essayImages.remove(qId) },
                                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        ) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف صورة الإجابة", modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("حذف", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                } else {
                                    OutlinedButton(
                                        enabled = encodingEssayQId == null,
                                        onClick = {
                                            pendingEssayPhotoQId = qId
                                            essayImagePicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("exam_essay_upload_photo_$qId"),
                                    ) {
                                        if (isEncodingThis) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            Spacer(Modifier.width(8.dp))
                                            Text("جارٍ تجهيز الصورة...", style = MaterialTheme.typography.labelMedium)
                                        } else {
                                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("رفع صورة الإجابة (اختياري)", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                                if (imagePickError != null && pendingEssayPhotoQId == null && encodingEssayQId == null) {
                                    Text(
                                        text = imagePickError.orEmpty(),
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            } else {
                                q.options.forEachIndexed { optIdx, optText ->
                                    val chosen = selectedOptions[qId] == optIdx
                                    val optImg = q.optionImages.getOrNull(optIdx).orEmpty()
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
                                        Column(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                RadioButton(selected = chosen, onClick = { selectedOptions[qId] = optIdx })
                                                Text(optText, style = MaterialTheme.typography.bodySmall)
                                            }
                                            if (optImg.isNotBlank()) {
                                                QuestionHeaderImage(
                                                    imageBase64 = optImg,
                                                    maxHeight = 120.dp,
                                                    modifier = Modifier.padding(horizontal = 4.dp),
                                                )
                                            }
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
                        onSubmit(selectedOptions.toMap(), essayTexts.toMap(), essayImages.toMap(), elapsedSec, autoAiGrade)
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
    essayImages: Map<String, String> = emptyMap(),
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
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${idx + 1}. ${q.question}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            if (q.imageBase64.isNotBlank() || q.imageUrl.isNotBlank()) {
                                QuestionHeaderImage(
                                    imageBase64 = q.imageBase64,
                                    imageUrl = q.imageUrl,
                                    maxHeight = 140.dp,
                                )
                            }
                            if (q.isEssay) {
                                val eImg = essayImages[qId].orEmpty()
                                Text("إجابتك: ${essayTexts[qId].orEmpty().ifBlank { if (eImg.isNotBlank()) "(إجابة مرفقة كصورة)" else "(بدون إجابة)" }}", style = MaterialTheme.typography.labelSmall)
                                if (eImg.isNotBlank()) {
                                    QuestionHeaderImage(imageBase64 = eImg, maxHeight = 160.dp)
                                }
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
                                val chosenImg = q.optionImages.getOrNull(chosen).orEmpty()
                                val rightImg = q.optionImages.getOrNull(q.correctIndex).orEmpty()
                                Text(
                                    text = "إجابتك: $chosenText ${if (isRight) "✓" else "✕"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isRight) Color(0xFF047857) else MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (chosenImg.isNotBlank()) {
                                    QuestionHeaderImage(imageBase64 = chosenImg, maxHeight = 100.dp)
                                }
                                if (!isRight && (rightText.isNotBlank() || rightImg.isNotBlank())) {
                                    Text("الصحيحة: $rightText", style = MaterialTheme.typography.labelSmall, color = Color(0xFF047857))
                                    if (rightImg.isNotBlank()) {
                                        QuestionHeaderImage(imageBase64 = rightImg, maxHeight = 100.dp)
                                    }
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
    onSave: (
        title: String,
        subject: String,
        description: String,
        courseId: String,
        courseTitle: String,
        timeLimitMinutes: Int,
        passingPercent: Int,
        allowRetake: Boolean,
        published: Boolean,
        isClosed: Boolean,
        accessCode: String,
        startsAtMs: Long,
        endsAtMs: Long,
        coverBase64: String,
        questions: List<ExamQuestion>,
    ) -> Unit,
) {
    var title by remember { mutableStateOf(existing?.title ?: initialTitle) }
    var subject by remember { mutableStateOf(existing?.subject ?: initialSubject.ifBlank { "فيزياء" }) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var selectedCourseId by remember { mutableStateOf(existing?.courseId ?: initialCourseId) }
    var timeLimitText by remember { mutableStateOf((existing?.timeLimitMinutes ?: 20).toString()) }
    var passingText by remember { mutableStateOf((existing?.passingPercent ?: 50).toString()) }
    var allowRetake by remember { mutableStateOf(existing?.allowRetake ?: true) }
    var published by remember { mutableStateOf(existing?.published ?: true) }
    var isClosed by remember { mutableStateOf(existing?.isClosed ?: false) }
    var accessCode by remember { mutableStateOf(existing?.accessCode.orEmpty()) }
    var startsAtMs by remember { mutableStateOf(existing?.startsAtMs ?: 0L) }
    var endsAtMs by remember { mutableStateOf(existing?.endsAtMs ?: 0L) }
    var coverBase64 by remember { mutableStateOf(existing?.coverBase64.orEmpty()) }
    var scheduleError by remember { mutableStateOf<String?>(null) }
    val questions = remember {
        mutableStateListOf<ExamQuestion>().apply {
            addAll(existing?.questions ?: initialQuestions)
        }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var qDraftText by remember { mutableStateOf("") }
    var qDraftEssay by remember { mutableStateOf(false) }
    var qDraftOpt0 by remember { mutableStateOf("") }
    var qDraftOpt1 by remember { mutableStateOf("") }
    var qDraftOpt2 by remember { mutableStateOf("") }
    var qDraftOpt3 by remember { mutableStateOf("") }
    var qDraftCorrect by remember { mutableIntStateOf(0) }
    var qDraftModelAns by remember { mutableStateOf("") }
    var qDraftPoints by remember { mutableStateOf("2") }
    var qDraftImageBase64 by remember { mutableStateOf("") }
    val qDraftOptImages = remember { mutableStateListOf("", "", "", "") }
    var pendingPickTarget by remember { mutableStateOf<String?>(null) }
    var isEncodingDraftImage by remember { mutableStateOf(false) }
    var draftImageError by remember { mutableStateOf<String?>(null) }
    var saveSizeWarning by remember { mutableStateOf<String?>(null) }

    val draftImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        val target = pendingPickTarget
        pendingPickTarget = null
        if (uri == null || target == null) return@rememberLauncherForActivityResult
        draftImageError = null
        isEncodingDraftImage = true
        val maxDim = when (target) {
            "cover" -> 900
            "question" -> 720
            else -> 560
        }
        val maxB = when (target) {
            "cover" -> 140_000
            "question" -> 85_000
            else -> 55_000
        }
        scope.launch {
            encodeCompactExamImage(context, uri, maxDimension = maxDim, maxBytes = maxB)
                .onSuccess { b64 ->
                    when (target) {
                        "cover" -> coverBase64 = b64
                        "question" -> qDraftImageBase64 = b64
                        else -> {
                            val idx = target.removePrefix("opt_").toIntOrNull()
                            if (idx != null && idx in 0..3) qDraftOptImages[idx] = b64
                        }
                    }
                }
                .onFailure { err -> draftImageError = err.message ?: "تعذر تجهيز الصورة." }
            isEncodingDraftImage = false
        }
    }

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
                // Exam Cover Image picker
                Text("صورة غلاف الامتحان (اختياري)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                if (coverBase64.isNotBlank()) {
                    ExamCoverImageBanner(
                        coverBase64 = coverBase64,
                        title = title.ifBlank { "الامتحان" },
                        height = 128.dp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            enabled = !isEncodingDraftImage,
                            onClick = {
                                pendingPickTarget = "cover"
                                draftImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f).testTag("exam_editor_change_cover"),
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تغيير الغلاف", style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(
                            onClick = { coverBase64 = "" },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف صورة الغلاف", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("إزالة", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                } else {
                    OutlinedButton(
                        enabled = !isEncodingDraftImage,
                        onClick = {
                            pendingPickTarget = "cover"
                            draftImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("exam_editor_pick_cover"),
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("اختيار صورة غلاف للامتحان", style = MaterialTheme.typography.labelMedium)
                    }
                }
                HorizontalDivider()
                // Access Controls: Lock / Access Code / Start & End Schedule
                Text("التحكم في فتح وإغلاق الامتحان", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isClosed) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f) else Color(0xFF059669).copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = if (isClosed) MaterialTheme.colorScheme.error else Color(0xFF059669),
                            modifier = Modifier.size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isClosed) "الامتحان مغلق حالياً" else "الامتحان مفتوح للطلاب",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (isClosed) "لن يتمكن الطلاب من الدخول أو التسليم" else "يمكن للطلاب البدء حسب الموعد والكود",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = isClosed,
                            onCheckedChange = { isClosed = it },
                            modifier = Modifier.testTag("exam_editor_closed_switch"),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = accessCode,
                        onValueChange = { accessCode = it.trim().take(32) },
                        label = { Text("كود الدخول (اختياري)") },
                        leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("exam_editor_access_code"),
                    )
                    FilledTonalButton(
                        onClick = { accessCode = generateRandomExamCode(6) },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("توليد", style = MaterialTheme.typography.labelSmall)
                    }
                }
                ExamSchedulePickerField(
                    label = "موعد البداية (اختياري)",
                    epochMs = startsAtMs,
                    onPick = {
                        startsAtMs = it
                        scheduleError = if (endsAtMs > 0L && endsAtMs <= it) {
                            "موعد الانتهاء يجب أن يكون بعد موعد البداية."
                        } else null
                    },
                    onClear = {
                        startsAtMs = 0L
                        scheduleError = null
                    },
                    testTag = "exam_editor_pick_start",
                )
                ExamSchedulePickerField(
                    label = "موعد الانتهاء (اختياري)",
                    epochMs = endsAtMs,
                    onPick = {
                        endsAtMs = it
                        scheduleError = if (startsAtMs > 0L && it <= startsAtMs) {
                            "موعد الانتهاء يجب أن يكون بعد موعد البداية."
                        } else null
                    },
                    onClear = {
                        endsAtMs = 0L
                        scheduleError = null
                    },
                    testTag = "exam_editor_pick_end",
                )
                if (scheduleError != null) {
                    Text(
                        text = scheduleError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelSmall,
                    )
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
                            val hasAnyImg = q.imageBase64.isNotBlank() || q.imageUrl.isNotBlank() || q.optionImages.any { it.isNotBlank() }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${idx + 1}. [${q.typeEnum.labelAr}] ${q.question}" + if (hasAnyImg) " 📷" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                )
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
                // Question image picker
                if (qDraftImageBase64.isNotBlank()) {
                    QuestionHeaderImage(imageBase64 = qDraftImageBase64, maxHeight = 140.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            enabled = !isEncodingDraftImage,
                            onClick = {
                                pendingPickTarget = "question"
                                draftImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تغيير صورة السؤال", style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(
                            onClick = { qDraftImageBase64 = "" },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف صورة السؤال", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("إزالة", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                } else {
                    OutlinedButton(
                        enabled = !isEncodingDraftImage,
                        onClick = {
                            pendingPickTarget = "question"
                            draftImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("exam_editor_pick_question_image"),
                    ) {
                        if (isEncodingDraftImage) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                            Text("جارٍ ضغط الصورة...", style = MaterialTheme.typography.labelSmall)
                        } else {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("إرفاق صورة للسؤال (اختياري)", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                if (draftImageError != null) {
                    Text(draftImageError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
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
                        val optImg = qDraftOptImages[i]
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                IconButton(
                                    enabled = !isEncodingDraftImage,
                                    onClick = {
                                        pendingPickTarget = "opt_$i"
                                        draftImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    modifier = Modifier.testTag("exam_editor_pick_opt_image_$i"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AddPhotoAlternate,
                                        contentDescription = "إرفاق صورة للاختيار ${i + 1}",
                                        tint = if (optImg.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (optImg.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(start = 40.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    QuestionHeaderImage(
                                        imageBase64 = optImg,
                                        maxHeight = 84.dp,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(onClick = { qDraftOptImages[i] = "" }) {
                                        Icon(
                                            Icons.Filled.DeleteOutline,
                                            contentDescription = "حذف صورة الاختيار ${i + 1}",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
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
                        enabled = !isEncodingDraftImage,
                        onClick = {
                            if (qDraftText.isBlank()) return@FilledTonalButton
                            val rawTexts = listOf(qDraftOpt0, qDraftOpt1, qDraftOpt2, qDraftOpt3)
                            val paired = rawTexts.mapIndexedNotNull { idx, txt ->
                                val cleanTxt = txt.trim()
                                val img = qDraftOptImages[idx]
                                if (cleanTxt.isNotBlank() || img.isNotBlank()) {
                                    (cleanTxt.ifBlank { "صورة ${idx + 1}" }) to img
                                } else null
                            }
                            if (!qDraftEssay && paired.size < 2) return@FilledTonalButton
                            val finalOpts = if (qDraftEssay) emptyList() else paired.map { it.first }
                            val finalOptImgs = if (qDraftEssay) emptyList() else paired.map { it.second }
                            val remappedCorrect = if (qDraftEssay) {
                                0
                            } else {
                                val rawCorrectIdx = qDraftCorrect.coerceIn(0, 3)
                                var mapped = 0
                                var seen = 0
                                rawTexts.forEachIndexed { idx, txt ->
                                    val present = txt.trim().isNotBlank() || qDraftOptImages[idx].isNotBlank()
                                    if (idx == rawCorrectIdx && present) mapped = seen
                                    if (present) seen += 1
                                }
                                mapped.coerceIn(0, (finalOpts.size - 1).coerceAtLeast(0))
                            }
                            questions.add(
                                ExamQuestion(
                                    id = "q_${questions.size + 1}_${System.currentTimeMillis() % 1000}",
                                    type = if (qDraftEssay) ExamQuestionType.ESSAY.key else ExamQuestionType.MCQ.key,
                                    question = qDraftText.trim(),
                                    options = finalOpts,
                                    correctIndex = remappedCorrect,
                                    modelAnswer = qDraftModelAns.trim(),
                                    points = (qDraftPoints.toIntOrNull() ?: 1).coerceIn(1, 100),
                                    imageBase64 = qDraftImageBase64,
                                    optionImages = if (finalOptImgs.any { it.isNotBlank() }) finalOptImgs else emptyList(),
                                ),
                            )
                            qDraftText = ""
                            qDraftOpt0 = ""
                            qDraftOpt1 = ""
                            qDraftOpt2 = ""
                            qDraftOpt3 = ""
                            qDraftModelAns = ""
                            qDraftImageBase64 = ""
                            for (i in 0..3) qDraftOptImages[i] = ""
                            saveSizeWarning = null
                        },
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة السؤال")
                    }
                }
                if (saveSizeWarning != null) {
                    Text(
                        text = saveSizeWarning.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving && !isEncodingDraftImage && title.trim().length >= 2 && questions.isNotEmpty() && scheduleError == null,
                onClick = {
                    if (startsAtMs > 0L && endsAtMs > 0L && endsAtMs <= startsAtMs) {
                        scheduleError = "موعد الانتهاء يجب أن يكون بعد موعد البداية."
                        return@Button
                    }
                    val approxImageChars = coverBase64.length + questions.sumOf { q ->
                        q.imageBase64.length + q.optionImages.sumOf { it.length }
                    }
                    if (approxImageChars > 820_000) {
                        saveSizeWarning = "مجموع حجم الصور والغلاف في الامتحان كبير جداً للحفظ السحابي. قلّل عدد الصور أو استبدلها بصور أصغر."
                        return@Button
                    }
                    saveSizeWarning = null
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
                        isClosed,
                        accessCode.trim(),
                        startsAtMs,
                        endsAtMs,
                        coverBase64,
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
                                if (ans.questionImageBase64.isNotBlank()) {
                                    QuestionHeaderImage(
                                        imageBase64 = ans.questionImageBase64,
                                        maxHeight = 140.dp,
                                    )
                                }
                                if (ans.isEssay) {
                                    Text(
                                        "إجابة الطالب: ${ans.essayText.ifBlank { if (ans.essayImageBase64.isNotBlank()) "(إجابة مرفقة كصورة)" else "(فارغة)" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    if (ans.essayImageBase64.isNotBlank()) {
                                        Text(
                                            "صورة إجابة الطالب (اضغط للتكبير):",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        QuestionHeaderImage(
                                            imageBase64 = ans.essayImageBase64,
                                            maxHeight = 200.dp,
                                        )
                                    }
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
