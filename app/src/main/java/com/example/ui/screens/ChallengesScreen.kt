package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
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
import com.example.data.Challenge
import com.example.data.ChallengeQuestion
import com.example.data.QuizDifficulty
import com.example.data.UiState
import com.example.ui.viewmodel.ChallengeOutcome
import com.example.ui.viewmodel.ChallengeQuizState
import com.example.ui.viewmodel.ChallengeStage
import com.example.ui.viewmodel.SECONDS_PER_QUESTION

/**
 * تحديات الطلبة: طالب يكتب اسمه واسم صاحبه، الذكاء الاصطناعي يكتب الأسئلة،
 * يجاوب، وبعدين يبعت الكود لصاحبه يدخل بيه ويجاوب نفس الأسئلة.
 *
 * كل حالة اللعب (السؤال الحالي، الإجابات، النقاط، العداد) عايشة في الـ ViewModel،
 * فالشاشة هنا بتعرض بس. أي recomposition أو رجوع للقايمة مش بيضيّع محاولة شغالة.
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
    stage: ChallengeStage,
    quiz: ChallengeQuizState?,
    outcome: ChallengeOutcome?,
    onClearError: () -> Unit,
    onGenerateQuestions: (
        subject: String,
        topic: String,
        count: Int,
        difficulty: QuizDifficulty,
        onReady: (List<ChallengeQuestion>) -> Unit,
    ) -> Unit,
    onBeginCreatorQuiz: (
        subject: String,
        topic: String,
        challengerName: String,
        opponentName: String,
        visibility: String,
        timeLimitMinutes: Long,
        pointsPerQuestion: Long,
        questions: List<ChallengeQuestion>,
    ) -> Unit,
    onResumeQuiz: (Challenge) -> Unit,
    onBeginOpponentQuiz: (Challenge) -> Unit,
    onSelectAnswer: (Int) -> Unit,
    onConfirmAnswer: () -> Unit,
    onCancelQuiz: () -> Unit,
    onRetrySave: () -> Unit,
    onJoinByCode: (String, (Challenge) -> Unit) -> Unit,
    onDeleteChallenge: (String) -> Unit,
    onStageChange: (ChallengeStage) -> Unit,
    onNotify: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val allChallenges = (challengesState as? UiState.Success)?.data.orEmpty()

    var subject by remember { mutableStateOf(BaccalaureateDefaults.subjects.first()) }
    var topic by remember { mutableStateOf("") }
    var questionCount by remember { mutableStateOf(5) }
    var difficulty by remember { mutableStateOf(QuizDifficulty.MEDIUM) }
    var myName by remember(displayName) { mutableStateOf(displayName) }
    var friendName by remember { mutableStateOf("") }
    var friendOnly by remember { mutableStateOf(false) }
    var inviteCode by remember { mutableStateOf("") }

    // تحدّي بدأه الطالب واتقطع قبل ما يخلّص: المستند محفوظ والأسئلة موجودة،
    // فبنعرضله يكمل بدل ما يبدأ من الأول.
    val resumable = remember(allChallenges, currentUserId, stage) {
        if (stage != ChallengeStage.LIST) {
            null
        } else {
            allChallenges.firstOrNull { challenge ->
                challenge.createdBy == currentUserId &&
                    challenge.status == "OPEN" &&
                    !challenge.challengerFinished &&
                    challenge.challengerSeconds == 0L &&
                    challenge.questions.isNotEmpty()
            }
        }
    }

    fun startCreatorRun(questions: List<ChallengeQuestion>) {
        onBeginCreatorQuiz(
            subject,
            topic,
            myName,
            friendName,
            if (friendOnly) "FRIEND" else "PUBLIC",
            10L,
            10L,
            questions,
        )
    }

    BackHandler(enabled = true) {
        when (stage) {
            ChallengeStage.LIST -> onClose()
            ChallengeStage.PLAY -> onCancelQuiz()
            else -> onStageChange(ChallengeStage.LIST)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            ChallengesHeader(
                subtitle = when (stage) {
                    ChallengeStage.CREATE -> "اكتب اسمك واسم صاحبك، والذكاء الاصطناعي هيكتب الأسئلة"
                    ChallengeStage.MANUAL -> "اكتب الأسئلة بنفسك، من غير ذكاء اصطناعي"
                    ChallengeStage.PLAY -> "كل سؤال ليه ٣٠ ثانية"
                    ChallengeStage.DONE -> "النتيجة"
                    else -> "تحدَّ صاحبك في نفس الأسئلة، والنقاط تحدد الفائز"
                },
                onClose = {
                    if (stage == ChallengeStage.LIST) onClose() else onStageChange(ChallengeStage.LIST)
                },
            )

            if (lastError != null && stage != ChallengeStage.DONE) {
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

            when (stage) {
                ChallengeStage.CREATE -> CreateChallengeForm(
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
                    isSubmitting = isSubmitting,
                    onManualEntry = { onStageChange(ChallengeStage.MANUAL) },
                    onGenerate = {
                        onGenerateQuestions(subject, topic, questionCount, difficulty) { questions ->
                            startCreatorRun(questions)
                        }
                    },
                )

                ChallengeStage.MANUAL -> ManualQuestionsEditor(
                    onCancel = { onStageChange(ChallengeStage.CREATE) },
                    onDone = { manualQuestions -> startCreatorRun(manualQuestions) },
                )

                ChallengeStage.PLAY -> {
                    val activeQuiz = quiz
                    if (activeQuiz == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(strokeWidth = 2.5.dp)
                                Spacer(Modifier.height(12.dp))
                                Text("بنجهز التحدي…", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    } else {
                        ChallengeQuiz(
                            quiz = activeQuiz,
                            isSubmitting = isSubmitting,
                            onSelect = onSelectAnswer,
                            onConfirm = onConfirmAnswer,
                            onCancel = onCancelQuiz,
                        )
                    }
                }

                ChallengeStage.DONE -> ResultView(
                    outcome = outcome,
                    shareText = outcome?.code?.let { code ->
                        "تحدي على متراكم البكالوريا بين $myName و${friendName.ifBlank { "صاحبك" }}.\n" +
                            "الموضوع: ${topic.ifBlank { subject }}\n" +
                            "كود الدعوة: $code\n" +
                            "افتح التطبيق → المسابقات → تحديات الطلبة → الصق الكود في «عندك كود دعوة؟»."
                    },
                    isSubmitting = isSubmitting,
                    onRetrySave = onRetrySave,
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
                    onDone = { onStageChange(ChallengeStage.LIST) },
                )

                else -> ChallengesList(
                    challengesState = challengesState,
                    challenges = allChallenges,
                    currentUserId = currentUserId,
                    isAdmin = isAdmin,
                    isSubmitting = isSubmitting,
                    inviteCode = inviteCode,
                    resumable = resumable,
                    onResume = { resumable?.let(onResumeQuiz) },
                    onInviteCodeChange = { inviteCode = it },
                    onJoinByCode = {
                        onJoinByCode(inviteCode) { challenge ->
                            inviteCode = ""
                            onBeginOpponentQuiz(challenge)
                        }
                    },
                    onCreate = { onStageChange(ChallengeStage.CREATE) },
                    onPlay = { challenge -> onBeginOpponentQuiz(challenge) },
                    onDelete = onDeleteChallenge,
                )
            }
        }
    }
}

@Composable
private fun ChallengesHeader(subtitle: String, onClose: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "تحديات الطلبة",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "إغلاق")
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
    resumable: Challenge?,
    onResume: () -> Unit,
    onInviteCodeChange: (String) -> Unit,
    onJoinByCode: () -> Unit,
    onCreate: () -> Unit,
    onPlay: (Challenge) -> Unit,
    onDelete: (String) -> Unit,
) {
    val openForMe = remember(challenges, currentUserId) {
        challenges.filter { it.status == "OPEN" && it.createdBy != currentUserId }
    }
    val mine = remember(challenges, currentUserId) {
        challenges.filter { it.createdBy == currentUserId || it.opponentId == currentUserId }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Button(
                onClick = onCreate,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("اعمل تحدّي جديد", fontWeight = FontWeight.Bold)
            }
        }

        if (resumable != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "عندك تحدّي مش مكتمل",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${resumable.createdByName} × ${resumable.opponentName.ifBlank { "صاحبك" }} • ${resumable.subject} • ${resumable.questions.size} سؤال",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "الأسئلة محفوظة، تقدر تكمّل من أول السؤال ونتيجتك بتتسجل في الآخر.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = onResume,
                            enabled = !isSubmitting,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("كمّل التحدي")
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "عندك كود دعوة؟",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    OutlinedTextField(
                        value = inviteCode,
                        onValueChange = { if (it.length <= 120) onInviteCodeChange(it) },
                        label = { Text("الصق الكود اللي صاحبك بعته") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    )
                    OutlinedButton(
                        onClick = onJoinByCode,
                        enabled = !isSubmitting && inviteCode.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("ادخل التحدي")
                    }
                }
            }
        }

        if (challengesState is UiState.Loading) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.5.dp)
                }
            }
        }

        if (challengesState is UiState.Error) {
            item {
                Text(
                    text = challengesState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        item {
            Text(
                text = "تحديات مفتوحة تقدر تقبلها (${openForMe.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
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
                    canDelete = isAdmin || challenge.createdBy == currentUserId,
                    isSubmitting = isSubmitting,
                    onPlay = { onPlay(challenge) },
                    onDelete = { onDelete(challenge.id) },
                )
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            HorizontalDivider()
            Spacer(Modifier.height(4.dp))
            Text(
                text = "تحدياتي ونتايجها (${mine.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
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
                    canDelete = isAdmin || challenge.createdBy == currentUserId,
                    isSubmitting = isSubmitting,
                    onPlay = { onPlay(challenge) },
                    onDelete = { onDelete(challenge.id) },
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
private fun ChallengeCard(
    challenge: Challenge,
    isMine: Boolean,
    canDelete: Boolean,
    isSubmitting: Boolean,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
) {
    val opponentLabel = challenge.opponentName.ifBlank { "مستني طالب يقبل" }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "${challenge.createdByName} × $opponentLabel",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${challenge.subject} • ${challenge.questionCount} سؤال • ${challenge.pointsPerQuestion} نقطة للسؤال",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "صاحب التحدي: ${challenge.challengerPoints} نقطة",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            when {
                challenge.status == "FINISHED" -> {
                    val winnerText = when {
                        challenge.winnerId.isBlank() -> "تعادل"
                        challenge.winnerId == challenge.createdBy -> "كسب ${challenge.createdByName}"
                        else -> "كسب ${challenge.opponentName}"
                    }
                    Text(
                        text = "${challenge.challengerPoints} : ${challenge.opponentPoints} — $winnerText",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                isMine -> Text(
                    text = "مستني صاحبك يدخل بالكود",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )

                else -> Unit
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isMine && challenge.status == "OPEN") {
                    Button(
                        onClick = onPlay,
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(if (isSubmitting) "بيتحسب…" else "اقبل التحدي والعب")
                    }
                }
                if (canDelete) {
                    OutlinedButton(onClick = onDelete, shape = RoundedCornerShape(12.dp)) {
                        Text("حذف")
                    }
                }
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
    isSubmitting: Boolean,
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

        if (isSubmitting) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(
                text = "بنحفظ التحدي ونبدأ…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Button(
            onClick = onGenerate,
            enabled = !isGenerating && !isSubmitting && topic.trim().isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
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
    quiz: ChallengeQuizState,
    isSubmitting: Boolean,
    onSelect: (Int) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    val question = quiz.question
    if (question == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("مفيش أسئلة في التحدي ده.")
            Spacer(Modifier.height(12.dp))
            Button(onClick = onCancel) { Text("رجوع") }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LinearProgressIndicator(
            progress = { (quiz.index + 1).toFloat() / quiz.questions.size.toFloat() },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "سؤال ${quiz.index + 1} من ${quiz.questions.size}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = when {
                    quiz.timedOut -> "الوقت خلص"
                    quiz.answered -> "تم تأكيد الإجابة"
                    else -> "⏱ ${quiz.secondsLeft} ثانية"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (!quiz.answered && quiz.secondsLeft <= 10) {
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

        question.options.forEachIndexed { optionIndex, option ->
            val isCorrect = optionIndex.toLong() == question.correctIndex
            val chosen = quiz.selected == optionIndex
            val container = when {
                !quiz.answered -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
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
                    enabled = !quiz.answered,
                    onClick = { onSelect(optionIndex) },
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

        if (quiz.answered && question.explanation.isNotBlank()) {
            Text(
                text = question.explanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (quiz.timedOut) {
            Text(
                text = "الوقت خلص على السؤال ده، وبنجهز السؤال اللي بعده.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Button(
            enabled = !isSubmitting && (quiz.answered || quiz.selected != null),
            onClick = onConfirm,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text(
                text = when {
                    isSubmitting -> "بيتحسب…"
                    !quiz.answered -> "تأكيد الإجابة"
                    quiz.isLastQuestion -> "خلّص التحدي"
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
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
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
    outcome: ChallengeOutcome?,
    shareText: String?,
    isSubmitting: Boolean,
    onRetrySave: () -> Unit,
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
            text = when (outcome?.won) {
                true -> "مبروك! كسبت التحدي 🎉"
                false -> "خسرت التحدي، جرّب تاني"
                null -> if (outcome?.code != null) "تم نشر التحدي" else "خلصت التحدي"
            },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        if (outcome != null) {
            Text(
                text = "${outcome.score} من ${outcome.total} صح • ${outcome.points} نقطة • ${outcome.seconds} ثانية",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        if (outcome != null && !outcome.saved) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "النتيجة دي معمولة على جهازك ولسه ما اتسجلتش على السيرفر. جرّب تحفظها تاني.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }
            Button(
                onClick = onRetrySave,
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(if (isSubmitting) "بيتحفظ…" else "حفظ النتيجة تاني", fontWeight = FontWeight.Bold)
            }
        }

        if (shareText != null && outcome?.saved == true) {
            Button(
                onClick = { onShare(shareText) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("ابعت الكود لصاحبك")
            }
        }

        OutlinedButton(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("رجوع للتحديات")
        }
    }
}
