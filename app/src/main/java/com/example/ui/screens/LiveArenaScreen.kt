package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.Competition
import com.example.data.CompetitionQuestion
import com.example.data.LiveMatch
import com.example.data.LiveMatchAnalytics
import com.example.data.LiveMatchMessage
import com.example.data.LiveMatchMode
import com.example.data.LiveMatchPhase
import com.example.data.LiveMatchQuestion
import com.example.data.LiveMatchStatus
import com.example.data.LiveQuestionType
import com.example.data.LiveVoicePacket
import com.example.data.UiState
import com.example.ui.viewmodel.LiveMatchViewModel
import com.example.utils.LiveVoiceEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LiveArenaScreen(
    viewModel: LiveMatchViewModel,
    matchesState: UiState<List<LiveMatch>>,
    activeMatch: LiveMatch?,
    questions: List<LiveMatchQuestion>,
    messages: List<LiveMatchMessage>,
    voicePackets: List<LiveVoicePacket>,
    analytics: LiveMatchAnalytics?,
    isCreating: Boolean,
    isJudging: Boolean = false,
    classicCompetitions: List<Competition> = emptyList(),
    onLoadClassicQuestions: suspend (String) -> List<CompetitionQuestion> = { emptyList() },
    currentUserId: String,
    displayName: String,
    isAdmin: Boolean,
    onClose: () -> Unit,
    onNotify: (String) -> Unit,
) {
    BackHandler {
        if (activeMatch != null) {
            viewModel.selectMatch(null)
        } else {
            onClose()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(ArenaColors.StageDeep, ArenaColors.StageMid, ArenaColors.StageDeep),
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        if (activeMatch == null) {
            LiveArenaLobbyView(
                modifier = Modifier.align(Alignment.TopCenter),
                matchesState = matchesState,
                isAdmin = isAdmin,
                isCreating = isCreating,
                onBack = onClose,
                onRetry = { viewModel.retryMatches() },
                onSelectMatch = { viewModel.selectMatch(it.id) },
                onJoinByCode = { viewModel.joinByCode(it) },
                onDeleteMatch = { viewModel.deleteMatch(it) },
                onCreateMatch = { title, mode, visibility, round, teamA, teamB, timer, steal, starter ->
                    viewModel.createMatch(
                        title = title,
                        hostName = displayName,
                        mode = mode,
                        visibility = visibility,
                        roundName = round,
                        teamAName = teamA,
                        teamBName = teamB,
                        timerSeconds = timer,
                        stealAllowed = steal,
                        preloadStarterPack = starter,
                    )
                },
            )
        } else {
            LiveArenaMatchRoom(
                modifier = Modifier.align(Alignment.TopCenter),
                viewModel = viewModel,
                match = activeMatch,
                questions = questions,
                messages = messages,
                voicePackets = voicePackets,
                analytics = analytics,
                isJudging = isJudging,
                classicCompetitions = classicCompetitions,
                onLoadClassicQuestions = onLoadClassicQuestions,
                currentUserId = currentUserId,
                displayName = displayName,
                isAdmin = isAdmin,
                onLeave = { viewModel.selectMatch(null) },
                onNotify = onNotify,
            )
        }
    }
}

@Composable
private fun LiveArenaLobbyView(
    matchesState: UiState<List<LiveMatch>>,
    isAdmin: Boolean,
    isCreating: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSelectMatch: (LiveMatch) -> Unit,
    onJoinByCode: (String) -> Unit,
    onDeleteMatch: (String) -> Unit,
    onCreateMatch: (
        title: String,
        mode: LiveMatchMode,
        visibility: String,
        roundName: String,
        teamAName: String,
        teamBName: String,
        timerSeconds: Long,
        stealAllowed: Boolean,
        preloadStarterPack: Boolean,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    var joinCode by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
    ) {
        // Stunning Studio Broadcast Hero Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)),
        ) {
            Image(
                painter = painterResource(id = R.drawable.bg_abaqira_arena_1798540499448),
                contentDescription = "استوديو حلبة العباقرة",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xAA060C1D),
                                Color(0x55060C1D),
                                Color(0xDD060C1D),
                            ),
                        ),
                    ),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("arena_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ArenaColors.Crimson.copy(alpha = 0.85f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text("صوت مباشر LIVE", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                    }
                }
            }
            Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(18.dp),
            ) {
                Text(
                    "حلبة العباقرة المباشرة",
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    "منافسة حية بين طرفين بإشراف المالك، مؤقت وبازر، صوت مباشر وتحليل فوري",
                    color = ArenaColors.GoldLight,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Join by Code row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = joinCode,
                    onValueChange = { joinCode = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(6) },
                    label = { Text("كود الغرفة (6 أحرف)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = ArenaColors.TextPrimary,
                        unfocusedTextColor = ArenaColors.TextPrimary,
                        focusedBorderColor = ArenaColors.Gold,
                        unfocusedBorderColor = ArenaColors.CardBorder,
                        focusedLabelColor = ArenaColors.GoldLight,
                        unfocusedLabelColor = ArenaColors.TextMuted,
                    ),
                    modifier = Modifier.weight(1f).testTag("arena_join_code_input"),
                )
                Button(
                    onClick = { onJoinByCode(joinCode) },
                    enabled = joinCode.length == 6,
                    colors = ButtonDefaults.buttonColors(containerColor = ArenaColors.TeamA, contentColor = Color(0xFF061021)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(54.dp).testTag("arena_join_code_button"),
                ) {
                    Icon(Icons.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("دخول", fontWeight = FontWeight.Bold)
                }
            }

            if (isAdmin) {
                Button(
                    onClick = { showCreateDialog = true },
                    enabled = !isCreating,
                    colors = ButtonDefaults.buttonColors(containerColor = ArenaColors.Gold, contentColor = Color(0xFF061021)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("arena_create_match_button"),
                ) {
                    if (isCreating) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color(0xFF061021))
                    } else {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("إنشاء مسابقة عباقرة مباشرة جديدة", fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        // Matches List
        when (matchesState) {
            UiState.Loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ArenaColors.Gold)
            }

            is UiState.Error -> Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(matchesState.message, color = ArenaColors.Crimson, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = ArenaColors.Gold, contentColor = Color(0xFF061021)),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("إعادة المحاولة", fontWeight = FontWeight.Bold)
                }
            }

            is UiState.Success -> {
                if (matchesState.data.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = ArenaColors.Gold.copy(alpha = 0.6f), modifier = Modifier.size(64.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("لا توجد حلقات مباشرة حالياً", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            if (isAdmin) "اضغط «إنشاء مسابقة عباقرة» لإطلاق أول مواجهة مباشرة بالصوت!" else "سيعلن المالك قريباً عن موعد المواجهة المباشرة.",
                            color = ArenaColors.TextMuted,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(matchesState.data, key = { it.id }) { m ->
                            LobbyMatchCard(
                                match = m,
                                isAdmin = isAdmin,
                                onOpen = { onSelectMatch(m) },
                                onDelete = { onDeleteMatch(m.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateLiveMatchDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { title, mode, vis, round, a, b, timer, steal, starter ->
                onCreateMatch(title, mode, vis, round, a, b, timer, steal, starter)
                showCreateDialog = false
            },
        )
    }
}

@Composable
private fun LobbyMatchCard(
    match: LiveMatch,
    isAdmin: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val badgeColor = when (match.statusEnum) {
        LiveMatchStatus.LIVE -> ArenaColors.Crimson
        LiveMatchStatus.LOBBY -> ArenaColors.Emerald
        LiveMatchStatus.PAUSED -> ArenaColors.Gold
        LiveMatchStatus.FINISHED -> ArenaColors.TextMuted
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ArenaColors.CardGlass,
        border = BorderStroke(1.dp, if (match.statusEnum == LiveMatchStatus.LIVE) ArenaColors.Crimson.copy(alpha = 0.7f) else ArenaColors.CardBorder),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen).testTag("arena_match_card_${match.joinCode}"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = RoundedCornerShape(8.dp), color = badgeColor.copy(alpha = 0.2f)) {
                    Text(
                        match.statusEnum.labelAr,
                        color = badgeColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(shape = RoundedCornerShape(8.dp), color = ArenaColors.StageDeep) {
                        Text(
                            "كود: ${match.joinCode}",
                            color = ArenaColors.GoldLight,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    if (isAdmin) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف", tint = ArenaColors.Crimson, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Text(match.title, color = ArenaColors.TextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
            Text(
                "${match.modeEnum.labelAr} • ${match.roundName} • ${match.questionCount} سؤال • المالك: ${match.hostName}",
                color = ArenaColors.TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
            ScoreTugOfWarBar(
                teamAName = match.teamAName,
                teamAScore = match.teamAScore,
                teamBName = match.teamBName,
                teamBScore = match.teamBScore,
            )
        }
    }
}

@Composable
private fun LiveArenaMatchRoom(
    viewModel: LiveMatchViewModel,
    match: LiveMatch,
    questions: List<LiveMatchQuestion>,
    messages: List<LiveMatchMessage>,
    voicePackets: List<LiveVoicePacket>,
    analytics: LiveMatchAnalytics?,
    isJudging: Boolean,
    classicCompetitions: List<Competition>,
    onLoadClassicQuestions: suspend (String) -> List<CompetitionQuestion>,
    currentUserId: String,
    displayName: String,
    isAdmin: Boolean,
    onLeave: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    var isMicOn by remember { mutableStateOf(false) }
    var localLevel by remember { mutableIntStateOf(0) }
    var speakerphoneOn by remember { mutableStateOf(true) }
    var outputMuted by remember { mutableStateOf(false) }
    var sfxEnabled by remember { mutableStateOf(true) }
    var showHint by remember { mutableStateOf(false) }
    var remainingSec by remember { mutableIntStateOf(match.timerSecondsPerQuestion.toInt()) }

    val myTeam = match.teamOfUser(currentUserId)
    val myRole = when {
        isAdmin -> "HOST"
        myTeam == "A" -> "TEAM_A"
        myTeam == "B" -> "TEAM_B"
        else -> "SPECTATOR"
    }
    // Strict voice role: only HOST, TEAM_A, or TEAM_B ever transmit packets; spectators remain listen-only.
    val voiceRole = if (myRole == "SPECTATOR") null else myRole

    val toneGen = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75) }.getOrNull()
    }
    DisposableEffect(toneGen) {
        onDispose { runCatching { toneGen?.release() } }
    }

    val playedPacketIds = remember(match.id) { linkedSetOf<String>() }
    val voiceInitialized = remember(match.id) { mutableStateOf(false) }
    val voiceEngine = remember(match.id) {
        LiveVoiceEngine(
            context = context,
            onPacketEncoded = { seq, b64, level ->
                val activeRole = voiceRole
                if (activeRole != null) {
                    viewModel.sendVoicePacket(displayName, activeRole, seq, b64, level)
                }
            },
            onLocalLevelChanged = { lvl -> localLevel = lvl },
            onError = { err ->
                scope.launch {
                    isMicOn = false
                    onNotify(err)
                }
            },
        )
    }

    // Lifecycle cleanup
    DisposableEffect(voiceEngine) {
        voiceEngine.startPlaybackLoop()
        onDispose {
            viewModel.releaseMicIndicator()
            voiceEngine.release()
        }
    }

    // Stop mic automatically if host revokes permission
    LaunchedEffect(match.voiceEnabled, match.voiceMode, match.mutedUids, match.buzzedByUid, myTeam) {
        if (isMicOn && !match.canUserSpeak(currentUserId, isAdmin)) {
            voiceEngine.stopRecording()
            isMicOn = false
            viewModel.releaseMicIndicator()
            onNotify("تم كتم الميكروفون.")
        }
    }

    // Clock-skew-safe real-time voice playback: seed existing packets once, then play every newly added packet immediately.
    LaunchedEffect(voicePackets) {
        if (!voiceInitialized.value) {
            voicePackets.forEach { pkt ->
                if (pkt.id.isNotBlank()) playedPacketIds.add(pkt.id)
            }
            voiceInitialized.value = true
            return@LaunchedEffect
        }
        voicePackets.forEach { pkt ->
            if (pkt.id.isNotBlank() && playedPacketIds.add(pkt.id)) {
                if (pkt.senderId != currentUserId) {
                    voiceEngine.enqueueRemotePacket(pkt.audioBase64)
                }
            }
        }
        if (playedPacketIds.size > 160) {
            val iter = playedPacketIds.iterator()
            repeat(60) { if (iter.hasNext()) { iter.next(); iter.remove() } }
        }
    }

    // Studio SFX + haptics for buzzer & answer reveal
    LaunchedEffect(match.buzzedTeam, match.buzzedAtMs) {
        if (match.buzzedTeam != "NONE" && match.buzzedAtMs > 0L) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            if (sfxEnabled) runCatching { toneGen?.startTone(ToneGenerator.TONE_PROP_BEEP2, 180) }
        }
    }
    LaunchedEffect(match.phase) {
        if (match.phaseEnum == LiveMatchPhase.REVEALED && sfxEnabled) {
            runCatching { toneGen?.startTone(ToneGenerator.TONE_PROP_ACK, 200) }
        }
    }

    // Synchronized countdown ticker + final 5-second beep cue
    var lastBeepSec by remember(match.currentQuestionIndex) { mutableIntStateOf(-1) }
    LaunchedEffect(match.timerRunning, match.timerEndsAtMs, match.timerPausedRemainingSec, match.timerSecondsPerQuestion, sfxEnabled) {
        if (match.timerRunning && match.timerEndsAtMs > 0L) {
            while (true) {
                val left = ((match.timerEndsAtMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
                remainingSec = left
                if (sfxEnabled && left in 1..5 && left != lastBeepSec) {
                    lastBeepSec = left
                    runCatching { toneGen?.startTone(ToneGenerator.TONE_PROP_BEEP, 90) }
                }
                if (left <= 0) break
                delay(250L)
            }
        } else if (match.timerPausedRemainingSec > 0L) {
            remainingSec = match.timerPausedRemainingSec.toInt()
        } else {
            remainingSec = match.timerSecondsPerQuestion.toInt()
        }
    }

    LaunchedEffect(match.currentQuestionIndex) {
        showHint = false
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (voiceEngine.startRecording()) {
                isMicOn = true
                onNotify("الميكروفون المباشر شغال الآن!")
            }
        } else {
            onNotify("يرجى السماح بإذن الميكروفون لاستخدام الصوت المباشر.")
        }
    }

    val toggleMic = {
        if (isMicOn) {
            voiceEngine.stopRecording()
            isMicOn = false
            viewModel.releaseMicIndicator()
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                if (voiceEngine.startRecording()) {
                    isMicOn = true
                }
            } else {
                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val tabs = if (isAdmin) listOf("الحلبة", "التحليل", "الدردشة", "المالك") else listOf("الحلبة", "التحليل", "الدردشة")

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 780.dp),
    ) {
        // Header
        Surface(color = ArenaColors.StageDeep.copy(alpha = 0.92f)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onLeave) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع للقائمة", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(match.title, color = ArenaColors.TextPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (match.hostPresent) {
                            Icon(Icons.Filled.Verified, contentDescription = "المالك حاضر", tint = ArenaColors.Gold, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        "${match.roundName} • ${match.statusEnum.labelAr}",
                        color = ArenaColors.GoldLight,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
                IconButton(onClick = { sfxEnabled = !sfxEnabled }) {
                    Icon(
                        imageVector = if (sfxEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                        contentDescription = if (sfxEnabled) "كتم المؤثرات الصوتية" else "تشغيل المؤثرات الصوتية",
                        tint = if (sfxEnabled) ArenaColors.GoldLight else ArenaColors.TextMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ArenaColors.CardGlass,
                    border = BorderStroke(1.dp, ArenaColors.Gold.copy(alpha = 0.5f)),
                    modifier = Modifier.clickable {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("joinCode", match.joinCode))
                        onNotify("تم نسخ كود الغرفة: ${match.joinCode}")
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(match.joinCode, color = ArenaColors.GoldLight, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                        Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ الكود", tint = ArenaColors.Gold, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }

        // Tabs
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = ArenaColors.StageDeep,
            contentColor = ArenaColors.GoldLight,
            indicator = { positions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(positions[selectedTab]),
                    color = ArenaColors.Gold,
                )
            },
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = {
                        Text(
                            label,
                            color = if (selectedTab == idx) ArenaColors.GoldLight else ArenaColors.TextMuted,
                            fontWeight = if (selectedTab == idx) FontWeight.Black else FontWeight.Medium,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                )
            }
        }

        // Content + Sticky Voice Dock
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                0 -> LiveStageTab(
                    match = match,
                    questions = questions,
                    currentUserId = currentUserId,
                    myTeam = myTeam,
                    remainingSec = remainingSec,
                    showHint = showHint,
                    onToggleHint = { showHint = !showHint },
                    onJoinTeam = { team -> viewModel.joinTeam(team, displayName) },
                    onLeaveTeam = { viewModel.leaveTeam() },
                    onPressBuzzer = { viewModel.pressBuzzer(displayName) },
                    onSubmitOption = { opt -> viewModel.submitTeamOption(opt) },
                )

                1 -> LiveArenaAnalyticsTab(match = match, analytics = analytics)

                2 -> LiveStageChatTab(
                    messages = messages,
                    myRole = myRole,
                    onSend = { text -> viewModel.sendMessage(displayName, myRole, text) },
                )

                3 -> if (isAdmin) {
                    LiveArenaHostTab(
                        match = match,
                        questions = questions,
                        remainingSec = remainingSec,
                        isJudging = isJudging,
                        classicCompetitions = classicCompetitions,
                        onOpenQuestion = { viewModel.hostOpenQuestion(it) },
                        onPauseTimer = { viewModel.hostPauseTimer(it) },
                        onResumeTimer = { viewModel.hostResumeTimer(it) },
                        onExtendTimer = { viewModel.hostExtendTimer(it) },
                        onResetBuzzer = { viewModel.hostResetBuzzer(15L) },
                        onRevealAnswer = { viewModel.hostRevealAnswer() },
                        onJudgeTeam = { team, correct, steal -> viewModel.hostJudgeTeam(team, correct, isSteal = steal) },
                        onAdjustScore = { team, delta -> viewModel.hostAdjustRawScore(team, delta) },
                        onFinishMatch = { viewModel.hostFinishMatch() },
                        onToggleVoice = { viewModel.hostToggleVoiceEnabled(it) },
                        onSetVoiceMode = { viewModel.hostSetVoiceMode(it) },
                        onToggleMuteUser = { viewModel.hostToggleMuteUser(it) },
                        onKickPlayer = { uid, team, name -> viewModel.hostKickPlayer(uid, team, name) },
                        onRenameTeams = { a, b, r -> viewModel.hostRenameTeams(a, b, r) },
                        onToggleAllowLateJoin = { viewModel.hostToggleAllowLateJoin(it) },
                        onToggleStealAllowed = { viewModel.hostToggleStealAllowed(it) },
                        onImportClassicCompetition = { comp ->
                            scope.launch {
                                val imported = onLoadClassicQuestions(comp.id)
                                viewModel.importClassicCompetitionQuestions(
                                    sourceTitle = comp.subject.ifBlank { comp.title },
                                    sourceQuestions = imported,
                                    defaultTimeSeconds = match.timerSecondsPerQuestion,
                                )
                            }
                        },
                        onLoadStarterPack = { viewModel.loadStarterPack() },
                        onAddQuestion = { viewModel.addQuestion(it) },
                        onBulkImport = { raw, cat, diff -> viewModel.parseAndImportBulk(raw, cat, diff) },
                        onDeleteQuestion = { viewModel.deleteQuestion(it) },
                    )
                }
            }

            LiveVoiceStudioDock(
                match = match,
                currentUserId = currentUserId,
                isAdmin = isAdmin,
                isMicOn = isMicOn,
                localLevel = localLevel,
                speakerphoneOn = speakerphoneOn,
                outputMuted = outputMuted,
                onToggleMic = toggleMic,
                onToggleSpeakerphone = {
                    speakerphoneOn = !speakerphoneOn
                    voiceEngine.setSpeakerphone(speakerphoneOn)
                },
                onToggleOutputMute = {
                    outputMuted = !outputMuted
                    voiceEngine.setOutputMuted(outputMuted)
                },
                onHostChangeVoiceMode = { viewModel.hostSetVoiceMode(it) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun LiveStageTab(
    match: LiveMatch,
    questions: List<LiveMatchQuestion>,
    currentUserId: String,
    myTeam: String,
    remainingSec: Int,
    showHint: Boolean,
    onToggleHint: () -> Unit,
    onJoinTeam: (String) -> Unit,
    onLeaveTeam: () -> Unit,
    onPressBuzzer: () -> Unit,
    onSubmitOption: (Int) -> Unit,
) {
    val curIdx = match.currentQuestionIndex.toInt()
    val currentQ = questions.getOrNull(curIdx)
    val canJoin = myTeam == "NONE" && (match.statusEnum == LiveMatchStatus.LOBBY || match.allowLateJoin)
    val remoteSpeakerActive = (System.currentTimeMillis() - match.activeSpeakerUpdatedAtMs) < 3500L

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Two-Side Podiums + Center Timer Ring
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ArenaTeamPodiumCard(
                        teamLabel = "A",
                        teamName = match.teamAName,
                        score = match.teamAScore,
                        streak = match.teamAStreak,
                        memberNames = match.teamAMemberNames,
                        captainName = match.teamACaptainName,
                        accentColor = ArenaColors.TeamA,
                        deepColor = ArenaColors.TeamADeep,
                        isMyTeam = myTeam == "A",
                        isBuzzed = match.buzzedTeam == "A",
                        isSpeaking = remoteSpeakerActive && match.activeSpeakerRole == "TEAM_A",
                        canJoin = canJoin,
                        onJoinClick = { onJoinTeam("A") },
                        modifier = Modifier.weight(1f),
                    )
                    StudioTimerRing(
                        remainingSeconds = remainingSec,
                        totalSeconds = match.timerSecondsPerQuestion.toInt(),
                        running = match.timerRunning,
                        size = 82.dp,
                    )
                    ArenaTeamPodiumCard(
                        teamLabel = "B",
                        teamName = match.teamBName,
                        score = match.teamBScore,
                        streak = match.teamBStreak,
                        memberNames = match.teamBMemberNames,
                        captainName = match.teamBCaptainName,
                        accentColor = ArenaColors.TeamB,
                        deepColor = ArenaColors.TeamBDeep,
                        isMyTeam = myTeam == "B",
                        isBuzzed = match.buzzedTeam == "B",
                        isSpeaking = remoteSpeakerActive && match.activeSpeakerRole == "TEAM_B",
                        canJoin = canJoin,
                        onJoinClick = { onJoinTeam("B") },
                        modifier = Modifier.weight(1f),
                    )
                }
                ScoreTugOfWarBar(
                    teamAName = match.teamAName,
                    teamAScore = match.teamAScore,
                    teamBName = match.teamBName,
                    teamBScore = match.teamBScore,
                )
                if (myTeam != "NONE" && match.statusEnum == LiveMatchStatus.LOBBY) {
                    TextButton(
                        onClick = onLeaveTeam,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = ArenaColors.TextMuted, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("مغادرة الفريق / تبديل الفريق", color = ArenaColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Buzzer Alert Banner
        if (match.buzzedTeam != "NONE") {
            item {
                val accent = if (match.buzzedTeam == "A") ArenaColors.TeamA else ArenaColors.TeamB
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = accent.copy(alpha = 0.2f),
                    border = BorderStroke(1.5.dp, ArenaColors.Gold),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, tint = ArenaColors.Gold, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "⚡ ${match.buzzedByName.ifBlank { if (match.buzzedTeam == "A") match.teamAName else match.teamBName }} ضغط البازر أولاً!",
                            color = ArenaColors.GoldLight,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
        }

        // Live Question Stage Card
        item {
            if (currentQ == null || match.phaseEnum == LiveMatchPhase.WAITING) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = ArenaColors.CardGlass,
                    border = BorderStroke(1.dp, ArenaColors.CardBorder),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Groups, contentDescription = null, tint = ArenaColors.Gold, modifier = Modifier.size(44.dp))
                        Text(
                            "بانتظار إشارة المالك لبدء الجولة",
                            color = ArenaColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            "اختر فريقك بالأعلى وجرّب الميكروفون المباشر بالأسفل استعداداً للسؤال الأول!",
                            color = ArenaColors.TextMuted,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                val revealed = match.phaseEnum == LiveMatchPhase.REVEALED || match.statusEnum == LiveMatchStatus.FINISHED
                val mySelected = when (myTeam) {
                    "A" -> match.teamASelectedOption.toInt()
                    "B" -> match.teamBSelectedOption.toInt()
                    else -> -1
                }
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = ArenaColors.CardGlass,
                    border = BorderStroke(1.5.dp, ArenaColors.Gold.copy(alpha = 0.65f)),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(shape = RoundedCornerShape(8.dp), color = ArenaColors.Gold.copy(alpha = 0.2f)) {
                                Text(
                                    "سؤال ${curIdx + 1}/${questions.size} • ${currentQ.category}",
                                    color = ArenaColors.GoldLight,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            Text(
                                "${currentQ.difficultyEnum.labelAr} • ${currentQ.points} ن",
                                color = ArenaColors.Emerald,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                            )
                        }

                        Text(
                            text = currentQ.questionText,
                            color = ArenaColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 26.sp,
                        )

                        if (currentQ.hint.isNotBlank()) {
                            TextButton(onClick = onToggleHint) {
                                Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = ArenaColors.Gold, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (showHint) currentQ.hint else "إظهار تلميح", color = ArenaColors.GoldLight, style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        if (currentQ.typeEnum == LiveQuestionType.ORAL_BUZZER) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ArenaColors.StageDeep,
                                border = BorderStroke(1.dp, ArenaColors.CardBorder),
                            ) {
                                Text(
                                    text = if (revealed) "الإجابة النموذجية: ${currentQ.oralAnswer}" else "🎤 سؤال شفهي مباشر — اضغط البازر وأجب بالمايك!",
                                    color = if (revealed) ArenaColors.Emerald else ArenaColors.GoldLight,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        } else {
                            currentQ.options.forEachIndexed { idx, optText ->
                                val isCorrect = revealed && idx == currentQ.correctIndex.toInt()
                                val isSelected = idx == mySelected
                                val optBorder = when {
                                    isCorrect -> ArenaColors.Emerald
                                    isSelected -> ArenaColors.Gold
                                    else -> ArenaColors.CardBorder
                                }
                                val optBg = when {
                                    isCorrect -> ArenaColors.Emerald.copy(alpha = 0.2f)
                                    isSelected -> ArenaColors.Gold.copy(alpha = 0.16f)
                                    else -> ArenaColors.StageDeep.copy(alpha = 0.75f)
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = optBg,
                                    border = BorderStroke(1.dp, optBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(
                                            enabled = !revealed && myTeam != "NONE" && mySelected == -1 && match.statusEnum == LiveMatchStatus.LIVE,
                                            onClick = { onSubmitOption(idx) },
                                        ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text("${idx + 1}", color = if (isCorrect) ArenaColors.Emerald else ArenaColors.GoldLight, fontWeight = FontWeight.Black)
                                        Text(optText, color = ArenaColors.TextPrimary, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                        if (isCorrect) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ArenaColors.Emerald, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = revealed && currentQ.explanation.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ArenaColors.Emerald.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, ArenaColors.Emerald.copy(alpha = 0.4f)),
                            ) {
                                Text(
                                    "💡 التفسير: ${currentQ.explanation}",
                                    color = ArenaColors.TextPrimary,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Giant Studio BUZZER button for players
        if (myTeam != "NONE" && match.statusEnum == LiveMatchStatus.LIVE && match.phaseEnum == LiveMatchPhase.QUESTION_OPEN && match.buzzerOpen) {
            item {
                Button(
                    onClick = onPressBuzzer,
                    colors = ButtonDefaults.buttonColors(containerColor = ArenaColors.Gold, contentColor = Color(0xFF0A1224)),
                    shape = RoundedCornerShape(22.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 10.dp),
                    modifier = Modifier.fillMaxWidth().height(64.dp).testTag("arena_buzzer_button"),
                ) {
                    Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("اضغط البازر الآن!", fontSize = 20.sp, fontWeight = FontWeight.Black)
                }
            }
        }

        item { Spacer(Modifier.height(110.dp)) }
    }
}

@Composable
private fun LiveStageChatTab(
    messages: List<LiveMatchMessage>,
    myRole: String,
    onSend: (String) -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().padding(bottom = 112.dp)) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (messages.isEmpty()) {
                item {
                    Text(
                        "شجّع فريقك أو اكتب تعليقك المباشر هنا!",
                        color = ArenaColors.TextMuted,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            items(messages, key = { it.id }) { msg ->
                val accent = when (msg.senderRole) {
                    "HOST" -> ArenaColors.Gold
                    "TEAM_A" -> ArenaColors.TeamA
                    "TEAM_B" -> ArenaColors.TeamB
                    else -> ArenaColors.TextMuted
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ArenaColors.CardGlass,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                        Text(msg.senderName, color = accent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                        Text(msg.text, color = ArenaColors.TextPrimary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("اكتب رسالة مباشرة...") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = ArenaColors.TextPrimary,
                    unfocusedTextColor = ArenaColors.TextPrimary,
                    focusedBorderColor = ArenaColors.Gold,
                    unfocusedBorderColor = ArenaColors.CardBorder,
                ),
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    val clean = draft.trim()
                    if (clean.isNotEmpty()) {
                        onSend(clean)
                        draft = ""
                    }
                },
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال", tint = ArenaColors.Gold)
            }
        }
    }
}

@Composable
private fun CreateLiveMatchDialog(
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        mode: LiveMatchMode,
        visibility: String,
        roundName: String,
        teamAName: String,
        teamBName: String,
        timerSeconds: Long,
        stealAllowed: Boolean,
        preloadStarterPack: Boolean,
    ) -> Unit,
) {
    var title by remember { mutableStateOf("نهائي العباقرة المباشر") }
    var mode by remember { mutableStateOf(LiveMatchMode.TEAM) }
    var visibility by remember { mutableStateOf("PUBLIC") }
    var roundName by remember { mutableStateOf("الجولة الأولى: تحدي المعرفة") }
    var teamAName by remember { mutableStateOf("فريق النجوم") }
    var teamBName by remember { mutableStateOf("فريق الصقور") }
    var timerSec by remember { mutableStateOf("25") }
    var stealAllowed by remember { mutableStateOf(true) }
    var preloadPack by remember { mutableStateOf(true) }

    val colors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = ArenaColors.TextPrimary,
        unfocusedTextColor = ArenaColors.TextPrimary,
        focusedBorderColor = ArenaColors.Gold,
        unfocusedBorderColor = ArenaColors.CardBorder,
        focusedLabelColor = ArenaColors.GoldLight,
        unfocusedLabelColor = ArenaColors.TextMuted,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ArenaColors.StageMid,
        title = { Text("إنشاء حلبة عباقرة جديدة", color = ArenaColors.TextPrimary, fontWeight = FontWeight.Black) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("اسم المسابقة") }, colors = colors, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LiveMatchMode.entries) { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.labelAr, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = teamAName, onValueChange = { teamAName = it }, label = { Text("الفريق الأول") }, colors = colors, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = teamBName, onValueChange = { teamBName = it }, label = { Text("الفريق الثاني") }, colors = colors, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = roundName, onValueChange = { roundName = it }, label = { Text("اسم الجولة") }, colors = colors, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = timerSec, onValueChange = { timerSec = it.filter(Char::isDigit) }, label = { Text("ثواني المؤقت لكل سؤال") }, colors = colors, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("تحميل حزمة العباقرة الجاهزة (16 سؤال)", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = preloadPack, onCheckedChange = { preloadPack = it })
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("السماح بخطف السؤال عند الخطأ", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = stealAllowed, onCheckedChange = { stealAllowed = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        title,
                        mode,
                        visibility,
                        roundName,
                        teamAName,
                        teamBName,
                        (timerSec.toLongOrNull() ?: 25L).coerceIn(5L, 180L),
                        stealAllowed,
                        preloadPack,
                    )
                },
                enabled = title.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = ArenaColors.Gold, contentColor = Color(0xFF061021)),
            ) {
                Text("إنشاء الحلبة", fontWeight = FontWeight.Black)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", color = ArenaColors.TextMuted) } },
    )
}
