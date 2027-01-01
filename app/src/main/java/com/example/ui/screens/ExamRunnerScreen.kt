package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.OutlinedFlag
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.Exam
import com.example.data.ExamQuestion
import com.example.ui.components.QuestionHeaderImage
import com.example.ui.components.encodeCompactExamImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val ARABIC_OPTION_LETTERS = listOf("أ", "ب", "ج", "د")

@Composable
fun ExamRunnerScreen(
    exam: Exam,
    isSubmitting: Boolean,
    isGradingAi: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (Map<String, Int>, Map<String, String>, Map<String, String>, Int, Boolean, Int) -> Unit,
) {
    Dialog(
        onDismissRequest = { /* Controlled by BackHandler & top bar exit button */ },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) {
        ExamRunnerFullContent(
            exam = exam,
            isSubmitting = isSubmitting,
            isGradingAi = isGradingAi,
            onDismiss = onDismiss,
            onSubmit = onSubmit,
        )
    }
}

@Composable
private fun ExamRunnerFullContent(
    exam: Exam,
    isSubmitting: Boolean,
    isGradingAi: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (Map<String, Int>, Map<String, String>, Map<String, String>, Int, Boolean, Int) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val navStripState = rememberLazyListState()

    val displayedQuestions = remember(exam.id, exam.shuffleQuestions) {
        val base = exam.questions.mapIndexed { idx, q ->
            q.id.ifBlank { "q_${idx + 1}" } to q
        }
        if (exam.shuffleQuestions) base.shuffled() else base
    }
    val optionOrderByQId = remember(exam.id, exam.shuffleOptions) {
        displayedQuestions.associate { (qId, q) ->
            val indices = q.options.indices.toList()
            qId to (if (exam.shuffleOptions && !q.isEssay && indices.size > 1) indices.shuffled() else indices)
        }
    }

    val selectedOptions = remember(exam.id) { mutableStateMapOf<String, Int>() }
    val essayTexts = remember(exam.id) { mutableStateMapOf<String, String>() }
    val essayImages = remember(exam.id) { mutableStateMapOf<String, String>() }
    val flaggedIds = remember(exam.id) { mutableStateMapOf<String, Boolean>() }

    var elapsedSec by remember(exam.id) { mutableIntStateOf(0) }
    var leaveCount by remember(exam.id) { mutableIntStateOf(0) }
    var isPickingPhoto by remember(exam.id) { mutableStateOf(false) }
    var autoAiGrade by remember(exam.id) { mutableStateOf(false) }
    var focusMode by remember(exam.id) { mutableStateOf(false) }
    var currentIndex by remember(exam.id) { mutableIntStateOf(0) }
    var confirmUnansweredCount by remember { mutableIntStateOf(0) }
    var confirmExit by remember { mutableStateOf(false) }
    var pendingEssayPhotoQId by remember(exam.id) { mutableStateOf<String?>(null) }
    var encodingEssayQId by remember(exam.id) { mutableStateOf<String?>(null) }
    var imagePickError by remember(exam.id) { mutableStateOf<String?>(null) }

    // Anti-cheat: count app leaves / switches during exam (ignoring our own Photo Picker launch)
    DisposableEffect(lifecycleOwner, exam.id) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !isPickingPhoto && !isSubmitting) {
                leaveCount += 1
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val totalLimitSec = (exam.timeLimitMinutes * 60).coerceAtLeast(60)

    val essayImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        isPickingPhoto = false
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
        onSubmit(selectedOptions.toMap(), essayTexts.toMap(), essayImages.toMap(), elapsedSec, autoAiGrade, leaveCount)
    }

    LaunchedEffect(currentIndex) {
        if (displayedQuestions.isNotEmpty()) {
            navStripState.animateScrollToItem(currentIndex.coerceIn(0, displayedQuestions.lastIndex))
        }
    }

    val remaining = (totalLimitSec - elapsedSec).coerceAtLeast(0)
    val mins = remaining / 60
    val secs = remaining % 60
    val totalQ = displayedQuestions.size.coerceAtLeast(1)
    val answeredCount = displayedQuestions.count { (qId, q) ->
        if (q.isEssay) {
            !essayTexts[qId].isNullOrBlank() || !essayImages[qId].isNullOrBlank()
        } else {
            selectedOptions.containsKey(qId)
        }
    }
    val flaggedCount = flaggedIds.values.count { it }
    val progress = (answeredCount.toFloat() / totalQ.toFloat()).coerceIn(0f, 1f)

    val handleExitRequest = {
        if (!isSubmitting) {
            if (answeredCount > 0) confirmExit = true else onDismiss()
        }
    }

    BackHandler(enabled = true) { handleExitRequest() }

    val handleSubmitClick = {
        val unanswered = displayedQuestions.size - answeredCount
        if (unanswered > 0) {
            confirmUnansweredCount = unanswered
        } else {
            onSubmit(selectedOptions.toMap(), essayTexts.toMap(), essayImages.toMap(), elapsedSec, autoAiGrade, leaveCount)
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("الخروج من الامتحان؟", fontWeight = FontWeight.Bold) },
            text = { Text("أجبت على $answeredCount من ${displayedQuestions.size} سؤال. إذا خرجت الآن فلن يتم حفظ إجاباتك.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmExit = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("خروج بدون تسليم") }
            },
            dismissButton = {
                TextButton(onClick = { confirmExit = false }) { Text("الاستمرار في الحل") }
            },
        )
    }

    if (confirmUnansweredCount > 0) {
        AlertDialog(
            onDismissRequest = { confirmUnansweredCount = 0 },
            title = { Text("تأكيد تسليم الامتحان", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "لديك $confirmUnansweredCount سؤال لم تُجب عليه بعد" +
                        (if (flaggedCount > 0) " و$flaggedCount سؤال معلّم للمراجعة" else "") +
                        ". هل تريد التسليم الآن؟",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmUnansweredCount = 0
                        onSubmit(selectedOptions.toMap(), essayTexts.toMap(), essayImages.toMap(), elapsedSec, autoAiGrade, leaveCount)
                    },
                ) { Text("تسليم الآن") }
            },
            dismissButton = {
                TextButton(onClick = { confirmUnansweredCount = 0 }) { Text("العودة للمراجعة") }
            },
        )
    }

    val timerBg by animateColorAsState(
        targetValue = when {
            remaining < 60 -> Color(0xFFDC2626)
            remaining < 180 -> Color(0xFFD97706)
            else -> Color.White.copy(alpha = 0.22f)
        },
        label = "exam_timer_bg",
    )

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF0F766E), Color(0xFF0284C7)),
                        ),
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        onClick = handleExitRequest,
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("exam_runner_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "خروج", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = exam.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${exam.subject.ifBlank { "عام" }} • ${exam.totalPoints} درجة",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = timerBg,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Filled.Timer, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text(
                                text = "%02d:%02d".format(mins, secs),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    IconButton(
                        onClick = { focusMode = !focusMode },
                        modifier = Modifier.testTag("exam_toggle_focus_mode"),
                    ) {
                        Icon(
                            imageVector = if (focusMode) Icons.Filled.ViewAgenda else Icons.Filled.ViewCarousel,
                            contentDescription = if (focusMode) "عرض كل الأسئلة" else "عرض سؤال بسؤال",
                            tint = Color.White,
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                    color = Color(0xFFFDE047),
                    trackColor = Color.White.copy(alpha = 0.25f),
                )
            }
        },
        bottomBar = {
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (exam.hasEssay && !focusMode) {
                        // AI auto-grade toggle is also shown inside scrollable content; keep bottom bar crisp & focused
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (focusMode && exam.questions.size > 1) {
                            OutlinedButton(
                                onClick = { if (currentIndex > 0) currentIndex -= 1 },
                                enabled = currentIndex > 0 && !isSubmitting,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "السابق", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("السابق", maxLines = 1)
                            }
                            if (currentIndex < exam.questions.lastIndex) {
                                Button(
                                    onClick = { currentIndex += 1 },
                                    enabled = !isSubmitting,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) {
                                    Text("التالي (${currentIndex + 2}/${exam.questions.size})", fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "التالي", modifier = Modifier.size(18.dp))
                                }
                            } else {
                                Button(
                                    enabled = !isSubmitting,
                                    onClick = handleSubmitClick,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("exam_submit_button"),
                                ) {
                                    SubmitButtonContent(isSubmitting = isSubmitting, isGradingAi = isGradingAi)
                                }
                            }
                        } else {
                            Column(modifier = Modifier.weight(0.9f)) {
                                Text(
                                    text = "$answeredCount / ${exam.questions.size} مجاب",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (flaggedCount > 0) "$flaggedCount للمراجعة" else if (focusMode) "وضع سؤال بسؤال" else "جاهز للتسليم",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (flaggedCount > 0) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(
                                enabled = !isSubmitting,
                                onClick = handleSubmitClick,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1.4f).height(48.dp).testTag("exam_submit_button"),
                            ) {
                                SubmitButtonContent(isSubmitting = isSubmitting, isGradingAi = isGradingAi)
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 780.dp),
        ) {
            // Anti-cheat warning pill when student leaves exam
            AnimatedVisibility(visible = leaveCount > 0) {
                Surface(
                    color = Color(0xFFDC2626).copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth().testTag("exam_leave_warning_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(16.dp))
                        Text(
                            text = "تنبيه نزاهة الامتحان: تم رصد خروجك من صفحة الامتحان $leaveCount مرة ويُبلّغ به المعلم عند التسليم.",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFB91C1C),
                        )
                    }
                }
            }

            // Question Navigator Strip
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    LazyRow(
                        state = navStripState,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(displayedQuestions) { idx, (qId, q) ->
                            val isAnswered = if (q.isEssay) {
                                !essayTexts[qId].isNullOrBlank() || !essayImages[qId].isNullOrBlank()
                            } else {
                                selectedOptions.containsKey(qId)
                            }
                            val isFlagged = flaggedIds[qId] == true
                            val isCurrent = currentIndex == idx
                            val bg = when {
                                isFlagged -> Color(0xFFD97706).copy(alpha = 0.2f)
                                isAnswered -> Color(0xFF059669).copy(alpha = 0.18f)
                                isCurrent -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            }
                            val borderColor = when {
                                isCurrent -> MaterialTheme.colorScheme.primary
                                isFlagged -> Color(0xFFD97706)
                                isAnswered -> Color(0xFF059669).copy(alpha = 0.5f)
                                else -> Color.Transparent
                            }
                            val txtColor = when {
                                isFlagged -> Color(0xFFB45309)
                                isAnswered -> Color(0xFF047857)
                                isCurrent -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(bg)
                                    .clickable {
                                        currentIndex = idx
                                        if (!focusMode) {
                                            val headerOffset = (if (exam.coverBase64.isNotBlank()) 1 else 0) +
                                                (if (exam.description.isNotBlank()) 1 else 0)
                                            scope.launch {
                                                listState.animateScrollToItem(idx + headerOffset)
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.Transparent,
                                    border = BorderStroke(if (isCurrent) 2.dp else 1.dp, borderColor),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (isFlagged) "${idx + 1}★" else "${idx + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = txtColor,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (focusMode && displayedQuestions.isNotEmpty()) {
                val safeIdx = currentIndex.coerceIn(0, displayedQuestions.lastIndex)
                AnimatedContent(
                    targetState = safeIdx,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    label = "exam_focus_question",
                ) { activeIdx ->
                    val (activeQId, activeQ) = displayedQuestions[activeIdx]
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item(key = "focus_$activeQId") {
                            ExamQuestionRunnerCard(
                                index = activeIdx,
                                total = displayedQuestions.size,
                                question = activeQ,
                                qId = activeQId,
                                optionOrder = optionOrderByQId[activeQId] ?: activeQ.options.indices.toList(),
                                selectedOption = selectedOptions[activeQId],
                                essayText = essayTexts[activeQId].orEmpty(),
                                essayImage = essayImages[activeQId].orEmpty(),
                                isFlagged = flaggedIds[activeQId] == true,
                                isEncodingImage = encodingEssayQId == activeQId,
                                anyEncoding = encodingEssayQId != null,
                                imagePickError = imagePickError,
                                onSelectOption = { selectedOptions[activeQId] = it },
                                onEssayChange = { essayTexts[activeQId] = it },
                                onToggleFlag = { flaggedIds[activeQId] = !(flaggedIds[activeQId] ?: false) },
                                onPickEssayPhoto = {
                                    isPickingPhoto = true
                                    pendingEssayPhotoQId = activeQId
                                    essayImagePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                onRemoveEssayPhoto = { essayImages.remove(activeQId) },
                            )
                        }
                        if (exam.hasEssay && activeIdx == displayedQuestions.lastIndex) {
                            item(key = "focus_ai_toggle") {
                                ExamAiAutoGradeToggleCard(
                                    checked = autoAiGrade,
                                    onCheckedChange = { autoAiGrade = it },
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    if (exam.coverBase64.isNotBlank()) {
                        item(key = "runner_cover") {
                            ExamCoverImageBanner(
                                coverBase64 = exam.coverBase64,
                                title = exam.title,
                                height = 148.dp,
                            )
                        }
                    }
                    if (exam.description.isNotBlank()) {
                        item(key = "runner_desc") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = exam.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }
                    itemsIndexed(displayedQuestions, key = { _, pair -> pair.first }) { idx, (qId, q) ->
                        ExamQuestionRunnerCard(
                            index = idx,
                            total = displayedQuestions.size,
                            question = q,
                            qId = qId,
                            optionOrder = optionOrderByQId[qId] ?: q.options.indices.toList(),
                            selectedOption = selectedOptions[qId],
                            essayText = essayTexts[qId].orEmpty(),
                            essayImage = essayImages[qId].orEmpty(),
                            isFlagged = flaggedIds[qId] == true,
                            isEncodingImage = encodingEssayQId == qId,
                            anyEncoding = encodingEssayQId != null,
                            imagePickError = imagePickError,
                            onSelectOption = {
                                currentIndex = idx
                                selectedOptions[qId] = it
                            },
                            onEssayChange = {
                                currentIndex = idx
                                essayTexts[qId] = it
                            },
                            onToggleFlag = { flaggedIds[qId] = !(flaggedIds[qId] ?: false) },
                            onPickEssayPhoto = {
                                isPickingPhoto = true
                                pendingEssayPhotoQId = qId
                                essayImagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            onRemoveEssayPhoto = { essayImages.remove(qId) },
                        )
                    }
                    if (exam.hasEssay) {
                        item(key = "runner_ai_toggle") {
                            ExamAiAutoGradeToggleCard(
                                checked = autoAiGrade,
                                onCheckedChange = { autoAiGrade = it },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubmitButtonContent(isSubmitting: Boolean, isGradingAi: Boolean) {
    if (isSubmitting) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (isGradingAi) "جارٍ التصحيح بالـ AI…" else "جارٍ التسليم…",
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    } else {
        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("تسليم الامتحان", fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun ExamAiAutoGradeToggleCard(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF4F46E5).copy(alpha = 0.09f),
        border = BorderStroke(1.dp, Color(0xFF4F46E5).copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF4F46E5).copy(alpha = 0.16f),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFF4F46E5), modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("تصحيح فوري للمقالي بالـ AI", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(
                    "يصحّح الإجابات المكتوبة تلقائياً بالتوازي فور التسليم.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun ExamQuestionRunnerCard(
    index: Int,
    total: Int,
    question: ExamQuestion,
    qId: String,
    optionOrder: List<Int> = question.options.indices.toList(),
    selectedOption: Int?,
    essayText: String,
    essayImage: String,
    isFlagged: Boolean,
    isEncodingImage: Boolean,
    anyEncoding: Boolean,
    imagePickError: String?,
    onSelectOption: (Int) -> Unit,
    onEssayChange: (String) -> Unit,
    onToggleFlag: () -> Unit,
    onPickEssayPhoto: () -> Unit,
    onRemoveEssayPhoto: () -> Unit,
) {
    val accent = if (question.isEssay) Color(0xFF7C3AED) else Color(0xFF0284C7)
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isFlagged) 1.5.dp else 1.dp,
            color = if (isFlagged) Color(0xFFD97706) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = "سؤال ${index + 1} من $total",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = "${question.typeEnum.labelAr} • ${question.points} د",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onToggleFlag,
                    modifier = Modifier.testTag("exam_flag_q_${index + 1}"),
                ) {
                    Icon(
                        imageVector = if (isFlagged) Icons.Filled.Flag else Icons.Filled.OutlinedFlag,
                        contentDescription = if (isFlagged) "إلغاء علامة المراجعة" else "تعليم للمراجعة",
                        tint = if (isFlagged) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = question.question,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.15f,
            )

            if (question.imageBase64.isNotBlank() || question.imageUrl.isNotBlank()) {
                QuestionHeaderImage(
                    imageBase64 = question.imageBase64,
                    imageUrl = question.imageUrl,
                    maxHeight = 220.dp,
                )
            }

            if (question.isEssay) {
                OutlinedTextField(
                    value = essayText,
                    onValueChange = onEssayChange,
                    label = { Text("اكتب إجابتك المقالية هنا…") },
                    minLines = 4,
                    maxLines = 8,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (essayImage.isNotBlank()) {
                    QuestionHeaderImage(imageBase64 = essayImage, maxHeight = 210.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            enabled = !isEncodingImage,
                            onClick = onPickEssayPhoto,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تغيير الصورة")
                        }
                        TextButton(
                            enabled = !isEncodingImage,
                            onClick = onRemoveEssayPhoto,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف صورة الإجابة", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("حذف")
                        }
                    }
                } else {
                    OutlinedButton(
                        enabled = !anyEncoding,
                        onClick = onPickEssayPhoto,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("exam_essay_upload_photo_$qId"),
                    ) {
                        if (isEncodingImage) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("جارٍ تجهيز الصورة…")
                        } else {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("إرفاق صورة الإجابة (اختياري)")
                        }
                    }
                }
                AnimatedVisibility(visible = imagePickError != null && !anyEncoding) {
                    Text(
                        text = imagePickError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    optionOrder.forEachIndexed { displayIdx, origOptIdx ->
                        val optText = question.options.getOrElse(origOptIdx) { "" }
                        val chosen = selectedOption == origOptIdx
                        val optImg = question.optionImages.getOrNull(origOptIdx).orEmpty()
                        val letter = ARABIC_OPTION_LETTERS.getOrElse(displayIdx) { "${displayIdx + 1}" }
                        val containerColor by animateColorAsState(
                            targetValue = if (chosen) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            label = "opt_bg",
                        )
                        Surface(
                            onClick = { onSelectOption(origOptIdx) },
                            shape = RoundedCornerShape(16.dp),
                            color = containerColor,
                            border = BorderStroke(
                                width = if (chosen) 2.dp else 1.dp,
                                color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = letter,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = if (chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                    Text(
                                        text = optText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (chosen) {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = "مختار",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                if (optImg.isNotBlank()) {
                                    QuestionHeaderImage(
                                        imageBase64 = optImg,
                                        maxHeight = 140.dp,
                                        modifier = Modifier.padding(start = 46.dp),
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

@Composable
fun ExamAnswerReviewScreen(
    exam: Exam,
    selectedOptions: Map<String, Int>,
    essayTexts: Map<String, String>,
    essayImages: Map<String, String> = emptyMap(),
    scoreSummary: String,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BackHandler { onDismiss() }
        var filter by remember { mutableStateOf("ALL") }

        val showAnswers = exam.showAnswersAfterSubmit
        val indexedQuestions = remember(exam, filter, selectedOptions, showAnswers) {
            exam.questions.mapIndexed { idx, q -> idx to q }.filter { (idx, q) ->
                if (!showAnswers) return@filter true
                val qId = q.id.ifBlank { "q_${idx + 1}" }
                when (filter) {
                    "CORRECT" -> !q.isEssay && selectedOptions[qId] == q.correctIndex
                    "WRONG" -> !q.isEssay && selectedOptions[qId] != q.correctIndex
                    "ESSAY" -> q.isEssay
                    else -> true
                }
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
                        .background(Brush.horizontalGradient(listOf(Color(0xFF059669), Color(0xFF0284C7))))
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "رجوع", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (showAnswers) "مراجعة الإجابات النموذجية" else "ملخص تسليم الامتحان",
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
                }
            },
            bottomBar = {
                Surface(tonalElevation = 4.dp, shadowElevation = 6.dp) {
                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("العودة للامتحانات", fontWeight = FontWeight.Bold)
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
                item(key = "review_summary") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = scoreSummary,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            if (showAnswers) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        "ALL" to "الكل (${exam.questions.size})",
                                        "CORRECT" to "الصحيحة",
                                        "WRONG" to "الخاطئة",
                                        "ESSAY" to "المقالي",
                                    ).forEach { (key, label) ->
                                        FilterChip(
                                            selected = filter == key,
                                            onClick = { filter = key },
                                            label = { Text(label) },
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFD97706).copy(alpha = 0.14f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "تم إخفاء الإجابات النموذجية من قِبل المعلم حالياً. يمكنك الاطلاع على نتيجتك المسجلة أعلاه.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFF92400E),
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(10.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (indexedQuestions.isEmpty()) {
                    item(key = "review_empty") {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            Text("لا توجد أسئلة ضمن هذا التصنيف.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    itemsIndexed(indexedQuestions, key = { _, pair -> pair.first }) { _, (idx, q) ->
                        val qId = q.id.ifBlank { "q_${idx + 1}" }
                        val chosen = selectedOptions[qId] ?: -1
                        val isRight = !q.isEssay && chosen == q.correctIndex
                        val borderColor = when {
                            !showAnswers -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            q.isEssay -> Color(0xFF7C3AED).copy(alpha = 0.35f)
                            isRight -> Color(0xFF059669).copy(alpha = 0.45f)
                            else -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                        }
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "سؤال ${idx + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (!showAnswers) MaterialTheme.colorScheme.primary else if (q.isEssay) Color(0xFF7C3AED) else if (isRight) Color(0xFF059669) else MaterialTheme.colorScheme.error,
                                    )
                                    if (showAnswers && !q.isEssay) {
                                        Icon(
                                            imageVector = if (isRight) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                                            contentDescription = null,
                                            tint = if (isRight) Color(0xFF059669) else MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Spacer(Modifier.weight(1f))
                                    Text("${q.points} د", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(q.question, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                if (q.imageBase64.isNotBlank() || q.imageUrl.isNotBlank()) {
                                    QuestionHeaderImage(imageBase64 = q.imageBase64, imageUrl = q.imageUrl, maxHeight = 160.dp)
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                if (q.isEssay) {
                                    val eImg = essayImages[qId].orEmpty()
                                    Text(
                                        text = "إجابتك: ${essayTexts[qId].orEmpty().ifBlank { if (eImg.isNotBlank()) "(إجابة مرفقة كصورة)" else "(بدون إجابة)" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    if (eImg.isNotBlank()) {
                                        QuestionHeaderImage(imageBase64 = eImg, maxHeight = 180.dp)
                                    }
                                    if (showAnswers && q.modelAnswer.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color(0xFF059669).copy(alpha = 0.1f),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = "الإجابة النموذجية: ${q.modelAnswer}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFF047857),
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(10.dp),
                                            )
                                        }
                                    }
                                } else {
                                    val chosenText = q.options.getOrNull(chosen) ?: "(لم تختر إجابة)"
                                    val rightText = q.options.getOrNull(q.correctIndex).orEmpty()
                                    val chosenImg = q.optionImages.getOrNull(chosen).orEmpty()
                                    val rightImg = q.optionImages.getOrNull(q.correctIndex).orEmpty()
                                    Text(
                                        text = "إجابتك: $chosenText",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (!showAnswers) MaterialTheme.colorScheme.onSurface else if (isRight) Color(0xFF047857) else MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (chosenImg.isNotBlank()) {
                                        QuestionHeaderImage(imageBase64 = chosenImg, maxHeight = 110.dp)
                                    }
                                    if (showAnswers && !isRight && (rightText.isNotBlank() || rightImg.isNotBlank())) {
                                        Text(
                                            text = "الإجابة الصحيحة: $rightText",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF047857),
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        if (rightImg.isNotBlank()) {
                                            QuestionHeaderImage(imageBase64 = rightImg, maxHeight = 110.dp)
                                        }
                                    }
                                    if (showAnswers && q.explanation.isNotBlank()) {
                                        Text(
                                            text = "التفسير: ${q.explanation}",
                                            style = MaterialTheme.typography.labelMedium,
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
}
