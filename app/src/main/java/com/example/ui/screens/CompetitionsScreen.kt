package com.example.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Timer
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.BaccalaureateDefaults
import com.example.data.Competition
import com.example.data.CompetitionEntry
import com.example.data.CompetitionQuestion
import com.example.data.UiState
import com.example.ui.components.AuthorAvatarCircle
import com.example.ui.components.QuestionHeaderImage
import com.example.ui.components.SubjectChipBadge
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientStart
import com.example.ui.theme.PriorityHigh
import com.example.ui.theme.PriorityHighBg
import com.example.ui.theme.PriorityLow
import com.example.ui.theme.PriorityLowBg
import kotlinx.coroutines.delay

@Composable
fun CompetitionsScreen(
    competitionsState: UiState<List<Competition>>,
    selectedCompetitionId: String?,
    questionsState: UiState<List<CompetitionQuestion>>,
    leaderboardState: UiState<List<CompetitionEntry>>,
    currentUserId: String,
    isAdmin: Boolean,
    onSelectCompetition: (String?) -> Unit,
    onSubmitEntry: (
        competitionId: String,
        score: Long,
        totalQuestions: Long,
        pointsEarned: Long,
        elapsedSeconds: Long,
    ) -> Unit,
    onNotify: (String) -> Unit,
    onOpenChallenges: () -> Unit = {},
    onOpenLiveArena: () -> Unit = {},
    onRetry: () -> Unit = {},
) {
    var selectedSubject by remember { mutableStateOf("الكل") }
    val allCompetitions = (competitionsState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(allCompetitions, selectedSubject) {
        if (selectedSubject == "الكل") allCompetitions
        else allCompetitions.filter { it.subject == selectedSubject }
    }
    val activeCompetition = remember(allCompetitions, selectedCompetitionId) {
        allCompetitions.firstOrNull { it.id == selectedCompetitionId }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
        ) {
            // Hero Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFFB45309), HeroGradientStart, HeroGradientEnd),
                        ),
                    )
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier.size(46.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = null,
                                tint = Color(0xFFFDE68A),
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "المسابقات والتحديات",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "نافس زملاءك في اختبارات موقوتة وتصدّر لوحة الشرف!",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                    }
                }
            }

            // Featured Al-Abaqira Live Voice Arena Banner Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .height(104.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenLiveArena)
                    .testTag("open_live_arena_card"),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, Color(0xFFFBBF24).copy(alpha = 0.75f)),
                shadowElevation = 6.dp,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.bg_abaqira_arena_1798540499448),
                        contentDescription = "حلبة العباقرة المباشرة",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xDD060C1D), Color(0xAA0C1A3B), Color(0x66060C1D)),
                                ),
                            ),
                    )
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFBBF24),
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = Color(0xFF061021),
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    "حلبة العباقرة المباشرة",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                )
                                Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFEF4444)) {
                                    Text(
                                        "LIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                    )
                                }
                            }
                            Text(
                                "طرفان + مؤقت وبازر + حضور المالك + صوت مباشر وتحليل فوري",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFDE68A),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onOpenChallenges,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Filled.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("تحديات الطلبة — تحدَّ زمايلك")
            }

            // Subject Filter
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(listOf("الكل") + BaccalaureateDefaults.subjects) { subj ->
                    FilterChip(
                        selected = selectedSubject == subj,
                        onClick = { selectedSubject = subj },
                        label = { Text(subj, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            when (competitionsState) {
                UiState.Loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.5.dp)
                }

                is UiState.Error -> Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(competitionsState.message, color = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = onRetry, shape = RoundedCornerShape(12.dp)) {
                        Text("إعادة المحاولة")
                    }
                }

                is UiState.Success -> if (filtered.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f),
                            modifier = Modifier.size(56.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("لا توجد مسابقات متاحة الآن", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (isAdmin) "يمكنك إنشاء أول مسابقة ورفع أسئلتها من لوحة تحكم المالك."
                            else "ترقّب نشر مسابقات وتحديات جديدة من الإدارة قريباً!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(filtered, key = { it.id }) { comp ->
                            CompetitionCard(
                                competition = comp,
                                onClick = { onSelectCompetition(comp.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (activeCompetition != null) {
        CompetitionDetailDialog(
            competition = activeCompetition,
            questionsState = questionsState,
            leaderboardState = leaderboardState,
            currentUserId = currentUserId,
            onDismiss = { onSelectCompetition(null) },
            onSubmitEntry = { score, total, points, elapsed ->
                onSubmitEntry(activeCompetition.id, score, total, points, elapsed)
            },
            onNotify = onNotify,
        )
    }
}

@Composable
private fun CompetitionCard(
    competition: Competition,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("competition_card_${competition.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (competition.active) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SubjectChipBadge(subject = competition.subject)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (competition.active) PriorityLowBg else MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = if (competition.active) "مفتوحة الآن" else "مخفية",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (competition.active) PriorityLow else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Text(
                text = competition.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            if (competition.description.isNotBlank()) {
                Text(
                    text = competition.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.Quiz, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("${competition.questionCount} سؤال", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                    Text("${competition.timeLimitMinutes} دقيقة", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    onClick = onClick,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("دخول")
                }
            }
        }
    }
}

@Composable
private fun CompetitionDetailDialog(
    competition: Competition,
    questionsState: UiState<List<CompetitionQuestion>>,
    leaderboardState: UiState<List<CompetitionEntry>>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onSubmitEntry: (score: Long, total: Long, points: Long, elapsed: Long) -> Unit,
    onNotify: (String) -> Unit,
) {
    var innerTab by remember { mutableIntStateOf(0) }
    val questions = (questionsState as? UiState.Success)?.data.orEmpty()
    val leaderboard = (leaderboardState as? UiState.Success)?.data.orEmpty()
    val myExistingEntry = remember(leaderboard, currentUserId) {
        leaderboard.firstOrNull { it.userId == currentUserId }
    }

    var quizStarted by remember(competition.id) { mutableStateOf(false) }
    var quizFinished by remember(competition.id) { mutableStateOf(false) }
    val selectedAnswers = remember(competition.id) { mutableStateMapOf<Int, Int>() }
    var remainingSeconds by remember(competition.id, competition.timeLimitMinutes) {
        mutableIntStateOf((competition.timeLimitMinutes.coerceAtLeast(1L) * 60L).toInt())
    }
    var elapsedSeconds by remember(competition.id) { mutableIntStateOf(0) }

    val finishAndSubmit: () -> Unit = {
        if (!quizFinished && questions.isNotEmpty()) {
            quizFinished = true
            var score = 0L
            var points = 0L
            questions.forEachIndexed { idx, q ->
                if (selectedAnswers[idx] == q.correctIndex.toInt()) {
                    score++
                    points += q.points
                }
            }
            if (myExistingEntry == null) {
                onSubmitEntry(score, questions.size.toLong(), points, elapsedSeconds.toLong())
            } else {
                onNotify("انتهت المراجعة — نتيجتك الرسمية مسجلة مسبقاً.")
            }
        }
    }

    LaunchedEffect(quizStarted, quizFinished) {
        if (quizStarted && !quizFinished) {
            while (remainingSeconds > 0 && !quizFinished) {
                delay(1000L)
                remainingSeconds--
                elapsedSeconds++
            }
            if (remainingSeconds <= 0 && !quizFinished) {
                finishAndSubmit()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 22.dp)
                .heightIn(max = 720.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background,
            shadowElevation = 10.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(competition.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${competition.subject} • ${questions.size} سؤال • ${competition.timeLimitMinutes} د", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "إغلاق")
                    }
                }

                TabRow(selectedTabIndex = innerTab) {
                    Tab(
                        selected = innerTab == 0,
                        onClick = { innerTab = 0 },
                        text = { Text("المسابقة") },
                        icon = { Icon(Icons.Filled.Quiz, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                    Tab(
                        selected = innerTab == 1,
                        onClick = { innerTab = 1 },
                        text = { Text("المتصدرون (${leaderboard.size})") },
                        icon = { Icon(Icons.Filled.Leaderboard, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                }

                when (innerTab) {
                    0 -> when {
                        questionsState is UiState.Loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(strokeWidth = 2.dp)
                        }
                        questionsState is UiState.Error -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(questionsState.message, color = MaterialTheme.colorScheme.error)
                        }
                        questions.isEmpty() -> Column(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.Quiz, contentDescription = null, modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("لم يتم رفع أسئلة لهذه المسابقة بعد", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("ستبدأ المسابقة فور إضافة الأسئلة من لوحة المالك.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        !quizStarted -> Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (myExistingEntry != null) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = PriorityLowBg,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = PriorityLow)
                                        Column {
                                            Text("لقد شاركت بالفعل في هذه المسابقة!", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PriorityLow)
                                            Text(
                                                "نتيجتك الرسمية: ${myExistingEntry.score}/${myExistingEntry.totalQuestions} (${myExistingEntry.pointsEarned} نقطة • ${myExistingEntry.elapsedSeconds} ثانية)",
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = competition.description.ifBlank { "أجب عن جميع الأسئلة قبل انتهاء الوقت لتسجيل أعلى نقاط وأسرع زمن." },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = { quizStarted = true },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("start_competition_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (myExistingEntry == null) "ابدأ المسابقة الرسمية الآن" else "مراجعة الأسئلة للتدريب")
                            }
                        }
                        else -> Column(modifier = Modifier.fillMaxWidth()) {
                            // Timer & progress bar
                            val mins = remainingSeconds / 60
                            val secs = remainingSeconds % 60
                            val answeredCount = selectedAnswers.size
                            Surface(
                                color = if (remainingSeconds <= 30 && !quizFinished) PriorityHighBg else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "أُجيب: $answeredCount / ${questions.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (remainingSeconds <= 30 && !quizFinished) PriorityHigh else MaterialTheme.colorScheme.primary)
                                            Text(
                                                text = if (quizFinished) "انتهت المسابقة" else String.format("%02d:%02d", mins, secs),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (remainingSeconds <= 30 && !quizFinished) PriorityHigh else MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    LinearProgressIndicator(
                                        progress = { answeredCount.toFloat() / questions.size.coerceAtLeast(1).toFloat() },
                                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                                    )
                                }
                            }

                            LazyColumn(
                                modifier = Modifier.weight(1f, fill = false).fillMaxWidth(),
                                contentPadding = PaddingValues(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (quizFinished) {
                                    item {
                                        val finalScore = questions.indices.count { i -> selectedAnswers[i] == questions[i].correctIndex.toInt() }
                                        val finalPoints = questions.indices.sumOf { i ->
                                            if (selectedAnswers[i] == questions[i].correctIndex.toInt()) questions[i].points else 0L
                                        }
                                        Card(
                                            shape = RoundedCornerShape(18.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(34.dp))
                                                Text("نتيجتك: $finalScore من ${questions.size}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                                Text("$finalPoints نقطة • خلال $elapsedSeconds ثانية", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }

                                itemsIndexed(questions, key = { _, q -> q.id }) { qIdx, q ->
                                    val chosen = selectedAnswers[qIdx]
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("سؤال ${qIdx + 1}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                                Text("${q.points} نقطة", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                                            }
                                            if (q.hasHeaderImage) {
                                                QuestionHeaderImage(
                                                    imageBase64 = q.imageBase64,
                                                    imageUrl = q.imageUrl,
                                                    maxHeight = 220.dp,
                                                )
                                            }
                                            Text(q.question, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            q.options.forEachIndexed { oIdx, option ->
                                                val isChosen = chosen == oIdx
                                                val isCorrect = oIdx == q.correctIndex.toInt()
                                                val bg = when {
                                                    quizFinished && isCorrect -> PriorityLowBg
                                                    quizFinished && isChosen && !isCorrect -> PriorityHighBg
                                                    !quizFinished && isChosen -> MaterialTheme.colorScheme.primaryContainer
                                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                                }
                                                val fg = when {
                                                    quizFinished && isCorrect -> PriorityLow
                                                    quizFinished && isChosen && !isCorrect -> PriorityHigh
                                                    !quizFinished && isChosen -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = bg,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable(enabled = !quizFinished) {
                                                            selectedAnswers[qIdx] = oIdx
                                                        },
                                                ) {
                                                    Text(
                                                        text = option,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = fg,
                                                        fontWeight = if (isChosen || (quizFinished && isCorrect)) FontWeight.Bold else FontWeight.Normal,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                    )
                                                }
                                            }
                                            if (quizFinished && q.explanation.isNotBlank()) {
                                                Text(
                                                    text = "الشرح: ${q.explanation}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (!quizFinished) {
                                HorizontalDivider()
                                Button(
                                    onClick = finishAndSubmit,
                                    enabled = selectedAnswers.isNotEmpty(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp)
                                        .height(48.dp)
                                        .testTag("submit_competition_button"),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Text("إنهاء المسابقة وإرسال النتيجة")
                                }
                            }
                        }
                    }

                    else -> if (leaderboard.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            Text("كن أول من يتصدّر لوحة الشرف لهذه المسابقة!", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(leaderboard, key = { _, e -> e.userId }) { idx, entry ->
                                val rankColor = when (idx) {
                                    0 -> Color(0xFFD97706) // Gold
                                    1 -> Color(0xFF64748B) // Silver
                                    2 -> Color(0xFFB45309) // Bronze
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (entry.userId == currentUserId) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, if (idx < 3) rankColor.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Surface(shape = CircleShape, color = rankColor.copy(alpha = 0.16f), modifier = Modifier.size(32.dp)) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("${idx + 1}", fontWeight = FontWeight.Bold, color = rankColor, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                        AuthorAvatarCircle(name = entry.displayName, size = 34.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (entry.userId == currentUserId) "${entry.displayName} (أنت)" else entry.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text("${entry.studentTrack} • ${entry.elapsedSeconds} ثانية", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("${entry.pointsEarned} نقطة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                            Text("${entry.score}/${entry.totalQuestions}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
