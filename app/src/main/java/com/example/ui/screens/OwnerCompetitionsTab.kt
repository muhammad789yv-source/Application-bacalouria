package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BaccalaureateDefaults
import com.example.data.Competition
import com.example.data.CompetitionEntry
import com.example.data.CompetitionQuestion
import com.example.data.QuizDifficulty
import com.example.data.QuizQuestion
import com.example.data.UiState
import com.example.ui.components.QuestionHeaderImage
import com.example.ui.components.QuestionImagePickerField
import com.example.ui.theme.PriorityLow
import com.example.ui.theme.PriorityLowBg

@Composable
fun OwnerCompetitionsTab(
    competitionsState: UiState<List<Competition>>,
    selectedCompetitionId: String?,
    questionsState: UiState<List<CompetitionQuestion>>,
    leaderboardState: UiState<List<CompetitionEntry>>,
    isGeneratingAi: Boolean,
    onSelectCompetition: (String?) -> Unit,
    onCreateCompetition: (title: String, subject: String, description: String, track: String, timeLimitMinutes: Long) -> Unit,
    onToggleCompetitionActive: (String, Boolean) -> Unit,
    onDeleteCompetition: (String) -> Unit,
    onAddQuestion: (
        competitionId: String,
        question: String,
        options: List<String>,
        correctIndex: Int,
        explanation: String,
        points: Long,
        orderIndex: Long,
        imageBase64: String,
        imageUrl: String,
    ) -> Unit,
    onUploadQuestionsBatch: (
        competitionId: String,
        questions: List<QuizQuestion>,
        pointsPerQuestion: Long,
        startOrderIndex: Long,
    ) -> Unit,
    onGenerateAiQuestions: (
        competitionId: String,
        subject: String,
        topic: String,
        count: Int,
        difficulty: QuizDifficulty,
        pointsPerQuestion: Long,
        startOrderIndex: Long,
    ) -> Unit,
    onDeleteQuestion: (competitionId: String, questionId: String) -> Unit,
    onResetStudentEntry: (competitionId: String, userId: String) -> Unit,
    onNotify: (String) -> Unit = {},
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var uploadMode by remember { mutableIntStateOf(0) } // 0=Manual, 1=Bulk paste, 2=AI

    val competitions = (competitionsState as? UiState.Success)?.data.orEmpty()
    val activeCompetition = competitions.firstOrNull { it.id == selectedCompetitionId } ?: competitions.firstOrNull()
    val questions = (questionsState as? UiState.Success)?.data.orEmpty()
    val leaderboard = (leaderboardState as? UiState.Success)?.data.orEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("إدارة المسابقات وبنك الأسئلة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("ارفع الأسئلة يدوياً أو بلصق جماعي أو بالذكاء الاصطناعي", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
                onClick = { showCreateDialog = true },
                modifier = Modifier.height(48.dp).testTag("owner_create_competition_button"),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("مسابقة")
            }
        }

        when (competitionsState) {
            UiState.Loading -> Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
            is UiState.Error -> Text(competitionsState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            is UiState.Success -> if (competitions.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Text("لا توجد مسابقات بعد — أنشئ أول مسابقة للطلاب!", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(competitions, key = { it.id }) { comp ->
                        val isSelected = activeCompetition?.id == comp.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectCompetition(comp.id) },
                            label = { Text("${comp.title} (${comp.questionCount})", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
        }

        if (activeCompetition != null) {
            // Selected competition controls
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(activeCompetition.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${activeCompetition.subject} • ${activeCompetition.track} • ${activeCompetition.timeLimitMinutes} دقيقة • ${questions.size} سؤال", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { onToggleCompetitionActive(activeCompetition.id, !activeCompetition.active) }) {
                            Icon(
                                imageVector = if (activeCompetition.active) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = if (activeCompetition.active) "إخفاء المسابقة" else "تفعيل المسابقة",
                                tint = if (activeCompetition.active) PriorityLow else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onDeleteCompetition(activeCompetition.id) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف المسابقة", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // Question Upload Mode Switcher
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = uploadMode == 0,
                        onClick = { uploadMode = 0 },
                        leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("سؤال يدوي") },
                    )
                }
                item {
                    FilterChip(
                        selected = uploadMode == 1,
                        onClick = { uploadMode = 1 },
                        leadingIcon = { Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("رفع جماعي بالنص") },
                    )
                }
                item {
                    FilterChip(
                        selected = uploadMode == 2,
                        onClick = { uploadMode = 2 },
                        leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("توليد ذكي AI") },
                    )
                }
            }

            when (uploadMode) {
                0 -> ManualQuestionForm(
                    onUpload = { q, opts, correctIdx, exp, pts, imgB64 ->
                        onAddQuestion(activeCompetition.id, q, opts, correctIdx, exp, pts, questions.size.toLong(), imgB64, "")
                    },
                    onError = onNotify,
                )
                1 -> BulkQuestionPasteForm(
                    onUploadBatch = { parsed, pts ->
                        onUploadQuestionsBatch(activeCompetition.id, parsed, pts, questions.size.toLong())
                    },
                )
                else -> AiQuestionGeneratorForm(
                    defaultSubject = activeCompetition.subject,
                    isGenerating = isGeneratingAi,
                    onGenerate = { subj, topic, count, diff, pts ->
                        onGenerateAiQuestions(activeCompetition.id, subj, topic, count, diff, pts, questions.size.toLong())
                    },
                )
            }

            HorizontalDivider()

            // Existing questions list
            Text("الأسئلة المرفوعة (${questions.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (questions.isEmpty()) {
                Text("لا توجد أسئلة مرفوعة لهذه المسابقة بعد.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                questions.forEachIndexed { idx, q ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (q.hasHeaderImage) {
                                    QuestionHeaderImage(
                                        imageBase64 = q.imageBase64,
                                        imageUrl = q.imageUrl,
                                        maxHeight = 110.dp,
                                    )
                                }
                                Text("س${idx + 1}: ${q.question}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                val correctText = q.options.getOrNull(q.correctIndex.toInt()).orEmpty()
                                Text("الإجابة الصحيحة: $correctText (${q.points} نقطة)", style = MaterialTheme.typography.labelSmall, color = PriorityLow)
                            }
                            IconButton(onClick = { onDeleteQuestion(activeCompetition.id, q.id) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف السؤال", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Leaderboard moderation
            if (leaderboard.isNotEmpty()) {
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Leaderboard, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                    Text("المشاركون والمتصدرون (${leaderboard.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                leaderboard.forEachIndexed { idx, entry ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (idx == 0) PriorityLowBg.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${idx + 1}. ${entry.displayName}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("${entry.score}/${entry.totalQuestions} • ${entry.pointsEarned} ن", style = MaterialTheme.typography.labelSmall)
                            IconButton(onClick = { onResetStudentEntry(activeCompetition.id, entry.userId) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "إعادة المحاولة للطالب", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateCompetitionDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { title, subj, desc, track, mins ->
                onCreateCompetition(title, subj, desc, track, mins)
                showCreateDialog = false
            },
        )
    }
}

@Composable
private fun ManualQuestionForm(
    onUpload: (question: String, options: List<String>, correctIndex: Int, explanation: String, points: Long, imageBase64: String) -> Unit,
    onError: (String) -> Unit = {},
) {
    var question by remember { mutableStateOf("") }
    var imageBase64 by remember { mutableStateOf("") }
    var opt1 by remember { mutableStateOf("") }
    var opt2 by remember { mutableStateOf("") }
    var opt3 by remember { mutableStateOf("") }
    var opt4 by remember { mutableStateOf("") }
    var correctIdx by remember { mutableIntStateOf(0) }
    var explanation by remember { mutableStateOf("") }
    var pointsText by remember { mutableStateOf("10") }

    val canSave = question.trim().length >= 3 &&
        listOf(opt1, opt2, opt3, opt4).all { it.isNotBlank() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        QuestionImagePickerField(
            imageBase64 = imageBase64,
            onDarkBackground = false,
            onImagePicked = { b64 -> imageBase64 = b64 },
            onRemoveImage = { imageBase64 = "" },
            onError = onError,
        )
        OutlinedTextField(
            value = question,
            onValueChange = { if (it.length <= 800) question = it },
            label = { Text("نص السؤال *") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("owner_question_input"),
            shape = RoundedCornerShape(14.dp),
        )
        listOf(
            0 to ("الخيار الأول *" to opt1),
            1 to ("الخيار الثاني *" to opt2),
            2 to ("الخيار الثالث *" to opt3),
            3 to ("الخيار الرابع *" to opt4),
        ).forEach { (idx, pair) ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                RadioButton(selected = correctIdx == idx, onClick = { correctIdx = idx })
                OutlinedTextField(
                    value = pair.second,
                    onValueChange = { v ->
                        when (idx) {
                            0 -> opt1 = v
                            1 -> opt2 = v
                            2 -> opt3 = v
                            else -> opt4 = v
                        }
                    },
                    label = { Text(pair.first + if (correctIdx == idx) " (الصحيح ✓)" else "") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = explanation,
                onValueChange = { explanation = it },
                label = { Text("شرح الإجابة (اختياري)") },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
            )
            OutlinedTextField(
                value = pointsText,
                onValueChange = { pointsText = it.filter(Char::isDigit).take(3) },
                label = { Text("النقاط") },
                singleLine = true,
                modifier = Modifier.width(86.dp),
                shape = RoundedCornerShape(12.dp),
            )
        }
        Button(
            onClick = {
                onUpload(
                    question,
                    listOf(opt1, opt2, opt3, opt4),
                    correctIdx,
                    explanation,
                    pointsText.toLongOrNull()?.coerceIn(1L, 100L) ?: 10L,
                    imageBase64,
                )
                question = ""
                imageBase64 = ""
                opt1 = ""
                opt2 = ""
                opt3 = ""
                opt4 = ""
                explanation = ""
                correctIdx = 0
            },
            enabled = canSave,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("owner_upload_question_button"),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text("رفع السؤال للمسابقة")
        }
    }
}

@Composable
private fun BulkQuestionPasteForm(
    onUploadBatch: (List<QuizQuestion>, Long) -> Unit,
) {
    var rawText by remember { mutableStateOf("") }
    var pointsText by remember { mutableStateOf("10") }

    val parsedQuestions = remember(rawText) {
        rawText.lines().mapNotNull { line ->
            val parts = line.split("|").map { it.trim() }
            if (parts.size < 6) return@mapNotNull null
            val q = parts[0]
            val opts = parts.subList(1, 5)
            val ansNum = parts[5].toIntOrNull()?.minus(1) ?: return@mapNotNull null
            val exp = parts.getOrNull(6).orEmpty()
            if (q.length < 3 || opts.any { it.isBlank() } || ansNum !in 0..3) null
            else QuizQuestion(question = q, options = opts, correctIndex = ansNum, explanation = exp)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "الصق كل سؤال في سطر بهذا الشكل:\nالسؤال | خيار1 | خيار2 | خيار3 | خيار4 | رقم الصحيح(1-4) | شرح اختياري",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = rawText,
            onValueChange = { rawText = it },
            placeholder = { Text("ما وحدة قياس المقاومة؟ | الأوم | الفولت | الأمبير | الوات | 1 | تقاس بالأوم") },
            minLines = 4,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = pointsText,
                onValueChange = { pointsText = it.filter(Char::isDigit).take(3) },
                label = { Text("نقاط/سؤال") },
                singleLine = true,
                modifier = Modifier.width(104.dp),
                shape = RoundedCornerShape(12.dp),
            )
            Button(
                onClick = {
                    onUploadBatch(parsedQuestions, pointsText.toLongOrNull()?.coerceIn(1L, 100L) ?: 10L)
                    rawText = ""
                },
                enabled = parsedQuestions.isNotEmpty(),
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("رفع (${parsedQuestions.size}) سؤال")
            }
        }
    }
}

@Composable
private fun AiQuestionGeneratorForm(
    defaultSubject: String,
    isGenerating: Boolean,
    onGenerate: (subject: String, topic: String, count: Int, difficulty: QuizDifficulty, points: Long) -> Unit,
) {
    var topic by remember { mutableStateOf("") }
    var count by remember { mutableIntStateOf(5) }
    var difficulty by remember { mutableStateOf(QuizDifficulty.EXAM) }
    var pointsText by remember { mutableStateOf("10") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            label = { Text("موضوع الأسئلة (مثال: قانون أوم وكيرشوف)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf(4, 5, 6, 8)) { c ->
                FilterChip(selected = count == c, onClick = { count = c }, label = { Text("$c أسئلة") })
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(QuizDifficulty.entries) { d ->
                FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d.labelAr) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = pointsText,
                onValueChange = { pointsText = it.filter(Char::isDigit).take(3) },
                label = { Text("نقاط/سؤال") },
                singleLine = true,
                modifier = Modifier.width(104.dp),
                shape = RoundedCornerShape(12.dp),
            )
            Button(
                onClick = { onGenerate(defaultSubject, topic, count, difficulty, pointsText.toLongOrNull()?.coerceIn(1L, 100L) ?: 10L) },
                enabled = !isGenerating && topic.isNotBlank(),
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("جاري التوليد...")
                } else {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("توليد ورفع للمسابقة")
                }
            }
        }
    }
}

@Composable
private fun CreateCompetitionDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, subject: String, description: String, track: String, timeLimitMinutes: Long) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf(BaccalaureateDefaults.subjects.first()) }
    var track by remember { mutableStateOf("الكل") }
    var description by remember { mutableStateOf("") }
    var timeText by remember { mutableStateOf("10") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إنشاء مسابقة جديدة للطلاب", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("عنوان المسابقة *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_competition_title_input"),
                    shape = RoundedCornerShape(14.dp),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BaccalaureateDefaults.subjects) { subj ->
                        FilterChip(selected = subject == subj, onClick = { subject = subj }, label = { Text(subj) })
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 500) description = it },
                    label = { Text("وصف المسابقة / القواعد") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = timeText,
                    onValueChange = { timeText = it.filter(Char::isDigit).take(3) },
                    label = { Text("المدة بالدقائق") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(title, subject, description, track, timeText.toLongOrNull()?.coerceIn(1L, 180L) ?: 10L)
                },
                enabled = title.trim().length >= 3,
                modifier = Modifier.testTag("confirm_create_competition_button"),
            ) {
                Text("إنشاء المسابقة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}
