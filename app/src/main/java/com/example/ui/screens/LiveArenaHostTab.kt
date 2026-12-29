package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AbaqiraQuestionBank
import com.example.data.Competition
import com.example.data.DraftLiveQuestion
import com.example.data.LiveDifficulty
import com.example.data.LiveMatch
import com.example.data.LiveMatchQuestion
import com.example.data.LiveMatchStatus
import com.example.data.LiveQuestionType
import com.example.data.LiveVoiceMode

@Composable
fun LiveArenaHostTab(
    match: LiveMatch,
    questions: List<LiveMatchQuestion>,
    remainingSec: Int,
    isJudging: Boolean = false,
    classicCompetitions: List<Competition> = emptyList(),
    onOpenQuestion: (Int) -> Unit,
    onPauseTimer: (Long) -> Unit,
    onResumeTimer: (Long) -> Unit,
    onExtendTimer: (Long) -> Unit,
    onResetBuzzer: () -> Unit,
    onRevealAnswer: () -> Unit,
    onJudgeTeam: (team: String, correct: Boolean, isSteal: Boolean) -> Unit,
    onAdjustScore: (team: String, delta: Long) -> Unit,
    onFinishMatch: () -> Unit,
    onToggleVoice: (Boolean) -> Unit,
    onSetVoiceMode: (LiveVoiceMode) -> Unit,
    onToggleMuteUser: (String) -> Unit,
    onKickPlayer: (uid: String, team: String, name: String) -> Unit = { _, _, _ -> },
    onRenameTeams: (teamA: String, teamB: String, roundName: String) -> Unit = { _, _, _ -> },
    onToggleAllowLateJoin: (Boolean) -> Unit = {},
    onToggleStealAllowed: (Boolean) -> Unit = {},
    onImportClassicCompetition: (Competition) -> Unit = {},
    onLoadStarterPack: () -> Unit,
    onAddQuestion: (DraftLiveQuestion) -> Unit,
    onBulkImport: (raw: String, category: String, difficulty: LiveDifficulty) -> Unit,
    onDeleteQuestion: (String) -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showBulkDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showImportClassicDialog by remember { mutableStateOf(false) }
    val curIdx = match.currentQuestionIndex.toInt()
    val currentQuestion = questions.getOrNull(curIdx)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Stage Control Console
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ArenaColors.CardGlass,
                border = BorderStroke(1.dp, ArenaColors.Gold.copy(alpha = 0.5f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("لوحة المذيع / المالك", color = ArenaColors.GoldLight, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
                            Text(
                                "السؤال الحالي: ${if (curIdx >= 0) "${curIdx + 1} / ${questions.size}" else "لم يبدأ بعد"} • الحالة: ${match.statusEnum.labelAr}",
                                color = ArenaColors.TextMuted,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = { showRenameDialog = true }) {
                                Icon(Icons.Filled.Edit, contentDescription = "تعديل أسماء الفريقين والجولة", tint = ArenaColors.GoldLight, modifier = Modifier.size(18.dp))
                            }
                            if (match.statusEnum != LiveMatchStatus.FINISHED) {
                                OutlinedButton(
                                    onClick = onFinishMatch,
                                    border = BorderStroke(1.dp, ArenaColors.Crimson),
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = ArenaColors.Crimson, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("إنهاء", color = ArenaColors.Crimson, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Primary Start / Next / Reveal row
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val next = (curIdx + 1).coerceAtLeast(0)
                                if (next < questions.size) onOpenQuestion(next)
                            },
                            enabled = questions.isNotEmpty() && curIdx + 1 < questions.size,
                            colors = ButtonDefaults.buttonColors(containerColor = ArenaColors.Gold, contentColor = Color(0xFF0A1224)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("host_next_question_button"),
                        ) {
                            Icon(if (curIdx < 0) Icons.Filled.PlayArrow else Icons.Filled.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (curIdx < 0) "ابدأ المسابقة" else "السؤال التالي", fontWeight = FontWeight.Bold, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = onRevealAnswer,
                            enabled = currentQuestion != null,
                            border = BorderStroke(1.dp, ArenaColors.TeamA),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, tint = ArenaColors.TeamA, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("كشف", color = ArenaColors.TeamA, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Timer & Buzzer Controls
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (match.timerRunning) onPauseTimer(remainingSec.toLong())
                                else onResumeTimer((if (remainingSec > 0) remainingSec else currentQuestion?.timeSeconds?.toInt() ?: 30).toLong())
                            },
                            border = BorderStroke(1.dp, ArenaColors.Gold.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(if (match.timerRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null, tint = ArenaColors.GoldLight, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (match.timerRunning) "إيقاف" else "تشغيل", color = ArenaColors.GoldLight, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onExtendTimer(10L) },
                            border = BorderStroke(1.dp, ArenaColors.CardBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("+10ث", color = ArenaColors.TextPrimary, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onResetBuzzer,
                            border = BorderStroke(1.dp, ArenaColors.Emerald),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, tint = ArenaColors.Emerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("خطف", color = ArenaColors.Emerald, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Model answer preview visible only to host
                    if (currentQuestion != null) {
                        HorizontalDivider(color = ArenaColors.CardBorder)
                        val ansLabel = if (currentQuestion.typeEnum == LiveQuestionType.ORAL_BUZZER) {
                            currentQuestion.oralAnswer.ifBlank { "شفهي — بتقييم المالك" }
                        } else {
                            currentQuestion.options.getOrNull(currentQuestion.correctIndex.toInt()) ?: "—"
                        }
                        Text(
                            text = "🔑 الإجابة النموذجية (لك فقط): $ansLabel  •  (${currentQuestion.points} نقطة)",
                            color = ArenaColors.Emerald,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (currentQuestion.explanation.isNotBlank()) {
                            Text(currentQuestion.explanation, color = ArenaColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        // Judging Team A & Team B
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HostJudgeTeamCard(
                    teamName = match.teamAName,
                    score = match.teamAScore,
                    accent = ArenaColors.TeamA,
                    isBuzzed = match.buzzedTeam == "A",
                    isBusy = isJudging,
                    selectedOptText = match.teamASelectedOption.takeIf { it >= 0 }?.let { idx ->
                        currentQuestion?.options?.getOrNull(idx.toInt()) ?: "خيار ${idx + 1}"
                    },
                    onCorrect = { onJudgeTeam("A", true, match.buzzedTeam == "NONE" && match.teamBSelectedOption >= 0) },
                    onWrong = { onJudgeTeam("A", false, false) },
                    onPlus5 = { onAdjustScore("A", 5L) },
                    onMinus5 = { onAdjustScore("A", -5L) },
                    modifier = Modifier.weight(1f),
                )
                HostJudgeTeamCard(
                    teamName = match.teamBName,
                    score = match.teamBScore,
                    accent = ArenaColors.TeamB,
                    isBuzzed = match.buzzedTeam == "B",
                    isBusy = isJudging,
                    selectedOptText = match.teamBSelectedOption.takeIf { it >= 0 }?.let { idx ->
                        currentQuestion?.options?.getOrNull(idx.toInt()) ?: "خيار ${idx + 1}"
                    },
                    onCorrect = { onJudgeTeam("B", true, match.buzzedTeam == "NONE" && match.teamASelectedOption >= 0) },
                    onWrong = { onJudgeTeam("B", false, false) },
                    onPlus5 = { onAdjustScore("B", 5L) },
                    onMinus5 = { onAdjustScore("B", -5L) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Live Voice Moderation
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ArenaColors.CardGlass,
                border = BorderStroke(1.dp, ArenaColors.CardBorder),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(if (match.voiceEnabled) Icons.Filled.Mic else Icons.Filled.MicOff, contentDescription = null, tint = if (match.voiceEnabled) ArenaColors.Emerald else ArenaColors.Crimson, modifier = Modifier.size(18.dp))
                            Text("تحكم الصوت المباشر", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Switch(checked = match.voiceEnabled, onCheckedChange = onToggleVoice)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LiveVoiceMode.entries) { vm ->
                            FilterChip(
                                selected = match.voiceModeEnum == vm,
                                onClick = { onSetVoiceMode(vm) },
                                label = { Text(vm.labelAr, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ArenaColors.Gold.copy(alpha = 0.25f),
                                    selectedLabelColor = ArenaColors.GoldLight,
                                    containerColor = ArenaColors.StageDeep,
                                    labelColor = ArenaColors.TextMuted,
                                ),
                            )
                        }
                    }
                    // Roster quick mute toggles
                    val allPlayers = buildList {
                        match.teamAMemberUids.forEachIndexed { idx, uid ->
                            add(Triple(uid, match.teamAMemberNames.getOrElse(idx) { "لاعب أ" }, "A"))
                        }
                        match.teamBMemberUids.forEachIndexed { idx, uid ->
                            add(Triple(uid, match.teamBMemberNames.getOrElse(idx) { "لاعب ب" }, "B"))
                        }
                    }
                    if (allPlayers.isNotEmpty()) {
                        HorizontalDivider(color = ArenaColors.CardBorder)
                        allPlayers.forEach { (uid, name, team) ->
                            val isMuted = uid in match.mutedUids
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "${if (team == "A") "🔵" else "🔴"} $name",
                                    color = ArenaColors.TextPrimary,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { onToggleMuteUser(uid) }) {
                                        Icon(if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic, contentDescription = null, tint = if (isMuted) ArenaColors.Crimson else ArenaColors.Emerald, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isMuted) "فك الكتم" else "كتم", color = if (isMuted) ArenaColors.Crimson else ArenaColors.Emerald, style = MaterialTheme.typography.labelSmall)
                                    }
                                    IconButton(onClick = { onKickPlayer(uid, team, name) }) {
                                        Icon(Icons.Filled.PersonRemove, contentDescription = "إخراج اللاعب", tint = ArenaColors.Crimson.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = ArenaColors.CardBorder)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("السماح بالانضمام المتأخر أثناء اللعب", color = ArenaColors.TextMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(checked = match.allowLateJoin, onCheckedChange = onToggleAllowLateJoin)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("السماح بخطف السؤال عند الخطأ", color = ArenaColors.TextMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(checked = match.stealAllowed, onCheckedChange = onToggleStealAllowed)
                    }
                }
            }
        }

        // Question Bank Header + Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("بنك أسئلة المسابقة (${questions.size})", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showAddDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = ArenaColors.TeamA, contentColor = Color(0xFF061021)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("سؤال جديد", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { showBulkDialog = true },
                        border = BorderStroke(1.dp, ArenaColors.CardBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, tint = ArenaColors.TextPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("لصق", color = ArenaColors.TextPrimary)
                    }
                    OutlinedButton(
                        onClick = onLoadStarterPack,
                        border = BorderStroke(1.dp, ArenaColors.Gold),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ArenaColors.Gold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("العباقرة", color = ArenaColors.GoldLight, fontWeight = FontWeight.Bold)
                    }
                }
                if (classicCompetitions.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { showImportClassicDialog = true },
                        border = BorderStroke(1.dp, ArenaColors.TeamA.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Filled.LibraryBooks, contentDescription = null, tint = ArenaColors.TeamA, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("استيراد أسئلة من مسابقة موجودة في التطبيق", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        itemsIndexed(questions, key = { _, q -> q.id }) { idx, q ->
            val isCurrent = idx == curIdx
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isCurrent) ArenaColors.TeamADeep.copy(alpha = 0.65f) else ArenaColors.CardGlass,
                border = BorderStroke(1.dp, if (isCurrent) ArenaColors.Gold else ArenaColors.CardBorder),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${idx + 1}. [${q.category} • ${q.difficultyEnum.labelAr} • ${q.points}ن]",
                            color = if (isCurrent) ArenaColors.GoldLight else ArenaColors.TeamA,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            q.questionText,
                            color = ArenaColors.TextPrimary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = { onOpenQuestion(idx) }) {
                        Icon(Icons.Filled.LockOpen, contentDescription = "فتح هذا السؤال", tint = ArenaColors.Emerald)
                    }
                    IconButton(onClick = { onDeleteQuestion(q.id) }) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف السؤال", tint = ArenaColors.Crimson)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(84.dp)) }
    }

    if (showAddDialog) {
        AddLiveQuestionDialog(
            onDismiss = { showAddDialog = false },
            onAdd = {
                onAddQuestion(it)
                showAddDialog = false
            },
        )
    }
    if (showBulkDialog) {
        BulkImportLiveQuestionsDialog(
            onDismiss = { showBulkDialog = false },
            onImport = { raw, cat, diff ->
                onBulkImport(raw, cat, diff)
                showBulkDialog = false
            },
        )
    }
    if (showRenameDialog) {
        RenameTeamsRoundDialog(
            initialTeamA = match.teamAName,
            initialTeamB = match.teamBName,
            initialRound = match.roundName,
            onDismiss = { showRenameDialog = false },
            onSave = { a, b, r ->
                onRenameTeams(a, b, r)
                showRenameDialog = false
            },
        )
    }
    if (showImportClassicDialog) {
        ImportClassicCompetitionDialog(
            competitions = classicCompetitions,
            onDismiss = { showImportClassicDialog = false },
            onPick = { comp ->
                onImportClassicCompetition(comp)
                showImportClassicDialog = false
            },
        )
    }
}

@Composable
private fun HostJudgeTeamCard(
    teamName: String,
    score: Long,
    accent: Color,
    isBuzzed: Boolean,
    isBusy: Boolean = false,
    selectedOptText: String?,
    onCorrect: () -> Unit,
    onWrong: () -> Unit,
    onPlus5: () -> Unit,
    onMinus5: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = ArenaColors.CardGlass,
        border = BorderStroke(if (isBuzzed) 2.dp else 1.dp, if (isBuzzed) ArenaColors.Gold else accent.copy(alpha = 0.55f)),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                if (isBuzzed) "⚡ $teamName" else teamName,
                color = if (isBuzzed) ArenaColors.GoldLight else accent,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text("$score نقطة", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (selectedOptText != null) {
                Text("اختياره: $selectedOptText", color = ArenaColors.GoldLight, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Button(
                    onClick = onCorrect,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = ArenaColors.Emerald, contentColor = Color.White),
                    contentPadding = PaddingValues(0.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Filled.Check, contentDescription = "إجابة صحيحة", modifier = Modifier.size(18.dp))
                }
                Button(
                    onClick = onWrong,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = ArenaColors.Crimson, contentColor = Color.White),
                    contentPadding = PaddingValues(0.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "إجابة خاطئة", modifier = Modifier.size(18.dp))
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onMinus5) { Text("-5", color = ArenaColors.Crimson, fontWeight = FontWeight.Bold) }
                TextButton(onClick = onPlus5) { Text("+5", color = ArenaColors.Emerald, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun AddLiveQuestionDialog(
    onDismiss: () -> Unit,
    onAdd: (DraftLiveQuestion) -> Unit,
) {
    var category by remember { mutableStateOf(AbaqiraQuestionBank.categories.first()) }
    var type by remember { mutableStateOf(LiveQuestionType.MCQ) }
    var difficulty by remember { mutableStateOf(LiveDifficulty.MEDIUM) }
    var questionText by remember { mutableStateOf("") }
    var opt0 by remember { mutableStateOf("") }
    var opt1 by remember { mutableStateOf("") }
    var opt2 by remember { mutableStateOf("") }
    var opt3 by remember { mutableStateOf("") }
    var correctIdx by remember { mutableIntStateOf(0) }
    var oralAnswer by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }
    var explanation by remember { mutableStateOf("") }
    var timeSec by remember { mutableStateOf("25") }
    var pointsStr by remember { mutableStateOf("20") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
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
        title = { Text("إضافة سؤال جديد", color = ArenaColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LiveQuestionType.entries) { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t.labelAr, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LiveDifficulty.entries) { d ->
                        FilterChip(
                            selected = difficulty == d,
                            onClick = {
                                difficulty = d
                                pointsStr = d.defaultPoints.toString()
                            },
                            label = { Text(d.labelAr, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AbaqiraQuestionBank.categories) { c ->
                        FilterChip(
                            selected = category == c,
                            onClick = { category = c },
                            label = { Text(c, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                OutlinedTextField(value = questionText, onValueChange = { questionText = it }, label = { Text("نص السؤال") }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                if (type == LiveQuestionType.MCQ) {
                    listOf(
                        Triple(0, opt0) { v: String -> opt0 = v },
                        Triple(1, opt1) { v: String -> opt1 = v },
                        Triple(2, opt2) { v: String -> opt2 = v },
                        Triple(3, opt3) { v: String -> opt3 = v },
                    ).forEach { (idx, value, setter) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = correctIdx == idx, onClick = { correctIdx = idx })
                            OutlinedTextField(value = value, onValueChange = setter, label = { Text("خيار ${idx + 1}") }, colors = fieldColors, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                } else if (type == LiveQuestionType.TRUE_FALSE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = correctIdx == 0, onClick = { correctIdx = 0 }, label = { Text("الإجابة: صح") })
                        FilterChip(selected = correctIdx == 1, onClick = { correctIdx = 1 }, label = { Text("الإجابة: خطأ") })
                    }
                } else {
                    OutlinedTextField(value = oralAnswer, onValueChange = { oralAnswer = it }, label = { Text("الإجابة النموذجية الشفهية") }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = pointsStr, onValueChange = { pointsStr = it.filter(Char::isDigit) }, label = { Text("النقاط") }, colors = fieldColors, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = timeSec, onValueChange = { timeSec = it.filter(Char::isDigit) }, label = { Text("الثواني") }, colors = fieldColors, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = hint, onValueChange = { hint = it }, label = { Text("تلميح (اختياري)") }, colors = fieldColors, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = explanation, onValueChange = { explanation = it }, label = { Text("الشرح بعد الكشف (اختياري)") }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val opts = when (type) {
                        LiveQuestionType.MCQ -> listOf(opt0, opt1, opt2, opt3)
                        LiveQuestionType.TRUE_FALSE -> listOf("صح", "خطأ")
                        LiveQuestionType.ORAL_BUZZER -> emptyList()
                    }
                    onAdd(
                        DraftLiveQuestion(
                            category = category,
                            type = type,
                            difficulty = difficulty,
                            questionText = questionText,
                            options = opts,
                            correctIndex = if (type == LiveQuestionType.ORAL_BUZZER) -1 else correctIdx,
                            oralAnswer = oralAnswer,
                            explanation = explanation,
                            hint = hint,
                            points = (pointsStr.toLongOrNull() ?: difficulty.defaultPoints).coerceIn(1L, 500L),
                            timeSeconds = (timeSec.toLongOrNull() ?: 25L).coerceIn(5L, 180L),
                        ),
                    )
                },
                enabled = questionText.trim().length >= 3 && (type != LiveQuestionType.MCQ || listOf(opt0, opt1, opt2, opt3).all { it.isNotBlank() }),
                colors = ButtonDefaults.buttonColors(containerColor = ArenaColors.Gold, contentColor = Color(0xFF061021)),
            ) {
                Text("حفظ السؤال", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", color = ArenaColors.TextMuted) } },
    )
}

@Composable
private fun BulkImportLiveQuestionsDialog(
    onDismiss: () -> Unit,
    onImport: (String, String, LiveDifficulty) -> Unit,
) {
    var raw by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(AbaqiraQuestionBank.categories.first()) }
    var difficulty by remember { mutableStateOf(LiveDifficulty.MEDIUM) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ArenaColors.StageMid,
        title = { Text("استيراد أسئلة دفعة واحدة", color = ArenaColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "الصيغة في كل سطر:\nالسؤال | خيار1 | خيار2 | خيار3 | خيار4 | رقم الصحيح(1-4)",
                    color = ArenaColors.GoldLight,
                    style = MaterialTheme.typography.labelSmall,
                )
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    minLines = 5,
                    maxLines = 8,
                    placeholder = { Text("عاصمة مصر؟ | القاهرة | الإسكندرية | طنطا | أسوان | 1") },
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LiveDifficulty.entries) { d ->
                        FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d.labelAr) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(raw, category, difficulty) },
                enabled = raw.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ArenaColors.Gold, contentColor = Color(0xFF061021)),
            ) {
                Text("استيراد", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", color = ArenaColors.TextMuted) } },
    )
}

@Composable
private fun RenameTeamsRoundDialog(
    initialTeamA: String,
    initialTeamB: String,
    initialRound: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
) {
    var teamA by remember { mutableStateOf(initialTeamA) }
    var teamB by remember { mutableStateOf(initialTeamB) }
    var round by remember { mutableStateOf(initialRound) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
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
        title = { Text("تعديل أسماء الفريقين والجولة", color = ArenaColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = teamA, onValueChange = { teamA = it }, label = { Text("اسم الفريق الأول") }, colors = fieldColors, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = teamB, onValueChange = { teamB = it }, label = { Text("اسم الفريق الثاني") }, colors = fieldColors, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = round, onValueChange = { round = it }, label = { Text("اسم الجولة الحالية") }, colors = fieldColors, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(teamA, teamB, round) },
                enabled = teamA.isNotBlank() && teamB.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ArenaColors.Gold, contentColor = Color(0xFF061021)),
            ) {
                Text("حفظ", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", color = ArenaColors.TextMuted) } },
    )
}

@Composable
private fun ImportClassicCompetitionDialog(
    competitions: List<Competition>,
    onDismiss: () -> Unit,
    onPick: (Competition) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ArenaColors.StageMid,
        title = { Text("اختر مسابقة لاستيراد أسئلتها", color = ArenaColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                competitions.forEach { comp ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ArenaColors.CardGlass,
                        border = BorderStroke(1.dp, ArenaColors.CardBorder),
                        onClick = { onPick(comp) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(comp.title, color = ArenaColors.TextPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${comp.subject} • ${comp.questionCount} سؤال", color = ArenaColors.GoldLight, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("إغلاق", color = ArenaColors.TextMuted) } },
    )
}
