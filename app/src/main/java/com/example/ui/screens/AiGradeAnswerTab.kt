package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Grading
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BaccalaureateDefaults
import com.example.data.EssayGrade
import com.example.data.UiState
import com.example.utils.GradeHistoryEntry
import com.example.utils.GradeHistoryStore
import com.example.utils.SavedItem
import com.example.utils.SavedItemKind
import com.example.utils.SavedItemsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * «صحّح إجابتي»: الطالب بيكتب إجابته على سؤال مقالي، والذكاء الاصطناعي بيصحّحها
 * ويقول له النقط اللي فاتته والإجابة النموذجية.
 *
 * ده أهم من أسئلة الاختيار من متعدد في البكالوريا: الامتحان بيقيس الكتابة، والطالب
 * اللي بيذاكر لوحده مكنش عنده طريقة يعرف إجابته هتجيب كام. التصحيح بيستخدم
 * gradeEssayAnswer اللي موجود أصلاً في AiRepository.
 *
 * آخر التصحيحات بتتسجل على الجهاز (GradeHistoryStore) عشان يشوف مستواه بيتحسن،
 * وأي تصحيح ينفع يتحفظ في «محفوظاتي» كملاحظة للمراجعة.
 */
@Suppress("DEPRECATION")
@Composable
fun AiGradeAnswerTab(
    initialSubject: String,
    gradeState: UiState<EssayGrade>?,
    onGrade: (
        question: String,
        keyPoints: List<String>,
        modelAnswer: String,
        studentAnswer: String,
    ) -> Unit,
    onNotify: (String) -> Unit,
    onSaveToVault: ((title: String, body: String, subject: String) -> Unit)? = null,
    onSpeak: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var subject by remember(initialSubject) { mutableStateOf(initialSubject) }
    var question by remember { mutableStateOf("") }
    var keyPointsText by remember { mutableStateOf("") }
    var modelAnswer by remember { mutableStateOf("") }
    var studentAnswer by remember { mutableStateOf("") }

    // سجل التصحيحات: بيتقرأ من الجهاز، وبيتسجل تلقائيًا كل مرة التصحيح يرجع بنتيجة.
    var history by remember { mutableStateOf<List<GradeHistoryEntry>>(emptyList()) }
    LaunchedEffect(Unit) {
        history = withContext(Dispatchers.IO) { GradeHistoryStore.load(context) }
    }
    LaunchedEffect(gradeState) {
        val success = gradeState as? UiState.Success ?: return@LaunchedEffect
        val grade = success.data
        history = withContext(Dispatchers.IO) {
            GradeHistoryStore.add(
                context = context,
                question = question.trim(),
                score = grade.score,
                maxScore = grade.maxScore,
                verdict = grade.verdict,
            )
        }
    }

    val isLoading = gradeState is UiState.Loading
    val canGrade = studentAnswer.trim().length >= 10 && question.trim().isNotEmpty() && !isLoading

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Grading, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "صحّح إجابتي",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = "اكتب السؤال وإجابتك زي ما هتكتبها في الامتحان، وهنقولك الدرجة والنقط اللي فاتتك.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BaccalaureateDefaults.subjects) { subj ->
                            FilterChip(
                                selected = subject == subj,
                                onClick = { subject = subj },
                                label = { Text(subj) },
                            )
                        }
                    }
                    Text(
                        text = "نماذج سريعة للتجربة:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val samples = listOf(
                            Triple(
                                "تعليل فيزياء",
                                "فيزياء",
                                "علل: تزداد المقاومة الكهربائية لسلك فلزي بزيادة درجة حرارته؟",
                            ),
                            Triple(
                                "مقارنة أحياء",
                                "أحياء",
                                "قارن بين الانقسام الميتوزي والانقسام الميوزي من حيث عدد الخلايا الناتجة وعدد الكروموسومات.",
                            ),
                            Triple(
                                "تفسير تاريخي",
                                "تاريخ",
                                "بم تفسر: قيام ثورة 1919 في مصر وأهم نتائجها؟",
                            ),
                        )
                        items(samples) { (chipLabel, sampleSubj, sampleQ) ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    subject = sampleSubj
                                    question = sampleQ
                                },
                                label = { Text(chipLabel) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it },
                        label = { Text("السؤال") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = studentAnswer,
                        onValueChange = { studentAnswer = it },
                        label = { Text("إجابتك") },
                        minLines = 4,
                        maxLines = 10,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("grade_answer_input"),
                    )
                    OutlinedTextField(
                        value = keyPointsText,
                        onValueChange = { keyPointsText = it },
                        label = { Text("النقط المهمة اللي المفروض تتقال (اختياري، افصل بفاصلة)") },
                        minLines = 1,
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = modelAnswer,
                        onValueChange = { modelAnswer = it },
                        label = { Text("الإجابة النموذجية (اختياري)") },
                        minLines = 1,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            val points = keyPointsText
                                .split(',', '،', '\n')
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                            onGrade(question.trim(), points, modelAnswer.trim(), studentAnswer.trim())
                        },
                        enabled = canGrade,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("grade_answer_button"),
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("بنصحّح إجابتك...")
                        } else {
                            Text("صحّح إجابتي", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        when (gradeState) {
            is UiState.Error -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = gradeState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }

            is UiState.Success -> {
                val grade = gradeState.data
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (grade.passed) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer
                                    },
                                    modifier = Modifier.size(64.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${grade.score}/${grade.maxScore}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (grade.passed) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onErrorContainer
                                            },
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    val pct = if (grade.maxScore > 0) {
                                        ((grade.score.toFloat() / grade.maxScore.toFloat()) * 100f).toInt().coerceIn(0, 100)
                                    } else 0
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = if (grade.passed) "إجابة موفّقة" else "محتاجة مراجعة",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (grade.passed) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            } else {
                                                MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                                            },
                                        ) {
                                            Text(
                                                text = "$pct%",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (grade.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    if (grade.maxScore > 0) {
                                        LinearProgressIndicator(
                                            progress = { (grade.score.toFloat() / grade.maxScore.toFloat()).coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth().height(6.dp),
                                            color = if (grade.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        )
                                    }
                                    if (grade.verdict.isNotBlank()) {
                                        Text(
                                            text = grade.verdict,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            if (grade.missing.isNotEmpty()) {
                                Text(
                                    text = "نقط فاتتك:",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                grade.missing.forEach { point ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = point,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            if (grade.modelAnswer.isNotBlank()) {
                                Text(
                                    text = "الإجابة النموذجية:",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = grade.modelAnswer,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            val fullReport = remember(grade, question, studentAnswer) {
                                buildString {
                                    appendLine("السؤال: ${question.trim()}")
                                    appendLine()
                                    appendLine("إجابتي: ${studentAnswer.trim()}")
                                    appendLine()
                                    appendLine("الدرجة: ${grade.score}/${grade.maxScore}")
                                    if (grade.verdict.isNotBlank()) appendLine(grade.verdict)
                                    if (grade.missing.isNotEmpty()) {
                                        appendLine("نقط فاتتني:")
                                        grade.missing.forEach { appendLine("- $it") }
                                    }
                                    if (grade.modelAnswer.isNotBlank()) {
                                        appendLine()
                                        appendLine("الإجابة النموذجية: ${grade.modelAnswer}")
                                    }
                                }.trim()
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val title = "تصحيح: " + question.trim().take(40).ifBlank { subject }
                                        if (onSaveToVault != null) {
                                            onSaveToVault(title, fullReport, subject)
                                        } else {
                                            scope.launch {
                                                val saved = withContext(Dispatchers.IO) {
                                                    runCatching {
                                                        val existing = SavedItemsStore.load(context)
                                                        val item = SavedItem(
                                                            id = SavedItemsStore.newId(),
                                                            kind = SavedItemKind.TEXT,
                                                            title = title,
                                                            body = fullReport,
                                                            createdAt = System.currentTimeMillis(),
                                                        )
                                                        SavedItemsStore.save(context, listOf(item) + existing)
                                                        true
                                                    }.getOrDefault(false)
                                                }
                                                onNotify(
                                                    if (saved) "اتحفظ التصحيح في محفوظاتي." else "مش قادرين نحفظ التصحيح.",
                                                )
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("grade_save_vault_button"),
                                ) {
                                    Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("احفظ في محفوظاتي", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(fullReport))
                                        onNotify("تم نسخ تقرير التصحيح")
                                    },
                                    modifier = Modifier.testTag("grade_copy_button"),
                                ) {
                                    Icon(
                                        Icons.Filled.ContentCopy,
                                        contentDescription = "نسخ التصحيح",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (onSpeak != null) {
                                    IconButton(
                                        onClick = { onSpeak(fullReport) },
                                        modifier = Modifier.testTag("grade_speak_button"),
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "قراءة التصحيح صوتياً",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        studentAnswer = ""
                                        question = ""
                                        keyPointsText = ""
                                        modelAnswer = ""
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text("جديد")
                                }
                            }
                        }
                    }
                }
            }

            else -> Unit
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "آخر تصحيحاتك",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        if (history.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) { GradeHistoryStore.clear(context) }
                                        history = emptyList()
                                    }
                                },
                            ) {
                                Text("امسح")
                            }
                        }
                    }
                    if (history.isEmpty()) {
                        Text(
                            text = "لسه مفيش تصحيحات. أول إجابة تصححها هتظهر هنا، وتقدر تشوف مستواك بيتحسن مع الوقت.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        history.take(8).forEach { entry ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (entry.score * 2 >= entry.maxScore) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer
                                    },
                                ) {
                                    Text(
                                        text = "${entry.score}/${entry.maxScore}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.question.ifBlank { "سؤال" },
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = formatHistoryDate(entry.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatHistoryDate(ms: Long): String {
    if (ms <= 0L) return ""
    return runCatching {
        SimpleDateFormat("d MMM - h:mm a", Locale("ar", "EG")).format(Date(ms))
    }.getOrDefault("")
}
