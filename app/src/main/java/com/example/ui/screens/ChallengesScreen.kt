package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BaccalaureateDefaults
import com.example.data.BookSource
import com.example.data.Challenge
import com.example.data.ChallengeQuestion
import com.example.data.EssayGrade
import com.example.data.QuizDifficulty
import com.example.data.UiState
import kotlinx.coroutines.delay

/** ثواني كل سؤال. */
private const val SECONDS_PER_QUESTION = 30

/** السؤال المقالي محتاج وقت أكتر من الاختيار من متعدد. */
private const val ESSAY_SECONDS = 180

/** بعد ما الوقت يخلص، بنسيب الإجابة الصح ظاهرة لحظة قبل ما ننقل لوحدنا للسؤال اللي بعده. */
private const val TIMEOUT_PAUSE_MS = 1_600L

/**
 * تحديات الطلبة: طالب يكتب اسمه واسم صاحبه، الذكاء الاصطناعي يكتب الأسئلة،
 * يجاوب، وبعدين يبعت الكود لصاحبه يدخل بيه ويجاوب نفس الأسئلة.
 */
@Composable
fun ChallengesScreen(
    challengesState: UiState<List<Challenge>>,
    currentUserId: String,
    displayName: String,
    isAdmin: Boolean,
    isGenerating: Boolean,
    isSubmitting: Boolean,
    lastError: String?,
    onClearError: () -> Unit,
    onGenerateQuestions: (
        subject: String,
        topic: String,
        count: Int,
        difficulty: QuizDifficulty,
        onReady: (List<ChallengeQuestion>) -> Unit,
    ) -> Unit,
    onPublishChallenge: (
        subject: String,
        topic: String,
        challengerName: String,
        opponentName: String,
        visibility: String,
        timeLimitMinutes: Long,
        questions: List<ChallengeQuestion>,
        score: Long,
        points: Long,
        seconds: Long,
        onPublished: (String) -> Unit,
    ) -> Unit,
    onAcceptChallenge: (
        challenge: Challenge,
        score: Long,
        points: Long,
        seconds: Long,
        onFinished: (Boolean) -> Unit,
    ) -> Unit,
    onSaveDraft: (
        subject: String,
        topic: String,
        challengerName: String,
        opponentName: String,
        visibility: String,
        timeLimitMinutes: Long,
        pointsPerQuestion: Long,
        questions: List<ChallengeQuestion>,
        onSaved: (String) -> Unit,
    ) -> Unit,
    onFinishDraft: (
        challengeId: String,
        score: Long,
        points: Long,
        seconds: Long,
        visibility: String,
        onFinished: (String) -> Unit,
    ) -> Unit,
    onJoinByCode: (String, (Challenge) -> Unit) -> Unit,
    onDeleteChallenge: (String) -> Unit,
    onGenerateBookQuestions: (
        book: BookSource,
        count: Int,
        difficulty: QuizDifficulty,
        onReady: (List<ChallengeQuestion>) -> Unit,
    ) -> Unit,
    onGenerateBookQuestionsFromDescription: (
        book: BookSource,
        count: Int,
        difficulty: QuizDifficulty,
        onReady: (List<ChallengeQuestion>) -> Unit,
    ) -> Unit,
    onGradeEssay: (
        question: ChallengeQuestion,
        answer: String,
        onGraded: (EssayGrade) -> Unit,
    ) -> Unit,
    pendingBookQuiz: BookSource?,
    onConsumePendingBookQuiz: () -> Unit,
    generationProgress: Pair<Int, Int>?,
    onNotify: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val allChallenges = (challengesState as? UiState.Success)?.data.orEmpty()

    // نسخ كود الدعوة من غير ما يحتاج يفتح شيت المشاركة.
    fun copyInviteCode(code: String) {
        runCatching {
            val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
            clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("invite-code", code))
        }
        onNotify("تم نسخ الكود: $code")
    }

    fun shareChallenge(challenge: Challenge) {
        val text = "تحدي على متراكم البكالوريا بين ${challenge.createdByName} و" +
            "${challenge.opponentName.ifBlank { "صاحبك" }}.\n" +
            "الموضوع: ${challenge.topic.ifBlank { challenge.subject }}\n" +
            "كود الدعوة: ${challenge.id}\n" +
            "افتح التطبيق → المسابقات → تحديات الطلبة → الصق الكود في «عندك كود دعوة؟»."
        runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(send, "ابعت الكود لصاحبك"))
        }.onFailure { onNotify("تعذر فتح المشاركة.") }
    }

    var mode by remember { mutableStateOf("list") }
    var subject by remember { mutableStateOf(BaccalaureateDefaults.subjects.first()) }
    var topic by remember { mutableStateOf("") }
    var questionCount by remember { mutableStateOf(5) }
    var difficulty by remember { mutableStateOf(QuizDifficulty.MEDIUM) }
    var myName by remember(displayName) { mutableStateOf(displayName) }
    var friendName by remember { mutableStateOf("") }
    var friendOnly by remember { mutableStateOf(false) }
    var inviteCode by remember { mutableStateOf("") }
    var playQuestions by remember { mutableStateOf<List<ChallengeQuestion>>(emptyList()) }
    var playTarget by remember { mutableStateOf<Challenge?>(null) }
    var lastResult by remember { mutableStateOf<ChallengeResult?>(null) }
    var publishedCode by remember { mutableStateOf<String?>(null) }
    var draftId by remember { mutableStateOf<String?>(null) }
    // امتحان فردي من كتاب بوتي: مفيش نشر ولا تحدي مع صاحب، والأسئلة المقالية بتتصحح بالذكاء الاصطناعي.
    var soloBookQuiz by remember { mutableStateOf(false) }
    // العدد اللي الطالب اختاره، عشان البديل الاحتياطي يستخدمه لو قراءة الصفحات فشلت.
    var bookQuizCount by remember { mutableStateOf(0) }

    fun backToList() {
        mode = "list"
        playQuestions = emptyList()
        playTarget = null
        lastResult = null
        publishedCode = null
        draftId = null
        // امتحان الكتاب فردي؛ بنرجّع الوضع الطبيعي عشان التحدي اللي بعده مع صاحب ينشر عادي.
        soloBookQuiz = false
        // بنسيب رسالة الخطأ ظاهرة، عشان لو الكتابة اترفضت يشوف السبب حتى بعد ما يرجع للقايمة.
    }

    BackHandler(enabled = true) {
        if (mode == "list") onClose() else backToList()
    }

    // الطالب جاي من كتاب في بوتي: بنسأله ٢٠ ولا ٤٠ سؤال قبل ما نولّد.
    if (pendingBookQuiz != null) {
        val book = pendingBookQuiz
        val finishWith: (List<ChallengeQuestion>) -> Unit = { questions ->
            playQuestions = questions
            playTarget = null
            mode = "play"
            onConsumePendingBookQuiz()
        }
        val startQuiz: (Int) -> Unit = { count ->
            soloBookQuiz = true
            bookQuizCount = count
            subject = book.category.ifBlank { subject }
            topic = book.title
            onGenerateBookQuestions(book, count, difficulty, finishWith)
        }
        val startFromDescription: () -> Unit = {
            soloBookQuiz = true
            onGenerateBookQuestionsFromDescription(
                book,
                if (bookQuizCount > 0) bookQuizCount else 20,
                difficulty,
                finishWith,
            )
        }
        AlertDialog(
            onDismissRequest = { if (!isGenerating) onConsumePendingBookQuiz() },
            title = { Text("امتحنّي في الكتاب") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "الأسئلة بتتولّد من صفحات الكتاب نفسه: بنقرا صفحات موزّعة على الكتاب " +
                            "ونبعت صورها للذكاء الاصطناعي، وكل سؤال بيقول جه من صفحة كام. " +
                            "المجموعة مخلوطة: اختيار من متعدد وأسئلة مقالية بتتصحّح بالذكاء الاصطناعي، " +
                            "فالامتحان ده فردي مش تحدي مع صاحبك.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (isGenerating) {
                        val progress = generationProgress
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text(
                                text = if (progress != null) {
                                    "بنجهّز ${progress.first} من ${progress.second} سؤال…"
                                } else {
                                    "بنجهّز الأسئلة…"
                                },
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                    if (!isGenerating && lastError != null) {
                        OutlinedButton(
                            onClick = startFromDescription,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("جرّب من وصف الكتاب بدل الصفحات", fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "ده أضعف: الأسئلة هتتبنى على وصف الكتاب مش على نص صفحاته.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(enabled = !isGenerating, onClick = { startQuiz(20) }) { Text("٢٠ سؤال") }
                    TextButton(enabled = !isGenerating, onClick = { startQuiz(40) }) { Text("٤٠ سؤال") }
                }
            },
            dismissButton = {
                TextButton(enabled = !isGenerating, onClick = { onConsumePendingBookQuiz() }) { Text("إلغاء") }
            },
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            ChallengesHeader(
                subtitle = when (mode) {
                    "create" -> "اكتب اسمك واسم صاحبك، والذكاء الاصطناعي هيكتب الأسئلة"
                    "manual" -> "اكتب الأسئلة بنفسك، من غير ذكاء اصطناعي"
                    "play" -> if (soloBookQuiz) {
                        "امتحان فردي من كتاب — المقالي بيتصحّح بالذكاء الاصطناعي"
                    } else {
                        "كل سؤال ليه ٣٠ ثانية"
                    }
                    "done" -> "النتيجة"
                    else -> "تحدَّ صاحبك في نفس الأسئلة، والنقاط تحدد الفائز"
                },
                onClose = { if (mode == "list") onClose() else backToList() },
                showCreate = mode == "list",
                onCreate = { mode = "create" },
            )

            if (lastError != null && mode != "done") {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = lastError,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onClearError) {
                            Icon(Icons.Filled.Close, contentDescription = "إغلاق التنبيه", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            when (mode) {
                "create" -> CreateChallengeForm(
                    subject = subject,
                    onSubjectChange = { subject = it },
                    topic = topic,
                    onTopicChange = { topic = it },
                    questionCount = questionCount,
                    onQuestionCountChange = { questionCount = it },
                    difficulty = difficulty,
                    onDifficultyChange = { difficulty = it },
                    myName = myName,
                    onMyNameChange = { myName = it },
                    friendName = friendName,
                    onFriendNameChange = { friendName = it },
                    friendOnly = friendOnly,
                    onFriendOnlyChange = { friendOnly = it },
                    isGenerating = isGenerating,
                    onManualEntry = { mode = "manual" },
                    onGenerate = {
                        onGenerateQuestions(subject, topic, questionCount, difficulty) { questions ->
                            playQuestions = questions
                            playTarget = null
                            mode = "play"
                            // بنحفظ مسودة فوراً، عشان لو التطبيق قفل في النص الأسئلة تفضل موجودة.
                            onSaveDraft(
                                subject,
                                topic,
                                myName,
                                friendName,
                                if (friendOnly) "FRIEND" else "PUBLIC",
                                10L,
                                10L,
                                questions,
                            ) { id -> draftId = id }
                        }
                    },
                )

                "manual" -> ManualQuestionsEditor(
                    onCancel = { mode = "create" },
                    onDone = { manualQuestions ->
                        playQuestions = manualQuestions
                        playTarget = null
                        mode = "play"
                        onSaveDraft(
                            subject,
                            topic,
                            myName,
                            friendName,
                            if (friendOnly) "FRIEND" else "PUBLIC",
                            10L,
                            10L,
                            manualQuestions,
                        ) { id -> draftId = id }
                    },
                )

                "play" -> ChallengeQuiz(
                    questions = playQuestions,
                    isSubmitting = isSubmitting,
                    soloMode = soloBookQuiz,
                    onGradeEssay = onGradeEssay,
                    onCancel = { backToList() },
                    onFinished = { score, points, seconds ->
                        val target = playTarget
                        val draft = draftId
                        val publishAs = if (friendOnly) "FRIEND" else "PUBLIC"
                        fun finishPublished(newId: String) {
                            draftId = null
                            publishedCode = newId
                            lastResult = ChallengeResult(score, points, playQuestions.size.toLong(), seconds, null)
                            mode = "done"
                        }
                        if (soloBookQuiz) {
                            // امتحان فردي من كتاب: مفيش مسودة ولا نشر ولا كود دعوة.
                            draftId = null
                            lastResult = ChallengeResult(
                                score = score,
                                points = points,
                                total = playQuestions.size.toLong(),
                                seconds = seconds,
                                won = null,
                                solo = true,
                            )
                            mode = "done"
                        } else when {
                            // بنكمل مسودة (سواء اللي اتفتحت من القايمة أو اللي اتحفظت دلوقتي)
                            target != null && target.createdBy == currentUserId -> {
                                onFinishDraft(target.id, score, points, seconds, publishAs) { newId -> finishPublished(newId) }
                            }
                            target != null -> {
                                onAcceptChallenge(target, score, points, seconds) { won ->
                                    lastResult = ChallengeResult(score, points, playQuestions.size.toLong(), seconds, won)
                                    mode = "done"
                                }
                            }
                            draft != null -> {
                                onFinishDraft(draft, score, points, seconds, publishAs) { newId -> finishPublished(newId) }
                            }
                            else -> {
                                onPublishChallenge(
                                    subject,
                                    topic,
                                    myName,
                                    friendName,
                                    publishAs,
                                    10L,
                                    playQuestions,
                                    score,
                                    points,
                                    seconds,
                                ) { newId -> finishPublished(newId) }
                            }
                        }
                    },
                )

                "done" -> ResultView(
                    result = lastResult,
                    shareText = publishedCode?.let { code ->
                        "تحدي على متراكم البكالوريا بين $myName و${friendName.ifBlank { "صاحبك" }}.\n" +
                            "الموضوع: ${topic.ifBlank { subject }}\n" +
                            "كود الدعوة: $code\n" +
                            "افتح التطبيق → المسابقات → تحديات الطلبة → الصق الكود في «عندك كود دعوة؟»."
                    },
                    onShare = { text ->
                        try {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(Intent.createChooser(send, "ابعت الكود لصاحبك"))
                        } catch (_: Exception) {
                            onNotify("تعذر فتح المشاركة.")
                        }
                    },
                    onDone = { backToList() },
                )

                else -> ChallengesList(
                    challengesState = challengesState,
                    challenges = allChallenges,
                    currentUserId = currentUserId,
                    isAdmin = isAdmin,
                    isSubmitting = isSubmitting,
                    inviteCode = inviteCode,
                    onInviteCodeChange = { inviteCode = it },
                    onJoinByCode = {
                        onJoinByCode(inviteCode) { challenge ->
                            inviteCode = ""
                            playTarget = challenge
                            playQuestions = challenge.questions
                            mode = "play"
                        }
                    },
                    onCreate = { mode = "create" },
                    onPlay = { challenge ->
                        if (challenge.questions.isEmpty()) {
                            onNotify("التحدي ده مافيهوش أسئلة، جرّب تحدّي تاني.")
                        } else {
                            playTarget = challenge
                            playQuestions = challenge.questions
                            mode = "play"
                        }
                    },
                    onDelete = onDeleteChallenge,
                    onCopyCode = { copyInviteCode(it) },
                    onShareCode = { shareChallenge(it) },
                )
            }
        }
    }
}

private data class ChallengeResult(
    val score: Long,
    val points: Long,
    val total: Long,
    val seconds: Long,
    val won: Boolean?,
    /** امتحان فردي من كتاب بوتي: مفيش كود دعوة ولا نشر. */
    val solo: Boolean = false,
)

@Composable
private fun ChallengesHeader(
    subtitle: String,
    onClose: () -> Unit,
    showCreate: Boolean,
    onCreate: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF0B1B3A), Color(0xFF17316E)),
                ),
            )
            .padding(horizontal = 16.dp, vertical = 18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF1E3A8A)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = Color(0xFFFFD166),
                        modifier = Modifier.size(30.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "المسابقات والتحديات",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "إغلاق", tint = Color.White)
                }
            }

            if (showCreate) {
                Button(
                    onClick = onCreate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2F6BFF),
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("اعمل تحدّي جديد", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun subjectPastel(subject: String): Color = when {
    subject.contains("رياض") -> Color(0xFFE6F0FF)
    subject.contains("فيزياء") -> Color(0xFFFFF1E6)
    subject.contains("كيم") -> Color(0xFFEAF7EE)
    subject.contains("أحياء") || subject.contains("احياء") -> Color(0xFFEAF7EE)
    subject.contains("عرب") -> Color(0xFFFFF6DA)
    subject.contains("إنجليز") || subject.contains("انجل") -> Color(0xFFF1E9FF)
    subject.contains("تاريخ") -> Color(0xFFFFE9EC)
    else -> Color(0xFFEFF2FA)
}

private fun subjectIcon(subject: String): ImageVector = when {
    subject.contains("عرب") || subject.contains("إنجليز") || subject.contains("انجل") ->
        Icons.Filled.LibraryBooks
    subject.contains("تاريخ") -> Icons.Filled.Flag
    else -> Icons.Filled.EmojiEvents
}

@Composable
private fun ChallengeStatusPill(challenge: Challenge, isMine: Boolean) {
    val label = when {
        challenge.status == "DRAFT" -> "مسودة"
        challenge.status == "FINISHED" -> "انتهى التحدي"
        isMine -> "بانتظار مشاركتك"
        else -> "متاح الآن"
    }
    val background = when {
        challenge.status == "DRAFT" -> Color(0xFFFFF1CC)
        challenge.status == "FINISHED" -> Color(0xFFE4F0FF)
        isMine -> Color(0xFFFFEFE0)
        else -> Color(0xFFDFF5E6)
    }
    val foreground = when {
        challenge.status == "DRAFT" -> Color(0xFF8A5A00)
        challenge.status == "FINISHED" -> Color(0xFF1D4ED8)
        isMine -> Color(0xFF9A4A00)
        else -> Color(0xFF137547)
    }
    Surface(shape = RoundedCornerShape(50), color = background) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = foreground,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun ChallengeCard(
    challenge: Challenge,
    isMine: Boolean,
    isSubmitting: Boolean,
    onPlay: () -> Unit,
    canDelete: Boolean,
    onDelete: () -> Unit,
    onCopyCode: () -> Unit,
    onShareCode: () -> Unit,
) {
    val opponentLabel = challenge.opponentName.ifBlank { "مستني طالب يقبل" }
    val title = "${challenge.createdByName} × $opponentLabel"
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ChallengeStatusPill(challenge = challenge, isMine = isMine)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "+${challenge.challengerPoints + challenge.opponentPoints} نقطة",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${challenge.subject} • ${challenge.questionCount} سؤال • ${challenge.pointsPerQuestion} نقطة للسؤال",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(subjectPastel(challenge.subject)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = subjectIcon(challenge.subject),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }

            when {
                challenge.status == "FINISHED" -> {
                    val winnerText = when {
                        challenge.winnerId.isBlank() -> "تعادل"
                        challenge.winnerId == challenge.createdBy -> "كسب ${challenge.createdByName}"
                        else -> "كسب ${challenge.opponentName}"
                    }
                    Text(
                        text = "${challenge.challengerPoints} : ${challenge.opponentPoints} — $winnerText",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                challenge.status == "DRAFT" -> Text(
                    text = "الأسئلة محفوظة في مسودة، كمّل التحدي عشان ياخد كود ويتبعت لصاحبك.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )

                isMine -> Text(
                    text = "مستني صاحبك يدخل بالكود",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )

                else -> Unit
            }

            if (isMine) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "كود الدعوة",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = challenge.id,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onCopyCode,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("انسخ الكود", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = onShareCode,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("شارك", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when {
                    isMine && challenge.status == "DRAFT" -> Button(
                        onClick = onPlay,
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("كمّل التحدي", fontWeight = FontWeight.Bold)
                    }

                    !isMine && challenge.status == "OPEN" -> Button(
                        onClick = onPlay,
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(if (isSubmitting) "بيتحسب…" else "اقبل التحدي والعب", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                if (canDelete) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "حذف التحدي",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChallengesList(
    challengesState: UiState<List<Challenge>>,
    challenges: List<Challenge>,
    currentUserId: String,
    isAdmin: Boolean,
    isSubmitting: Boolean,
    inviteCode: String,
    onInviteCodeChange: (String) -> Unit,
    onJoinByCode: () -> Unit,
    onCreate: () -> Unit,
    onPlay: (Challenge) -> Unit,
    onDelete: (String) -> Unit,
    onCopyCode: (String) -> Unit,
    onShareCode: (Challenge) -> Unit,
) {
    var subjectFilter by remember { mutableStateOf("الكل") }
    val subjectOptions = remember(challenges) {
        listOf("الكل") + challenges
            .map { it.subject }
            .filter { it.isNotBlank() }
            .distinct()
            .take(8)
    }
    val openForMe = remember(challenges, currentUserId, subjectFilter) {
        challenges.filter {
            it.status == "OPEN" && it.createdBy != currentUserId &&
                (subjectFilter == "الكل" || it.subject == subjectFilter)
        }
    }
    val mine = remember(challenges, currentUserId, subjectFilter) {
        challenges.filter {
            (it.createdBy == currentUserId || it.opponentId == currentUserId) &&
                (subjectFilter == "الكل" || it.subject == subjectFilter)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(subjectOptions) { option ->
                    FilterChip(
                        selected = subjectFilter == option,
                        onClick = { subjectFilter = option },
                        label = { Text(option) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "لديك كود دعوة؟",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    OutlinedTextField(
                        value = inviteCode,
                        onValueChange = { if (it.length <= 120) onInviteCodeChange(it) },
                        placeholder = { Text("أدخل كود الدعوة هنا") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    )
                    Button(
                        onClick = onJoinByCode,
                        enabled = !isSubmitting && inviteCode.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(
                            text = if (isSubmitting) "بيدخل…" else "انضم إلى التحدي",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        if (challengesState is UiState.Loading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(strokeWidth = 2.5.dp)
                }
            }
        }

        if (challengesState is UiState.Error) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = (challengesState as UiState.Error).message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            text = "لو التحديات مش ظاهرة، جرّب تحديث القائمة.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "التحديات المفتوحة (${openForMe.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        if (openForMe.isEmpty()) {
            item {
                Text(
                    text = "مفيش تحديات مفتوحة دلوقتي. اعمل انت تحدّي وابعت الكود لصاحبك.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(openForMe) { challenge ->
                ChallengeCard(
                    challenge = challenge,
                    isMine = false,
                    isSubmitting = isSubmitting,
                    onPlay = { onPlay(challenge) },
                    canDelete = isAdmin || challenge.createdBy == currentUserId || challenge.opponentId == currentUserId,
                    onDelete = { onDelete(challenge.id) },
                    onCopyCode = { onCopyCode(challenge.id) },
                    onShareCode = { onShareCode(challenge) },
                )
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.EmojiEvents,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "تحدياتي ونتائجها (${mine.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        if (mine.isEmpty()) {
            item {
                Text(
                    text = "لسه مفيش تحديات باسمك.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(mine) { challenge ->
                ChallengeCard(
                    challenge = challenge,
                    isMine = true,
                    isSubmitting = isSubmitting,
                    onPlay = { onPlay(challenge) },
                    canDelete = true,
                    onDelete = { onDelete(challenge.id) },
                    onCopyCode = { onCopyCode(challenge.id) },
                    onShareCode = { onShareCode(challenge) },
                )
            }
        }

        if (isAdmin) {
            item {
                Text(
                    text = "كأدمن تقدر تحذف أي تحدّي من القايمة.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CreateChallengeForm(
    subject: String,
    onSubjectChange: (String) -> Unit,
    topic: String,
    onTopicChange: (String) -> Unit,
    questionCount: Int,
    onQuestionCountChange: (Int) -> Unit,
    difficulty: QuizDifficulty,
    onDifficultyChange: (QuizDifficulty) -> Unit,
    myName: String,
    onMyNameChange: (String) -> Unit,
    friendName: String,
    onFriendNameChange: (String) -> Unit,
    friendOnly: Boolean,
    onFriendOnlyChange: (Boolean) -> Unit,
    isGenerating: Boolean,
    onManualEntry: () -> Unit,
    onGenerate: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("أسماء المتحدّيين", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = myName,
            onValueChange = { if (it.length <= 80) onMyNameChange(it) },
            label = { Text("اسمك") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )
        OutlinedTextField(
            value = friendName,
            onValueChange = { if (it.length <= 80) onFriendNameChange(it) },
            label = { Text("اسم صاحبك") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )

        Text("مين يقدر يشوف التحدي؟", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !friendOnly,
                onClick = { onFriendOnlyChange(false) },
                label = { Text("عام لكل الطلبة") },
                modifier = Modifier.weight(1f),
            )
            FilterChip(
                selected = friendOnly,
                onClick = { onFriendOnlyChange(true) },
                label = { Text("لصاحبي بس") },
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = if (friendOnly) {
                "التحدي مش هيظهر في قايمة الطلبة، وصاحبك بس هو اللي هيدخل بكود الدعوة."
            } else {
                "أي طالب هيلاقي التحدي في القايمة ويقدر يقبله."
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text("المادة", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(BaccalaureateDefaults.subjects) { item ->
                FilterChip(
                    selected = subject == item,
                    onClick = { onSubjectChange(item) },
                    label = { Text(item, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        OutlinedTextField(
            value = topic,
            onValueChange = { if (it.length <= 120) onTopicChange(it) },
            label = { Text("موضوع التحدي (مثال: التفاضل والتكامل)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )

        Text("عدد الأسئلة", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf(3, 5, 8)) { count ->
                FilterChip(
                    selected = questionCount == count,
                    onClick = { onQuestionCountChange(count) },
                    label = { Text("$count أسئلة") },
                )
            }
        }

        Text("مستوى الصعوبة", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(QuizDifficulty.values().toList()) { level ->
                FilterChip(
                    selected = difficulty == level,
                    onClick = { onDifficultyChange(level) },
                    label = { Text(level.labelAr) },
                )
            }
        }

        if (isGenerating) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(
                text = "الذكاء الاصطناعي بيكتب الأسئلة…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Button(
            onClick = onGenerate,
            enabled = !isGenerating && topic.trim().isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text("ولّد الأسئلة وابدأ", fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
                onClick = onManualEntry,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("اكتب الأسئلة بنفسي (من غير ذكاء اصطناعي)")
            }

            Text(
                text = "لما تخلص، هتلاقي كود دعوة تبعته لصاحبك، وهو يدخل بيه ويلعب نفس الأسئلة.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
    }
}

@Composable
private fun ChallengeQuiz(
    questions: List<ChallengeQuestion>,
    isSubmitting: Boolean,
    soloMode: Boolean,
    onGradeEssay: (ChallengeQuestion, String, (EssayGrade) -> Unit) -> Unit,
    onCancel: () -> Unit,
    onFinished: (score: Long, points: Long, seconds: Long) -> Unit,
) {
    if (questions.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("مفيش أسئلة في التحدي ده.")
            Spacer(Modifier.height(12.dp))
            Button(onClick = onCancel) { Text("رجوع") }
        }
        return
    }

    var index by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var answered by remember { mutableStateOf(false) }
    var timedOut by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableStateOf(SECONDS_PER_QUESTION) }
    var score by remember { mutableStateOf(0L) }
    var points by remember { mutableStateOf(0L) }
    // حالة السؤال المقالي: نص الإجابة، تصحيح الذكاء الاصطناعي، وعلامة إنه بيتصحّح دلوقتي.
    var essayText by remember { mutableStateOf("") }
    var essayGrade by remember { mutableStateOf<EssayGrade?>(null) }
    var grading by remember { mutableStateOf(false) }
    val startedAt = remember { System.currentTimeMillis() }
    val question = questions[index]
    val isEssay = question.format == "essay"
    val questionSeconds = if (isEssay) ESSAY_SECONDS else SECONDS_PER_QUESTION

    // بنسلّم إجابة المقالي للتصحيح. لو الإجابة فاضية بنسجّل صفر من غير ما نكلّم النموذج.
    fun submitEssayAnswer() {
        answered = true
        val text = essayText.trim()
        if (text.isEmpty()) {
            essayGrade = EssayGrade(score = 0, verdict = "مفيش إجابة، السؤال فاضي.", modelAnswer = question.modelAnswer)
            return
        }
        grading = true
        onGradeEssay(question, text) { grade ->
            essayGrade = grade
            grading = false
            if (grade.passed) score += 1L
            points += grade.score.toLong()
        }
    }

    // عداد لكل سؤال لوحده.
    LaunchedEffect(index) {
        secondsLeft = questionSeconds
        timedOut = false
        essayText = ""
        essayGrade = null
        grading = false
        // الامتحان الفردي من كتاب من غير وقت، عشان المقالي محتاج تركيز مش استعجال.
        if (soloMode) return@LaunchedEffect
        while (secondsLeft > 0 && !answered) {
            delay(1_000L)
            if (!answered) secondsLeft -= 1
        }
        if (secondsLeft <= 0 && !answered) {
            timedOut = true
            if (question.format == "essay") {
                submitEssayAnswer()
            } else {
                answered = true
                // الوقت خلص: بنقفل السؤال، بنسيب الإجابة الصح ظاهرة لحظة، وبعدين
                // بننقل لوحدنا للسؤال اللي بعده بدل ما نستنى الطالب يدوس.
                val timedIndex = index
                delay(TIMEOUT_PAUSE_MS)
                if (index == timedIndex && timedOut) {
                    if (timedIndex == questions.lastIndex) {
                        val seconds = ((System.currentTimeMillis() - startedAt) / 1000L).coerceAtLeast(0L)
                        onFinished(score, points, seconds)
                    } else {
                        index = timedIndex + 1
                        selected = null
                        answered = false
                        timedOut = false
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LinearProgressIndicator(
            progress = { (index + 1).toFloat() / questions.size.toFloat() },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "سؤال ${index + 1} من ${questions.size}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = when {
                    soloMode -> "امتحان فردي بدون وقت"
                    answered -> "الوقت خلص"
                    else -> "⏱ ${secondsLeft} ثانية"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (!soloMode && secondsLeft <= 10 && !answered) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
        }
        Text(
            text = question.question,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        if (question.page > 0) {
            Text(
                text = "من صفحة ${question.page}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        if (isEssay) {
            OutlinedTextField(
                value = essayText,
                onValueChange = { if (!answered) essayText = it },
                enabled = !answered,
                label = { Text("اكتب إجابتك بالتفصيل") },
                minLines = 5,
                modifier = Modifier.fillMaxWidth(),
            )
            if (grading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(
                        text = "الذكاء الاصطناعي بيصحّح إجابتك…",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            essayGrade?.let { grade ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (grade.passed) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "تصحيح الذكاء الاصطناعي: ${grade.score} من ${grade.maxScore}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        if (grade.verdict.isNotBlank()) {
                            Text(grade.verdict, style = MaterialTheme.typography.bodySmall)
                        }
                        if (grade.missing.isNotEmpty()) {
                            Text(
                                text = "ناقص في إجابتك: ${grade.missing.joinToString(" • ")}",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        if (grade.modelAnswer.isNotBlank()) {
                            Text(
                                text = "إجابة نموذجية: ${grade.modelAnswer}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        } else {
            question.options.forEachIndexed { optionIndex, option ->
                val isCorrect = optionIndex.toLong() == question.correctIndex
                val chosen = selected == optionIndex
                val container = when {
                    !answered -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    isCorrect -> MaterialTheme.colorScheme.primaryContainer
                    chosen -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = container,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(
                        enabled = !answered,
                        onClick = { selected = optionIndex },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = option,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Start,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        if (!isEssay && answered && question.explanation.isNotBlank()) {
            Text(
                text = question.explanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (timedOut) {
            Text(
                text = "الوقت خلص على السؤال ده.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Button(
            enabled = !isSubmitting && !grading,
            onClick = {
                if (!answered) {
                    if (isEssay) {
                        submitEssayAnswer()
                    } else {
                        val chosen = selected
                        val correct = chosen != null && chosen.toLong() == question.correctIndex
                        if (correct) {
                            score += 1L
                            points += question.points
                        }
                        answered = true
                    }
                } else {
                    if (index == questions.lastIndex) {
                        val seconds = ((System.currentTimeMillis() - startedAt) / 1000L).coerceAtLeast(0L)
                        onFinished(score, points, seconds)
                    } else {
                        index += 1
                        selected = null
                        answered = false
                        timedOut = false
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(
                text = when {
                    grading -> "بيتصحّح…"
                    !answered -> if (isEssay) "سلّم الإجابة" else "تأكيد الإجابة"
                    index == questions.lastIndex -> "خلّص التحدي"
                    else -> "السؤال اللي بعده"
                },
                fontWeight = FontWeight.Bold,
            )
        }

        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("إلغاء التحدي")
        }
    }
}

@Composable
private fun ManualQuestionsEditor(
    onCancel: () -> Unit,
    onDone: (List<ChallengeQuestion>) -> Unit,
) {
    val added = remember { mutableStateListOf<ChallengeQuestion>() }
    var questionText by remember { mutableStateOf("") }
    var option1 by remember { mutableStateOf("") }
    var option2 by remember { mutableStateOf("") }
    var option3 by remember { mutableStateOf("") }
    var option4 by remember { mutableStateOf("") }
    var correctIndex by remember { mutableStateOf(0) }
    var explanation by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun resetFields() {
        questionText = ""
        option1 = ""
        option2 = ""
        option3 = ""
        option4 = ""
        correctIndex = 0
        explanation = ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "اكتب سؤال من عندك",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        OutlinedTextField(
            value = questionText,
            onValueChange = { if (it.length <= 400) questionText = it },
            label = { Text("نص السؤال") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )
        listOf(
            "الخيار ١" to (option1 to { v: String -> option1 = v }),
            "الخيار ٢" to (option2 to { v: String -> option2 = v }),
            "الخيار ٣" to (option3 to { v: String -> option3 = v }),
            "الخيار ٤" to (option4 to { v: String -> option4 = v }),
        ).forEach { (label, pair) ->
            OutlinedTextField(
                value = pair.first,
                onValueChange = { if (it.length <= 200) pair.second(it) },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
        }
        Text("الإجابة الصحيحة", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (0..3).forEach { idx ->
                FilterChip(
                    selected = correctIndex == idx,
                    onClick = { correctIndex = idx },
                    label = { Text("${idx + 1}") },
                )
            }
        }
        OutlinedTextField(
            value = explanation,
            onValueChange = { if (it.length <= 400) explanation = it },
            label = { Text("شرح الإجابة (اختياري)") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
        )

        if (error != null) {
            Text(
                text = error!!,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Button(
            onClick = {
                val options = listOf(option1.trim(), option2.trim(), option3.trim(), option4.trim())
                error = when {
                    questionText.trim().length < 3 -> "اكتب نص السؤال الأول."
                    options.any { it.isBlank() } -> "املا الخيارات الأربعة."
                    else -> null
                }
                if (error == null) {
                    added.add(
                        ChallengeQuestion(
                            question = questionText.trim(),
                            options = options,
                            correctIndex = correctIndex.toLong(),
                            explanation = explanation.trim(),
                            points = 10L,
                        ),
                    )
                    resetFields()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text("إضافة السؤال")
        }

        if (added.isNotEmpty()) {
            Text(
                text = "الأسئلة الجاهزة (${added.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            added.forEachIndexed { position, item ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${position + 1}. ${item.question}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { added.removeAt(position) }) {
                            Icon(Icons.Filled.Close, contentDescription = "حذف السؤال", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        Button(
            onClick = { onDone(added.toList()) },
            enabled = added.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text("ابدأ التحدي بالأسئلة دي", fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
            Text("رجوع")
        }
    }
}

@Composable
private fun ResultView(
    result: ChallengeResult?,
    shareText: String?,
    onShare: (String) -> Unit,
    onDone: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.EmojiEvents,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Text(
            text = when (result?.won) {
                true -> "مبروك! كسبت التحدي 🎉"
                false -> "خسرت التحدي، جرّب تاني"
                null -> if (result?.solo == true) "خلصت الامتحان" else "تم نشر التحدي"
            },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        if (result != null) {
            Text(
                text = "${result.score} من ${result.total} صح • ${result.points} نقطة • ${result.seconds} ثانية",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        if (shareText != null) {
            Button(
                onClick = { onShare(shareText) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("ابعت الكود لصاحبك")
            }
        }

        OutlinedButton(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("رجوع للتحديات")
        }
    }
}
