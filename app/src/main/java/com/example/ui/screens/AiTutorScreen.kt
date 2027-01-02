package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Grading
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AiConversation
import com.example.data.AiStudyMode
import com.example.data.AiWebsiteTaskMode
import com.example.data.BaccalaureateDefaults
import com.example.data.ChatMessage
import com.example.data.EssayGrade
import com.example.data.Flashcard
import com.example.data.QuizDifficulty
import com.example.data.QuizQuestion
import com.example.data.UiState
import androidx.compose.foundation.text.selection.SelectionContainer
import com.example.ui.components.MarkdownText
import com.example.ui.components.cleanAiTextForCopyOrSpeech
import com.example.ui.theme.PriorityHigh
import com.example.ui.theme.PriorityHighBg
import com.example.ui.theme.PriorityLow
import com.example.ui.theme.PriorityLowBg
import com.example.utils.ArabicSpeechHelper
import com.example.utils.decodeScaledBitmap

@Composable
fun AiTutorScreen(
    messages: List<ChatMessage>,
    isChatLoading: Boolean,
    chatError: String?,
    studyMode: AiStudyMode,
    fastMode: Boolean = true,
    conversationsState: UiState<List<AiConversation>> = UiState.Success(emptyList()),
    activeConversationId: String? = null,
    isHistoryLoading: Boolean = false,
    quizState: UiState<List<QuizQuestion>>?,
    flashcardsState: UiState<List<Flashcard>>?,
    summaryState: UiState<String>?,
    gradeState: UiState<EssayGrade>? = null,
    prefilledSubject: String?,
    prefilledTopic: String?,
    prefilledChatPrompt: String? = null,
    onConsumePrefilledChatPrompt: () -> Unit = {},
    aiEnabled: Boolean,
    onSelectStudyMode: (AiStudyMode) -> Unit,
    onToggleFastMode: (Boolean) -> Unit = {},
    onSendMessage: (String, Bitmap?) -> Unit,
    onCancelStreaming: () -> Unit = {},
    onRetryLastMessage: () -> Unit = {},
    onNewChat: () -> Unit,
    onLoadConversation: (AiConversation) -> Unit = {},
    onTogglePinConversation: (AiConversation) -> Unit = {},
    onRenameConversation: (String, String) -> Unit = { _, _ -> },
    onDeleteConversation: (String) -> Unit = {},
    onRetryHistory: () -> Unit = {},
    onGenerateQuiz: (subject: String, topic: String, count: Int, difficulty: QuizDifficulty) -> Unit,
    onGenerateFlashcards: (subject: String, topic: String, count: Int) -> Unit,
    onSummarizeLesson: (subject: String, title: String, notes: String) -> Unit,
    onGradeAnswer: (question: String, keyPoints: List<String>, modelAnswer: String, studentAnswer: String) -> Unit =
        { _, _, _, _ -> },
    onAddWeakLessonToBacklog: (subject: String, topic: String) -> Unit,
    onNotify: (String) -> Unit,
    onSaveToVault: (title: String, body: String, subject: String) -> Unit = { _, _, _ -> },
    onOpenVault: () -> Unit = {},
    websiteAiMessages: List<ChatMessage> = emptyList(),
    isWebsiteAiLoading: Boolean = false,
    websiteAiError: String? = null,
    websiteAiTaskMode: AiWebsiteTaskMode = AiWebsiteTaskMode.SOLVE_PROBLEM,
    onSelectWebsiteTaskMode: (AiWebsiteTaskMode) -> Unit = {},
    onSendWebsiteAiHelp: (
        userPrompt: String,
        pageTextSnippet: String?,
        detectedQuestions: List<String>,
        screenshots: List<Bitmap>,
        siteHost: String,
        mode: AiWebsiteTaskMode,
        detectedLanguage: String?,
        formMapJson: String?,
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onRetryWebsiteAiHelp: () -> Unit = {},
    onCancelWebsiteAiStreaming: () -> Unit = {},
    onResetWebsiteAiChat: () -> Unit = {},
) {
    val context = LocalContext.current
    val speechHelper = remember(context) { ArabicSpeechHelper(context) }
    DisposableEffect(speechHelper) {
        onDispose { speechHelper.release() }
    }

    var selectedTab by remember {
        mutableIntStateOf(
            when {
                !aiEnabled -> 5
                !prefilledChatPrompt.isNullOrBlank() -> 0
                !prefilledTopic.isNullOrBlank() -> 3
                else -> 0
            },
        )
    }
    var queuedWebsiteUrl by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(prefilledChatPrompt) {
        if (!prefilledChatPrompt.isNullOrBlank()) {
            selectedTab = 0
        }
    }
    var showHistoryDialog by remember { mutableStateOf(false) }
    val savedCount = (conversationsState as? UiState.Success)?.data?.size ?: 0
    val openInMyWebsite: (String) -> Unit = { rawUrl ->
        val normalized = AiWebsiteUrlHelper.normalizeWebsiteUrl(rawUrl)
        if (normalized != null) {
            queuedWebsiteUrl = normalized
            selectedTab = 5
            onNotify("جاري فتح الرابط في «موقعي» بدون تخزين...")
        } else {
            onNotify("الرابط غير صالح أو غير آمن للفتح داخل المعاينة.")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
    ) {
        // Sleek Modern Indigo Gradient AI Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            com.example.ui.theme.HeroGradientStart,
                            com.example.ui.theme.HeroGradientMid,
                            com.example.ui.theme.HeroGradientEnd,
                        ),
                    ),
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.18f),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "المعلم الذكي AI",
                            tint = Color(0xFF5EEAD4),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "المعلم الذكي المطوّر",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (fastMode) "وضع سريع ⚡ • ردود فورية • بطاقات • اختبار • تصحيح" else "تفكير عميق 🧠 • شرح مفصل • بطاقات • اختبار • تصحيح",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenVault,
                        modifier = Modifier.testTag("ai_open_vault_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bookmark,
                            contentDescription = "فتح محفوظاتي",
                            tint = Color(0xFFFDE68A),
                        )
                    }
                    if (selectedTab == 0) {
                        IconButton(
                            onClick = { showHistoryDialog = true },
                            modifier = Modifier.testTag("ai_history_button"),
                        ) {
                            Box {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = "سجل المحادثات المحفوظة",
                                    tint = Color.White,
                                )
                                if (savedCount > 0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFF0D9488),
                                        modifier = Modifier.align(Alignment.TopEnd),
                                    ) {
                                        Text(
                                            text = if (savedCount > 99) "99+" else "$savedCount",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                            }
                        }
                        IconButton(
                            onClick = {
                                onNewChat()
                                onNotify("محادثة جديدة — السابقة محفوظة في السجل")
                            },
                            modifier = Modifier.testTag("ai_new_chat_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddComment,
                                contentDescription = "بدء محادثة جديدة",
                                tint = Color.White,
                            )
                        }
                    }
                }
            }
        }

        // Modern Segmented Pill Tabs
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            val tabScrollState = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(tabScrollState)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val aiTabs = listOf(
                    Triple(0, "الدردشة", Icons.Filled.AutoAwesome),
                    Triple(1, "بطاقات", Icons.Filled.Style),
                    Triple(2, "اختبار", Icons.Filled.Quiz),
                    Triple(3, "ملخص", Icons.Filled.Summarize),
                    Triple(4, "صحّح", Icons.Filled.Grading),
                    Triple(5, "موقعي", Icons.Filled.Language),
                )
                aiTabs.forEach { (idx, label, icon) ->
                    val active = selectedTab == idx
                    Surface(
                        onClick = { selectedTab = idx },
                        shape = RoundedCornerShape(14.dp),
                        color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                        modifier = Modifier
                            .widthIn(min = 66.dp)
                            .height(48.dp)
                            .testTag("ai_tab_$idx"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        if (!aiEnabled && selectedTab != 5) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Card(shape = RoundedCornerShape(20.dp)) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(36.dp),
                        )
                        Text("هذا القسم متوقف مؤقتاً", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "يمكنك استخدام قسم «موقعي» المتاح للجميع في أي وقت لفتح المواقع البرمجية والمنصات وحل الفصول.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(onClick = { selectedTab = 5 }, modifier = Modifier.height(48.dp)) {
                            Text("افتح «موقعي» الآن")
                        }
                    }
                }
            }
        } else when (selectedTab) {
            0 -> AiChatTab(
                messages = messages,
                isLoading = isChatLoading,
                isHistoryLoading = isHistoryLoading,
                error = chatError,
                studyMode = studyMode,
                fastMode = fastMode,
                prefilledPrompt = prefilledChatPrompt,
                onConsumePrefilledPrompt = onConsumePrefilledChatPrompt,
                onSelectStudyMode = onSelectStudyMode,
                onToggleFastMode = onToggleFastMode,
                onSend = onSendMessage,
                onOpenWebsiteUrl = openInMyWebsite,
                onOpenWebsiteTab = { selectedTab = 5 },
                onCancelStreaming = onCancelStreaming,
                onRetry = onRetryLastMessage,
                onSpeak = {
                    speechHelper.speak(it)
                    onNotify("جاري قراءة الرد صوتياً...")
                },
                onCopied = { onNotify("تم نسخ الرد") },
                onSaveReply = { cleanText ->
                    val derivedTitle = cleanText.lineSequence()
                        .map { it.trim() }
                        .firstOrNull { it.isNotBlank() }
                        ?.take(55)
                        ?: "رد المعلم الذكي"
                    onSaveToVault(derivedTitle, cleanText, prefilledSubject ?: "عام")
                },
            )
            1 -> AiFlashcardsTab(
                initialSubject = prefilledSubject ?: BaccalaureateDefaults.subjects.first(),
                initialTopic = prefilledTopic.orEmpty(),
                flashcardsState = flashcardsState,
                onGenerate = onGenerateFlashcards,
            )
            2 -> AiQuizTab(
                initialSubject = prefilledSubject ?: BaccalaureateDefaults.subjects.first(),
                initialTopic = prefilledTopic.orEmpty(),
                quizState = quizState,
                onGenerate = onGenerateQuiz,
                onAddWeakLesson = onAddWeakLessonToBacklog,
            )
            3 -> AiSummaryTab(
                initialSubject = prefilledSubject ?: BaccalaureateDefaults.subjects.first(),
                initialTitle = prefilledTopic.orEmpty(),
                summaryState = summaryState,
                onSummarize = onSummarizeLesson,
                onSpeak = {
                    speechHelper.speak(it)
                    onNotify("جاري قراءة الملخص صوتياً...")
                },
                onCopied = { onNotify("تم نسخ الملخص الذهبي") },
                onSaveToVault = onSaveToVault,
            )
            4 -> AiGradeAnswerTab(
                initialSubject = prefilledSubject ?: BaccalaureateDefaults.subjects.first(),
                gradeState = gradeState,
                onGrade = onGradeAnswer,
                onNotify = onNotify,
                onSaveToVault = onSaveToVault,
                onSpeak = {
                    speechHelper.speak(it)
                    onNotify("جاري قراءة تقرير التصحيح صوتياً...")
                },
            )
            else -> AiWebsiteTab(
                initialUrl = queuedWebsiteUrl,
                onConsumeInitialUrl = { queuedWebsiteUrl = null },
                solverMessages = websiteAiMessages,
                isSolverLoading = isWebsiteAiLoading,
                solverError = websiteAiError,
                taskMode = websiteAiTaskMode,
                onSelectTaskMode = onSelectWebsiteTaskMode,
                fastMode = fastMode,
                onToggleFastMode = onToggleFastMode,
                onSendSolverHelp = onSendWebsiteAiHelp,
                onRetrySolverHelp = onRetryWebsiteAiHelp,
                onCancelSolverStreaming = onCancelWebsiteAiStreaming,
                onResetSolverChat = onResetWebsiteAiChat,
                onSpeak = {
                    speechHelper.speak(it)
                    onNotify("جاري قراءة الحل صوتياً...")
                },
                onSaveToVault = onSaveToVault,
                onNotify = onNotify,
            )
        }
    }

    if (showHistoryDialog) {
        AiHistoryDialog(
            conversationsState = conversationsState,
            activeConversationId = activeConversationId,
            onDismiss = { showHistoryDialog = false },
            onNewConversation = onNewChat,
            onSelectConversation = onLoadConversation,
            onTogglePin = onTogglePinConversation,
            onRename = onRenameConversation,
            onDelete = onDeleteConversation,
            onRetry = onRetryHistory,
        )
    }
}

@Suppress("DEPRECATION")
@Composable
private fun AiChatTab(
    messages: List<ChatMessage>,
    isLoading: Boolean,
    isHistoryLoading: Boolean,
    error: String?,
    studyMode: AiStudyMode,
    fastMode: Boolean,
    prefilledPrompt: String? = null,
    onConsumePrefilledPrompt: () -> Unit = {},
    onSelectStudyMode: (AiStudyMode) -> Unit,
    onToggleFastMode: (Boolean) -> Unit,
    onSend: (String, Bitmap?) -> Unit,
    onOpenWebsiteUrl: (String) -> Unit = {},
    onOpenWebsiteTab: () -> Unit = {},
    onCancelStreaming: () -> Unit,
    onRetry: () -> Unit,
    onSpeak: (String) -> Unit,
    onCopied: () -> Unit,
    onSaveReply: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var input by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(prefilledPrompt) {
        if (!prefilledPrompt.isNullOrBlank()) {
            input = prefilledPrompt
            onConsumePrefilledPrompt()
        }
    }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            // 1280 توازن ممتاز بين وضوح النص وسرعة الرفع والتحليل.
            attachedBitmap = decodeScaledBitmap(context, uri, maxDimension = 1280)
        }
    }

    // كاميرا: بيصوّر السؤال على طول من غير ما يخرج من التطبيق، ومحتاج FileProvider بس.
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = cameraUri
        if (success && uri != null) {
            attachedBitmap = decodeScaledBitmap(context, uri, maxDimension = 1280)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }
    LaunchedEffect(messages.lastOrNull()?.text?.length) {
        val last = messages.lastOrNull()
        if (last != null && last.isStreaming && last.text.isNotEmpty()) {
            listState.scrollToItem(messages.lastIndex)
        }
    }

    val quickPrompts = remember {
        listOf(
            "اعمل لي خطة إنقاذ يومية لتصفية 5 دروس متراكمة",
            "اشرح لي قوانين كيرشوف بأسلوب مبسط مع مثال",
            "لخّص أهم تركات امتحان التفاضل والتكامل",
            "اعمل لي 5 أسئلة اختيار من متعدد صعبة على الدرس الحالي",
            "جهز لي بطاقات مراجعة سريعة (سؤال وجواب)",
            "حل المسألة خطوة بخطوة ووضّح فكرة كل خطوة",
        )
    }
    val followUpPrompts = remember {
        listOf(
            "لخّص الرد في 5 نقاط",
            "اعطني 3 أسئلة امتحان عليه",
            "حوّله لسؤال مقالي وإجابة نموذجية",
            "اشرحه بأسلوب الامتحان الوزاري",
            "بسطه بمثال من الحياة",
            "حوّله لبطاقات مراجعة سريعة",
        )
    }
    val lastMsg = messages.lastOrNull()
    val showFollowUps = !isLoading && lastMsg != null && !lastMsg.isUser && !lastMsg.isStreaming && lastMsg.text.isNotBlank() && messages.size > 2

    Column(modifier = Modifier.fillMaxSize()) {
        // Speed Mode + Study Mode Selector Strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                FilterChip(
                    selected = fastMode,
                    onClick = { onToggleFastMode(!fastMode) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (fastMode) Icons.Filled.Bolt else Icons.Filled.Psychology,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = {
                        Text(
                            text = if (fastMode) "سريع ⚡" else "عميق 🧠",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    modifier = Modifier.testTag("ai_speed_mode_chip"),
                )
            }
            items(AiStudyMode.entries) { mode ->
                FilterChip(
                    selected = studyMode == mode,
                    onClick = { onSelectStudyMode(mode) },
                    label = { Text(mode.labelAr, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        if (isHistoryLoading) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                Text("جاري استرجاع المحادثة المحفوظة...", style = MaterialTheme.typography.labelSmall)
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(messages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start,
                ) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 20.dp,
                            topEnd = 20.dp,
                            bottomStart = if (msg.isUser) 20.dp else 6.dp,
                            bottomEnd = if (msg.isUser) 6.dp else 20.dp,
                        ),
                        color = if (msg.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = if (msg.isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
                        shadowElevation = if (msg.isUser) 2.dp else 1.dp,
                        modifier = Modifier.widthIn(max = 326.dp),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp)) {
                            if (!msg.isUser) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(bottom = 6.dp),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        modifier = Modifier.size(20.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.AutoAwesome,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(12.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = "المعلم الذكي",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (msg.isStreaming && msg.text.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.tertiaryContainer,
                                        ) {
                                            Text(
                                                text = "يكتب…",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            if (msg.hasImage) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(bottom = 4.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.Image,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "صورة مرفقة للتحليل",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.9f),
                                    )
                                }
                            }
                            if (msg.isStreaming && msg.text.isBlank()) {
                                var elapsedSec by remember(msg.id) { mutableIntStateOf(0) }
                                LaunchedEffect(msg.id) {
                                    while (true) {
                                        kotlinx.coroutines.delay(1000)
                                        elapsedSec += 1
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.2.dp)
                                    Text(
                                        text = if (elapsedSec == 0) {
                                            if (fastMode) "يجهّز رداً سريعاً…" else "يحلل سؤالك بعمق…"
                                        } else {
                                            if (fastMode) "يجهّز الرد… (${elapsedSec}ث)" else "يحلل بعمق… (${elapsedSec}ث)"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else if (msg.isUser) {
                                SelectionContainer {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                }
                            } else {
                                SelectionContainer {
                                    MarkdownText(
                                        text = msg.text,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }

                            val detectedUrl = remember(msg.text) {
                                AiWebsiteUrlHelper.extractFirstUrl(msg.text)
                            }
                            if (detectedUrl != null) {
                                Spacer(Modifier.height(6.dp))
                                Surface(
                                    onClick = { onOpenWebsiteUrl(detectedUrl) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (msg.isUser) {
                                        Color.White.copy(alpha = 0.2f)
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
                                    },
                                    modifier = Modifier.testTag("ai_open_link_in_my_site_chip"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.OpenInNew,
                                            contentDescription = null,
                                            tint = if (msg.isUser) Color.White else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "فتح في «موقعي» (${AiWebsiteUrlHelper.extractHostLabel(detectedUrl)})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (msg.isUser) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }

                            if (!msg.isUser && !msg.isStreaming && msg.text.isNotBlank()) {
                                Row(
                                    modifier = Modifier.padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(cleanAiTextForCopyOrSpeech(msg.text)))
                                            onCopied()
                                        },
                                    ) {
                                        Icon(
                                            Icons.Filled.ContentCopy,
                                            contentDescription = "نسخ الرد",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(onClick = { onSpeak(cleanAiTextForCopyOrSpeech(msg.text)) }) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "قراءة صوتية",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { onSaveReply(cleanAiTextForCopyOrSpeech(msg.text)) },
                                        modifier = Modifier.testTag("ai_save_reply_to_vault"),
                                    ) {
                                        Icon(
                                            Icons.Filled.BookmarkAdd,
                                            contentDescription = "حفظ في محفوظاتي",
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (error != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(
                                onClick = onRetry,
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("إعادة", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        if (messages.size <= 2) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .clickable { onOpenWebsiteUrl(QUREO_PLATFORM_URL) }
                            .testTag("ai_quick_open_qureo"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "منصة كيريو (برمجة)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .clickable { onOpenWebsiteUrl(SPRIX_FINANCIAL_URL) }
                            .testTag("ai_quick_open_sprix"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "سبركس (الثقافة المالية)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .clickable { onOpenWebsiteTab() }
                            .testTag("ai_quick_open_my_website"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "افتح موقعي الشخصي بدون تخزين",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }
                items(quickPrompts) { prompt ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                        modifier = Modifier.clickable { onSend(prompt, null) },
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        )
                    }
                }
            }
        } else if (showFollowUps) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(followUpPrompts) { prompt ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)),
                        modifier = Modifier.clickable { onSend(prompt, null) },
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }

        // Attached photo preview
        attachedBitmap?.let { bmp ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "صورة السؤال المرفقة",
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop,
                        )
                        Text(
                            text = "تم إرفاق صورة المسألة — اضغط إرسال لحلها",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    IconButton(onClick = { attachedBitmap = null }) {
                        Icon(Icons.Filled.Close, contentDescription = "إزالة الصورة")
                    }
                }
            }
        }

        // Elevated Floating Composer Dock with Zero-Permission Photo Picker
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    modifier = Modifier.testTag("ai_attach_photo_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddPhotoAlternate,
                        contentDescription = "إرفاق صورة سؤال أو مسألة",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(
                    onClick = {
                        val uri = runCatching { createQuestionPhotoUri(context) }.getOrNull()
                        if (uri != null) {
                            cameraUri = uri
                            cameraLauncher.launch(uri)
                        }
                    },
                    modifier = Modifier.testTag("ai_camera_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoCamera,
                        contentDescription = "صوّر السؤال بالكاميرا",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_chat_input"),
                    placeholder = { Text("اكتب سؤالك أو صوّر مسألة...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    maxLines = 3,
                    shape = RoundedCornerShape(22.dp),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                    ),
                )
                if (isLoading) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .size(48.dp)
                            .clickable { onCancelStreaming() }
                            .testTag("ai_stop_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = "إيقاف الرد",
                                tint = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = if (input.isNotBlank() || attachedBitmap != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(enabled = input.isNotBlank() || attachedBitmap != null) {
                                val toSend = input
                                val bmp = attachedBitmap
                                input = ""
                                attachedBitmap = null
                                if (bmp == null && AiWebsiteUrlHelper.isExplicitOpenLinkCommand(toSend)) {
                                    val url = AiWebsiteUrlHelper.extractFirstUrl(toSend)
                                    if (url != null) {
                                        onOpenWebsiteUrl(url)
                                        return@clickable
                                    }
                                }
                                onSend(toSend, bmp)
                            }
                            .testTag("ai_send_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "إرسال الرسالة",
                                tint = if (input.isNotBlank() || attachedBitmap != null) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiQuizTab(
    initialSubject: String,
    initialTopic: String,
    quizState: UiState<List<QuizQuestion>>?,
    onGenerate: (String, String, Int, QuizDifficulty) -> Unit,
    onAddWeakLesson: (String, String) -> Unit,
) {
    var subject by remember(initialSubject) { mutableStateOf(initialSubject) }
    var topic by remember(initialTopic) { mutableStateOf(initialTopic) }
    var difficulty by remember { mutableStateOf(QuizDifficulty.MEDIUM) }
    var questionCount by remember { mutableIntStateOf(4) }
    val selectedAnswers = remember(quizState) { mutableStateMapOf<Int, Int>() }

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
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("اختبر نفسك بمستوى امتحان البكالوريا", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BaccalaureateDefaults.subjects) { subj ->
                            FilterChip(selected = subject == subj, onClick = { subject = subj }, label = { Text(subj) })
                        }
                    }
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("عنوان الدرس أو الوحدة") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    )
                    Text("مستوى الصعوبة", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuizDifficulty.entries.forEach { d ->
                            FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d.labelAr) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("العدد:", style = MaterialTheme.typography.labelLarge)
                        listOf(4, 6, 8).forEach { c ->
                            FilterChip(selected = questionCount == c, onClick = { questionCount = c }, label = { Text("$c أسئلة") })
                        }
                    }
                    Button(
                        onClick = { onGenerate(subject, topic, questionCount, difficulty) },
                        enabled = quizState !is UiState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_quiz_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (quizState is UiState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("جاري إعداد الأسئلة...")
                        } else {
                            Text("توليد اختبار تفاعلي ($questionCount أسئلة)")
                        }
                    }
                }
            }
        }

        when (quizState) {
            is UiState.Error -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(quizState.message, color = MaterialTheme.colorScheme.onErrorContainer)
                            if (topic.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { onGenerate(subject, topic, questionCount, difficulty) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("retry_quiz_button"),
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("إعادة المحاولة")
                                }
                            }
                        }
                    }
                }
            }
            is UiState.Success -> {
                val score = quizState.data.indices.count { i -> selectedAnswers[i] == quizState.data[i].correctIndex }
                if (selectedAnswers.size == quizState.data.size) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = "نتيجتك: $score من ${quizState.data.size}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                if (score < quizState.data.size && topic.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { onAddWeakLesson(subject, topic) },
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                    ) {
                                        Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("إضافة «$topic» للمتراكم للمراجعة")
                                    }
                                }
                            }
                        }
                    }
                }
                items(quizState.data.indices.toList()) { qIdx ->
                    val q = quizState.data[qIdx]
                    val chosen = selectedAnswers[qIdx]
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("س${qIdx + 1}: ${q.question}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            q.options.forEachIndexed { oIdx, option ->
                                val isChosen = chosen == oIdx
                                val isCorrect = oIdx == q.correctIndex
                                val bg = when {
                                    chosen == null -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    isCorrect -> PriorityLowBg
                                    isChosen && !isCorrect -> PriorityHighBg
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                }
                                val fg = when {
                                    chosen == null -> MaterialTheme.colorScheme.onSurface
                                    isCorrect -> PriorityLow
                                    isChosen && !isCorrect -> PriorityHigh
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = bg,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = chosen == null) { selectedAnswers[qIdx] = oIdx },
                                ) {
                                    Text(
                                        text = option,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = fg,
                                        fontWeight = if (isChosen || (chosen != null && isCorrect)) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    )
                                }
                            }
                            if (chosen != null && q.explanation.isNotBlank()) {
                                Text("الشرح: ${q.explanation}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun AiSummaryTab(
    initialSubject: String,
    initialTitle: String,
    summaryState: UiState<String>?,
    onSummarize: (String, String, String) -> Unit,
    onSpeak: (String) -> Unit,
    onCopied: () -> Unit,
    onSaveToVault: (title: String, body: String, subject: String) -> Unit = { _, _, _ -> },
) {
    val clipboard = LocalClipboardManager.current
    var subject by remember(initialSubject) { mutableStateOf(initialSubject) }
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var notes by remember { mutableStateOf("") }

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
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("الورقة الذهبية وملخص الدرس", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BaccalaureateDefaults.subjects) { subj ->
                            FilterChip(selected = subject == subj, onClick = { subject = subj }, label = { Text(subj) })
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("اسم الدرس *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("أضف فقرة أو نقاط من الدرس (اختياري)") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    )
                    Button(
                        onClick = { onSummarize(subject, title, notes) },
                        enabled = summaryState !is UiState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("summarize_lesson_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (summaryState is UiState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("جاري إعداد الورقة الذهبية...")
                        } else {
                            Text("توليد الملخص والورقة الذهبية")
                        }
                    }
                }
            }
        }

        when (summaryState) {
            is UiState.Error -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(summaryState.message, color = MaterialTheme.colorScheme.onErrorContainer)
                            if (title.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { onSummarize(subject, title, notes) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("retry_summary_button"),
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("إعادة المحاولة")
                                }
                            }
                        }
                    }
                }
            }
            is UiState.Success -> {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "الورقة الذهبية: $title",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                Row {
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(cleanAiTextForCopyOrSpeech(summaryState.data)))
                                            onCopied()
                                        },
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ الملخص")
                                    }
                                    IconButton(onClick = { onSpeak(cleanAiTextForCopyOrSpeech(summaryState.data)) }) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "قراءة صوتية", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(
                                        onClick = {
                                            val clean = cleanAiTextForCopyOrSpeech(summaryState.data)
                                            onSaveToVault(
                                                "ملخص: ${title.ifBlank { subject }}",
                                                clean,
                                                subject,
                                            )
                                        },
                                        modifier = Modifier.testTag("ai_save_summary_to_vault"),
                                    ) {
                                        Icon(
                                            Icons.Filled.BookmarkAdd,
                                            contentDescription = "حفظ الملخص في محفوظاتي",
                                            tint = MaterialTheme.colorScheme.tertiary,
                                        )
                                    }
                                }
                            }
                            SelectionContainer {
                                MarkdownText(
                                    text = summaryState.data,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
    }
}


/**
 * ملف مؤقت في الكاش للصورة اللي بتتصور بالكاميرا.
 * الـ FileProvider في المانيفست بيغطي الكاش كله، فمش محتاجين صلاحية كاميرا ولا مسار زيادة.
 */
private fun createQuestionPhotoUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File(dir, "question_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
