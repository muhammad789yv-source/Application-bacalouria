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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AudienceReaction
import com.example.data.Competition
import com.example.data.CompetitionQuestion
import com.example.data.LiveAudienceMember
import com.example.data.LiveExtraTeam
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
import com.example.ui.components.QuestionHeaderImage
import com.example.ui.viewmodel.LiveMatchViewModel
import com.example.utils.LiveVoiceEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class NewLiveMatchConfig(
    val title: String,
    val mode: LiveMatchMode,
    val visibility: String,
    val roundName: String,
    val teamAName: String,
    val teamBName: String,
    val teamCName: String,
    val teamDName: String,
    val teamCount: Int,
    val maxPlayersPerTeam: Int,
    val maxSpectators: Int,
    val audienceEnabled: Boolean,
    val audienceChatEnabled: Boolean,
    val timerSeconds: Long,
    val stealAllowed: Boolean,
    val preloadStarterPack: Boolean,
)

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
    extraTeams: List<LiveExtraTeam> = emptyList(),
    audience: List<LiveAudienceMember> = emptyList(),
    isJudging: Boolean = false,
    classicCompetitions: List<Competition> = emptyList(),
    onLoadClassicQuestions: suspend (String) -> List<CompetitionQuestion> = { emptyList() },
    currentUserId: String,
    displayName: String,
    isAdmin: Boolean,
    activeMatchId: String? = null,
    isLoadingActiveMatch: Boolean = false,
    activeMatchError: String? = null,
    snackbarMessage: String? = null,
    onClearSnackbar: () -> Unit = {},
    onClose: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    BackHandler {
        if (activeMatch != null || !activeMatchId.isNullOrBlank()) {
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
        when {
            activeMatch != null -> {
                LiveArenaMatchRoom(
                    modifier = Modifier.align(Alignment.TopCenter),
                    viewModel = viewModel,
                    match = activeMatch,
                    questions = questions,
                    messages = messages,
                    voicePackets = voicePackets,
                    extraTeams = extraTeams,
                    audience = audience,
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

            !activeMatchId.isNullOrBlank() && (isLoadingActiveMatch || activeMatchError != null) -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 460.dp)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (isLoadingActiveMatch && activeMatchError == null) {
                        CircularProgressIndicator(color = ArenaColors.Gold)
                        Text(
                            "جاري فتح غرفة المسابقة...",
                            color = ArenaColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = ArenaColors.CardGlass,
                            border = BorderStroke(1.dp, ArenaColors.Crimson.copy(alpha = 0.7f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    activeMatchError ?: "تعذر فتح غرفة المسابقة حالياً.",
                                    color = ArenaColors.TextPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { viewModel.retryActiveMatch() },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ArenaColors.Gold,
                                            contentColor = Color(0xFF061021),
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("إعادة المحاولة", fontWeight = FontWeight.Bold)
                                    }
                                    TextButton(
                                        onClick = { viewModel.selectMatch(null) },
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Text("رجوع للقائمة", color = ArenaColors.TextMuted, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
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
                    onCreateMatch = { cfg ->
                        viewModel.createMatch(
                            title = cfg.title,
                            hostName = displayName,
                            mode = cfg.mode,
                            visibility = cfg.visibility,
                            roundName = cfg.roundName,
                            teamAName = cfg.teamAName,
                            teamBName = cfg.teamBName,
                            teamCName = cfg.teamCName,
                            teamDName = cfg.teamDName,
                            teamCount = cfg.teamCount,
                            maxPlayersPerTeam = cfg.maxPlayersPerTeam,
                            maxSpectators = cfg.maxSpectators,
                            audienceEnabled = cfg.audienceEnabled,
                            audienceChatEnabled = cfg.audienceChatEnabled,
                            timerSeconds = cfg.timerSeconds,
                            stealAllowed = cfg.stealAllowed,
                            preloadStarterPack = cfg.preloadStarterPack,
                        )
                    },
                )
            }
        }

        // Inline toast/snackbar so every error or confirmation inside the full-screen arena is visible!
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp, start = 14.dp, end = 14.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = ArenaColors.StageMid,
                contentColor = ArenaColors.GoldLight,
                shape = RoundedCornerShape(14.dp),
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
    onCreateMatch: (NewLiveMatchConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    var joinCode by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
    ) {
        // Studio Broadcast Hero Banner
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
                            listOf(Color(0xAA060C1D), Color(0x55060C1D), Color(0xE0060C1D)),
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
                    color = ArenaColors.Crimson.copy(alpha = 0.88f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        PulsingLiveDot(color = Color.White, size = 7.dp)
                        Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text("بث مباشر LIVE", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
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
                    "حتى 4 فرق • جمهور وتصويت حي • تفاعلات وصوت مباشر • وسائل مساعدة",
                    color = ArenaColors.GoldLight,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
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
                        Text("إنشاء حلبة عباقرة جديدة (فرق + جمهور)", fontWeight = FontWeight.Black)
                    }
                }
            }
        }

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
                            if (isAdmin) "اضغط «إنشاء حلبة عباقرة» لإطلاق مواجهة حية مع جمهور ووسائل مساعدة!" else "سيعلن المالك قريباً عن موعد المواجهة المباشرة.",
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
            onCreate = { cfg ->
                onCreateMatch(cfg)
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(shape = RoundedCornerShape(8.dp), color = badgeColor.copy(alpha = 0.2f)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (match.statusEnum == LiveMatchStatus.LIVE) {
                                PulsingLiveDot(color = ArenaColors.Crimson, size = 6.dp)
                            }
                            Text(
                                match.statusEnum.labelAr,
                                color = badgeColor,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                    Surface(shape = RoundedCornerShape(8.dp), color = ArenaColors.TeamA.copy(alpha = 0.14f)) {
                        Text(
                            "${match.safeTeamCount} فرق • ${match.safeMaxPlayersPerTeam}/فريق",
                            color = ArenaColors.TeamA,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                    if (match.audienceEnabled) {
                        Surface(shape = RoundedCornerShape(8.dp), color = ArenaColors.Gold.copy(alpha = 0.14f)) {
                            Text(
                                "👁 جمهور",
                                color = ArenaColors.GoldLight,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(shape = RoundedCornerShape(8.dp), color = ArenaColors.StageDeep) {
                        Text(
                            match.joinCode,
                            color = ArenaColors.GoldLight,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    if (isAdmin) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف المسابقة", tint = ArenaColors.Crimson, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Text(match.title, color = ArenaColors.TextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
            Text(
                "${match.roundName} • ${match.questionCount} سؤال • المالك: ${match.hostName}",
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
    extraTeams: List<LiveExtraTeam>,
    audience: List<LiveAudienceMember>,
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

    val myTeam = match.teamOfUser(currentUserId, extraTeams)
    val myRole = when {
        isAdmin -> "HOST"
        myTeam in listOf("A", "B", "C", "D") -> "TEAM_$myTeam"
        else -> "SPECTATOR"
    }
    val voiceRole = if (myRole == "SPECTATOR") null else myRole

    // Register audience presence when entering match room (and clean up the exact room on leave)
    val audienceMatchId = match.id
    LaunchedEffect(audienceMatchId, match.audienceEnabled, match.createdAt) {
        if (audienceMatchId.isNotBlank() && match.audienceEnabled && match.createdAt != null) {
            viewModel.joinAsAudiencePresence(audienceMatchId, displayName)
        }
    }
    DisposableEffect(audienceMatchId) {
        onDispose {
            if (audienceMatchId.isNotBlank()) {
                viewModel.leaveAudiencePresence(audienceMatchId)
            }
        }
    }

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

    DisposableEffect(voiceEngine) {
        voiceEngine.startPlaybackLoop()
        onDispose {
            viewModel.releaseMicIndicator()
            voiceEngine.release()
        }
    }

    LaunchedEffect(match.voiceEnabled, match.voiceMode, match.mutedUids, match.buzzedByUid, myTeam, extraTeams) {
        if (isMicOn && !match.canUserSpeak(currentUserId, isAdmin, extraTeams)) {
            voiceEngine.stopRecording()
            isMicOn = false
            viewModel.releaseMicIndicator()
            onNotify("تم كتم الميكروفون.")
        }
    }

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
                if (voiceEngine.startRecording()) isMicOn = true
            } else {
                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val tabs = if (isAdmin) {
        listOf("المسرح", "الجمهور", "التحليل", "المالك")
    } else {
        listOf("المسرح", "الجمهور", "التحليل")
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 780.dp),
    ) {
        // Upgraded Studio Header with Pulsing LIVE dot + Viewer Counter
        Surface(color = ArenaColors.StageDeep.copy(alpha = 0.94f)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onLeave) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع للقائمة", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (match.statusEnum == LiveMatchStatus.LIVE) {
                            PulsingLiveDot(color = ArenaColors.Crimson, size = 7.dp)
                        }
                        Text(match.title, color = ArenaColors.TextPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (match.hostPresent) {
                            Icon(Icons.Filled.Verified, contentDescription = "المالك حاضر", tint = ArenaColors.Gold, modifier = Modifier.size(15.dp))
                        }
                    }
                    Text(
                        "${match.roundName} • ${match.safeTeamCount} فرق",
                        color = ArenaColors.GoldLight,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (match.audienceEnabled) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ArenaColors.CardGlass,
                        border = BorderStroke(1.dp, ArenaColors.CardBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(Icons.Filled.Visibility, contentDescription = "عدد المشاهدين", tint = ArenaColors.TeamA, modifier = Modifier.size(13.dp))
                            Text("${audience.size}", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                }
                IconButton(onClick = { sfxEnabled = !sfxEnabled }) {
                    Icon(
                        imageVector = if (sfxEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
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
                            maxLines = 1,
                        )
                    },
                )
            }
        }

        // Content + Floating Reactions + Sticky Voice Dock
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                0 -> LiveStageTab(
                    match = match,
                    questions = questions,
                    extraTeams = extraTeams,
                    audience = audience,
                    currentUserId = currentUserId,
                    myTeam = myTeam,
                    remainingSec = remainingSec,
                    showHint = showHint,
                    onToggleHint = { showHint = !showHint },
                    onJoinTeam = { team -> viewModel.joinTeam(team, displayName) },
                    onLeaveTeam = { viewModel.leaveTeam() },
                    onPressBuzzer = { viewModel.pressBuzzer(displayName) },
                    onSubmitOption = { opt -> viewModel.submitTeamOption(opt) },
                    onVoteAudiencePoll = { opt -> viewModel.submitAudiencePollVote(displayName, opt) },
                    onSendReaction = { rx -> viewModel.sendReaction(displayName, rx) },
                )

                1 -> LiveArenaAudienceTab(
                    match = match,
                    extraTeams = extraTeams,
                    audience = audience,
                    messages = messages,
                    currentUserId = currentUserId,
                    myRole = myRole,
                    isAdmin = isAdmin,
                    onSelectCheeringTeam = { key -> viewModel.setCheeringTeam(displayName, key) },
                    onSendReaction = { rx -> viewModel.sendReaction(displayName, rx) },
                    onSendMessage = { text -> viewModel.sendMessage(displayName, myRole, text) },
                )

                2 -> LiveArenaAnalyticsTab(
                    match = match,
                    analytics = analytics,
                    extraTeams = extraTeams,
                    audience = audience,
                )

                3 -> if (isAdmin) {
                    LiveArenaHostTab(
                        match = match,
                        questions = questions,
                        remainingSec = remainingSec,
                        extraTeams = extraTeams,
                        audience = audience,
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
                        onPromoteAudience = { uid, name, team -> viewModel.hostPromoteAudience(uid, name, team) },
                        onKickAudience = { uid, name -> viewModel.hostKickAudience(uid, name) },
                        onRenameTeams = { a, b, r, c, d -> viewModel.hostRenameTeams(a, b, r, c, d) },
                        onUpdateRoomCapacity = { tc, mp, ms, ae, ace -> viewModel.hostUpdateRoomCapacity(tc, mp, ms, ae, ace) },
                        onTriggerFiftyFifty = { viewModel.hostTriggerFiftyFifty() },
                        onToggleAudiencePoll = { viewModel.hostToggleAudiencePoll(it) },
                        onToggleDoublePoints = { viewModel.hostToggleDoublePoints(it) },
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
                        onNotify = onNotify,
                    )
                }
            }

            if (match.audienceEnabled && (selectedTab == 0 || selectedTab == 1)) {
                FloatingReactionOverlay(
                    audience = audience,
                    modifier = Modifier.matchParentSize(),
                )
            }

            LiveVoiceStudioDock(
                match = match,
                extraTeams = extraTeams,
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
    extraTeams: List<LiveExtraTeam>,
    audience: List<LiveAudienceMember>,
    currentUserId: String,
    myTeam: String,
    remainingSec: Int,
    showHint: Boolean,
    onToggleHint: () -> Unit,
    onJoinTeam: (String) -> Unit,
    onLeaveTeam: () -> Unit,
    onPressBuzzer: () -> Unit,
    onSubmitOption: (Int) -> Unit,
    onVoteAudiencePoll: (Int) -> Unit,
    onSendReaction: (AudienceReaction) -> Unit,
) {
    val curIdx = match.currentQuestionIndex.toInt()
    val currentQ = questions.getOrNull(curIdx)
    val slots = remember(match, extraTeams) { match.allTeamSlots(extraTeams) }
    val canJoin = myTeam == "NONE" && (match.statusEnum == LiveMatchStatus.LOBBY || match.allowLateJoin)
    val remoteSpeakerActive = (System.currentTimeMillis() - match.activeSpeakerUpdatedAtMs) < 3500L
    val pollActiveNow = match.audiencePollActive && match.audiencePollQuestionIndex == match.currentQuestionIndex
    val pollVotes = remember(audience, match.currentQuestionIndex) {
        audience.filter { it.pollQuestionIndex == match.currentQuestionIndex && it.pollOption >= 0L }
    }
    val myPollVote = remember(audience, currentUserId, match.currentQuestionIndex) {
        audience.firstOrNull { it.uid == currentUserId && it.pollQuestionIndex == match.currentQuestionIndex }?.pollOption?.toInt() ?: -1
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Golden Double Points Round Banner
        if (match.doublePointsActive) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.5.dp, ArenaColors.Gold),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(Color(0xFF5A3706), Color(0xFF8C5809), Color(0xFF5A3706))))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, tint = ArenaColors.GoldLight, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "🔥 الجولة الذهبية — جميع النقاط مضاعفة ×2!",
                            color = ArenaColors.GoldLight,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
        }

        // Dynamic Podiums: Classic A-Timer-B row for 2 teams, glowing 2×2 grid for 3–4 teams
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (slots.size == 2) {
                    val slotA = slots[0]
                    val slotB = slots[1]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ArenaTeamPodiumCard(
                            teamLabel = slotA.key,
                            teamName = slotA.name,
                            score = slotA.score,
                            streak = slotA.streak,
                            memberNames = slotA.memberNames,
                            captainName = slotA.captainName,
                            accentColor = ArenaColors.accentForTeam(slotA.key),
                            deepColor = ArenaColors.deepForTeam(slotA.key),
                            isMyTeam = myTeam == slotA.key,
                            isBuzzed = match.buzzedTeam == slotA.key,
                            isSpeaking = remoteSpeakerActive && match.activeSpeakerRole == "TEAM_${slotA.key}",
                            canJoin = canJoin,
                            maxMembers = match.safeMaxPlayersPerTeam,
                            onJoinClick = { onJoinTeam(slotA.key) },
                            modifier = Modifier.weight(1f),
                        )
                        StudioTimerRing(
                            remainingSeconds = remainingSec,
                            totalSeconds = match.timerSecondsPerQuestion.toInt(),
                            running = match.timerRunning,
                            size = 82.dp,
                        )
                        ArenaTeamPodiumCard(
                            teamLabel = slotB.key,
                            teamName = slotB.name,
                            score = slotB.score,
                            streak = slotB.streak,
                            memberNames = slotB.memberNames,
                            captainName = slotB.captainName,
                            accentColor = ArenaColors.accentForTeam(slotB.key),
                            deepColor = ArenaColors.deepForTeam(slotB.key),
                            isMyTeam = myTeam == slotB.key,
                            isBuzzed = match.buzzedTeam == slotB.key,
                            isSpeaking = remoteSpeakerActive && match.activeSpeakerRole == "TEAM_${slotB.key}",
                            canJoin = canJoin,
                            maxMembers = match.safeMaxPlayersPerTeam,
                            onJoinClick = { onJoinTeam(slotB.key) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        StudioTimerRing(
                            remainingSeconds = remainingSec,
                            totalSeconds = match.timerSecondsPerQuestion.toInt(),
                            running = match.timerRunning,
                            size = 84.dp,
                        )
                    }
                    slots.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { slot ->
                                ArenaTeamPodiumCard(
                                    teamLabel = slot.key,
                                    teamName = slot.name,
                                    score = slot.score,
                                    streak = slot.streak,
                                    memberNames = slot.memberNames,
                                    captainName = slot.captainName,
                                    accentColor = ArenaColors.accentForTeam(slot.key),
                                    deepColor = ArenaColors.deepForTeam(slot.key),
                                    isMyTeam = myTeam == slot.key,
                                    isBuzzed = match.buzzedTeam == slot.key,
                                    isSpeaking = remoteSpeakerActive && match.activeSpeakerRole == "TEAM_${slot.key}",
                                    canJoin = canJoin,
                                    maxMembers = match.safeMaxPlayersPerTeam,
                                    compact = true,
                                    onJoinClick = { onJoinTeam(slot.key) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }

                MultiTeamScoreStandingsBar(slots = slots)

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

        // Buzzer Alert Banner (supports teams A..D)
        if (match.buzzedTeam != "NONE") {
            item {
                val accent = ArenaColors.accentForTeam(match.buzzedTeam)
                val buzzedTeamName = slots.firstOrNull { it.key == match.buzzedTeam }?.name ?: match.buzzedTeam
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
                            "⚡ ${match.buzzedByName.ifBlank { buzzedTeamName }} ضغط البازر أولاً!",
                            color = ArenaColors.GoldLight,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
        }

        // Live Question Stage Card (with 50:50 lifeline + live Ask-the-Audience bars)
        item {
            if (currentQ == null || match.phaseEnum == LiveMatchPhase.WAITING) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = ArenaColors.CardGlass,
                    border = BorderStroke(1.dp, ArenaColors.CardBorder),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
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
                            "اختر فريقك بالأعلى (أو شجّع من مدرّج الجمهور) وجرّب المايك المباشر!",
                            color = ArenaColors.TextMuted,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                val revealed = match.phaseEnum == LiveMatchPhase.REVEALED || match.statusEnum == LiveMatchStatus.FINISHED
                val mySelected = slots.firstOrNull { it.key == myTeam }?.selectedOption?.toInt() ?: -1
                val eliminatedSet = match.eliminatedOptions.map { it.toInt() }.toSet()

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = ArenaColors.CardGlass,
                    border = BorderStroke(1.5.dp, ArenaColors.Gold.copy(alpha = 0.65f)),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                "${currentQ.difficultyEnum.labelAr} • ${if (match.doublePointsActive) "${currentQ.points * 2} (×2)" else "${currentQ.points}"} ن",
                                color = if (match.doublePointsActive) ArenaColors.GoldLight else ArenaColors.Emerald,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                            )
                        }

                        if (pollActiveNow) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ArenaColors.Emerald.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, ArenaColors.Emerald.copy(alpha = 0.55f)),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Filled.Poll, contentDescription = null, tint = ArenaColors.Emerald, modifier = Modifier.size(16.dp))
                                    Text(
                                        if (myTeam == "NONE") "اسأل الجمهور مفتوح — اضغط خياراً للتصويت! (${pollVotes.size} صوت)" else "📊 نتائج تصويت الجمهور المباشر (${pollVotes.size} صوت)",
                                        color = ArenaColors.Emerald,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }

                        if (currentQ.hasHeaderImage) {
                            QuestionHeaderImage(
                                imageBase64 = currentQ.imageBase64,
                                imageUrl = currentQ.imageUrl,
                                maxHeight = 230.dp,
                                onDarkBackground = true,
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
                                val isEliminated = !revealed && idx in eliminatedSet
                                val isCorrect = revealed && idx == currentQ.correctIndex.toInt()
                                val isSelected = idx == mySelected || (myTeam == "NONE" && idx == myPollVote)
                                val votesForOpt = pollVotes.count { it.pollOption.toInt() == idx }
                                val voteFraction = if (pollVotes.isEmpty()) 0f else votesForOpt.toFloat() / pollVotes.size.toFloat()
                                val animVoteFraction by animateFloatAsState(
                                    targetValue = voteFraction,
                                    animationSpec = spring(stiffness = 220f),
                                    label = "poll_opt_$idx",
                                )

                                val optBorder = when {
                                    isCorrect -> ArenaColors.Emerald
                                    isSelected -> ArenaColors.Gold
                                    isEliminated -> ArenaColors.CardBorder.copy(alpha = 0.25f)
                                    else -> ArenaColors.CardBorder
                                }
                                val optBg = when {
                                    isCorrect -> ArenaColors.Emerald.copy(alpha = 0.2f)
                                    isSelected -> ArenaColors.Gold.copy(alpha = 0.16f)
                                    else -> ArenaColors.StageDeep.copy(alpha = 0.78f)
                                }
                                val canPlayerTap = !isEliminated && !revealed && myTeam != "NONE" && mySelected == -1 && match.statusEnum == LiveMatchStatus.LIVE
                                val canSpectatorVote = !isEliminated && !revealed && myTeam == "NONE" && pollActiveNow && match.audienceEnabled

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = optBg,
                                    border = BorderStroke(1.dp, optBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .alpha(if (isEliminated) 0.35f else 1f)
                                        .clickable(enabled = canPlayerTap || canSpectatorVote) {
                                            if (canPlayerTap) onSubmitOption(idx)
                                            else if (canSpectatorVote) onVoteAudiencePoll(idx)
                                        },
                                ) {
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        if (pollActiveNow && pollVotes.isNotEmpty() && !isEliminated) {
                                            Box(
                                                modifier = Modifier
                                                    .matchParentSize()
                                                    .fillMaxWidth(animVoteFraction.coerceIn(0f, 1f))
                                                    .background(ArenaColors.TeamA.copy(alpha = 0.22f)),
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Text("${idx + 1}", color = if (isCorrect) ArenaColors.Emerald else ArenaColors.GoldLight, fontWeight = FontWeight.Black)
                                            Text(
                                                text = optText,
                                                color = ArenaColors.TextPrimary,
                                                style = MaterialTheme.typography.bodyMedium,
                                                textDecoration = if (isEliminated) TextDecoration.LineThrough else TextDecoration.None,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (pollActiveNow && !isEliminated) {
                                                Text(
                                                    "${(voteFraction * 100f).roundToInt()}%",
                                                    color = ArenaColors.TeamA,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Black,
                                                )
                                            }
                                            if (isCorrect) {
                                                Icon(Icons.Filled.CheckCircle, contentDescription = "الإجابة الصحيحة", tint = ArenaColors.Emerald, modifier = Modifier.size(18.dp))
                                            }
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

        // Giant Studio BUZZER button for players in any team A..D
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

        // Fan War & Quick Reaction Bar right on stage
        if (match.audienceEnabled) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudienceFanWarBar(slots = slots, audience = audience)
                    LiveReactionQuickBar(onReact = onSendReaction)
                }
            }
        }

        item { Spacer(Modifier.height(114.dp)) }
    }
}

@Composable
private fun CreateLiveMatchDialog(
    onDismiss: () -> Unit,
    onCreate: (NewLiveMatchConfig) -> Unit,
) {
    var title by remember { mutableStateOf("نهائي العباقرة المباشر") }
    var preset by remember { mutableStateOf("2V2") }
    var teamCount by remember { mutableIntStateOf(2) }
    var maxPlayersPerTeam by remember { mutableIntStateOf(2) }
    var maxSpectators by remember { mutableIntStateOf(100) }
    var audienceEnabled by remember { mutableStateOf(true) }
    var audienceChatEnabled by remember { mutableStateOf(true) }
    var visibility by remember { mutableStateOf("PUBLIC") }
    var roundName by remember { mutableStateOf("الجولة الأولى: تحدي المعرفة") }
    var teamAName by remember { mutableStateOf("فريق النجوم") }
    var teamBName by remember { mutableStateOf("فريق الصقور") }
    var teamCName by remember { mutableStateOf("فريق الأبطال") }
    var teamDName by remember { mutableStateOf("فريق العباقرة") }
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

    val presets = listOf(
        "1V1" to "1 ضد 1",
        "2V2" to "2 ضد 2",
        "3T" to "3 فرق",
        "4T" to "4 فرق",
        "CUSTOM" to "مخصص",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ArenaColors.StageMid,
        title = { Text("إنشاء حلبة عباقرة جديدة", color = ArenaColors.TextPrimary, fontWeight = FontWeight.Black) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("اسم المسابقة") }, colors = colors, singleLine = true, modifier = Modifier.fillMaxWidth())

                Text("نظام المسابقة (الفرق والسعة)", color = ArenaColors.GoldLight, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(presets, key = { it.first }) { (key, label) ->
                        FilterChip(
                            selected = preset == key,
                            onClick = {
                                preset = key
                                when (key) {
                                    "1V1" -> { teamCount = 2; maxPlayersPerTeam = 1 }
                                    "2V2" -> { teamCount = 2; maxPlayersPerTeam = 2 }
                                    "3T" -> { teamCount = 3; maxPlayersPerTeam = 3 }
                                    "4T" -> { teamCount = 4; maxPlayersPerTeam = 3 }
                                }
                            },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ArenaColors.Gold.copy(alpha = 0.25f),
                                selectedLabelColor = ArenaColors.GoldLight,
                            ),
                        )
                    }
                }

                // Custom team count & players per team stepper
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("الفرق:", color = ArenaColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                    listOf(2, 3, 4).forEach { c ->
                        FilterChip(
                            selected = teamCount == c,
                            onClick = { teamCount = c; preset = "CUSTOM" },
                            label = { Text("$c", fontWeight = FontWeight.Bold) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("أقصى لاعبين بكل فريق:", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.bodySmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (maxPlayersPerTeam > 1) { maxPlayersPerTeam--; preset = "CUSTOM" } }) {
                            Icon(Icons.Filled.Remove, contentDescription = "إنقاص", tint = ArenaColors.GoldLight)
                        }
                        Text("$maxPlayersPerTeam", color = ArenaColors.GoldLight, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleSmall)
                        IconButton(onClick = { if (maxPlayersPerTeam < 15) { maxPlayersPerTeam++; preset = "CUSTOM" } }) {
                            Icon(Icons.Filled.Add, contentDescription = "زيادة", tint = ArenaColors.GoldLight)
                        }
                    }
                }

                // Team Names
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = teamAName, onValueChange = { teamAName = it }, label = { Text("🔵 فريق أ") }, colors = colors, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = teamBName, onValueChange = { teamBName = it }, label = { Text("🔴 فريق ب") }, colors = colors, singleLine = true, modifier = Modifier.weight(1f))
                }
                if (teamCount >= 3) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = teamCName, onValueChange = { teamCName = it }, label = { Text("🟢 فريق ج") }, colors = colors, singleLine = true, modifier = Modifier.weight(1f))
                        if (teamCount >= 4) {
                            OutlinedTextField(value = teamDName, onValueChange = { teamDName = it }, label = { Text("🟣 فريق د") }, colors = colors, singleLine = true, modifier = Modifier.weight(1f))
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                OutlinedTextField(value = roundName, onValueChange = { roundName = it }, label = { Text("اسم الجولة") }, colors = colors, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = timerSec, onValueChange = { timerSec = it.filter(Char::isDigit) }, label = { Text("ثواني المؤقت لكل سؤال") }, colors = colors, singleLine = true, modifier = Modifier.fillMaxWidth())

                // Audience Capacity
                Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("تفعيل الجمهور المباشر والتصويت", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = audienceEnabled, onCheckedChange = { audienceEnabled = it })
                }
                if (audienceEnabled) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(200, 100, 50, 20)) { cap ->
                            FilterChip(
                                selected = maxSpectators == cap,
                                onClick = { maxSpectators = cap },
                                label = { Text("حتى $cap مشاهد", style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("السماح بدردشة الجمهور", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(checked = audienceChatEnabled, onCheckedChange = { audienceChatEnabled = it })
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = visibility == "PUBLIC", onClick = { visibility = "PUBLIC" }, label = { Text("عامة للجميع") })
                    FilterChip(selected = visibility == "PRIVATE", onClick = { visibility = "PRIVATE" }, label = { Text("خاصة بالكود") })
                }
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
                    val mode = if (teamCount == 2 && maxPlayersPerTeam == 1) LiveMatchMode.DUEL else LiveMatchMode.TEAM
                    onCreate(
                        NewLiveMatchConfig(
                            title = title,
                            mode = mode,
                            visibility = visibility,
                            roundName = roundName,
                            teamAName = teamAName,
                            teamBName = teamBName,
                            teamCName = teamCName,
                            teamDName = teamDName,
                            teamCount = teamCount,
                            maxPlayersPerTeam = maxPlayersPerTeam,
                            maxSpectators = if (audienceEnabled) maxSpectators else 0,
                            audienceEnabled = audienceEnabled,
                            audienceChatEnabled = audienceChatEnabled,
                            timerSeconds = (timerSec.toLongOrNull() ?: 25L).coerceIn(5L, 180L),
                            stealAllowed = stealAllowed,
                            preloadStarterPack = preloadPack,
                        ),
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
