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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Filter2
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.example.data.LiveAudienceMember
import com.example.data.LiveDifficulty
import com.example.data.LiveExtraTeam
import com.example.data.LiveMatch
import com.example.data.LiveMatchQuestion
import com.example.data.LiveMatchStatus
import com.example.data.LiveQuestionType
import com.example.data.LiveVoiceMode
import com.example.ui.components.QuestionHeaderImage
import com.example.ui.components.QuestionImagePickerField

@Composable
fun LiveArenaHostTab(
    match: LiveMatch,
    questions: List<LiveMatchQuestion>,
    remainingSec: Int,
    extraTeams: List<LiveExtraTeam> = emptyList(),
    audience: List<LiveAudienceMember> = emptyList(),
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
    onPromoteAudience: (uid: String, name: String, team: String) -> Unit = { _, _, _ -> },
    onKickAudience: (uid: String, name: String) -> Unit = { _, _ -> },
    onRenameTeams: (teamA: String, teamB: String, roundName: String, teamC: String?, teamD: String?) -> Unit = { _, _, _, _, _ -> },
    onUpdateRoomCapacity: (teamCount: Int, maxPlayersPerTeam: Int, maxSpectators: Int, audienceEnabled: Boolean, audienceChatEnabled: Boolean) -> Unit = { _, _, _, _, _ -> },
    onTriggerFiftyFifty: () -> Unit = {},
    onToggleAudiencePoll: (Boolean) -> Unit = {},
    onToggleDoublePoints: (Boolean) -> Unit = {},
    onToggleAllowLateJoin: (Boolean) -> Unit = {},
    onToggleStealAllowed: (Boolean) -> Unit = {},
    onImportClassicCompetition: (Competition) -> Unit = {},
    onLoadStarterPack: () -> Unit,
    onAddQuestion: (DraftLiveQuestion) -> Unit,
    onBulkImport: (raw: String, category: String, difficulty: LiveDifficulty) -> Unit,
    onDeleteQuestion: (String) -> Unit,
    onNotify: (String) -> Unit = {},
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showBulkDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showCapacityDialog by remember { mutableStateOf(false) }
    var showImportClassicDialog by remember { mutableStateOf(false) }
    var showAudienceList by remember { mutableStateOf(true) }

    val curIdx = match.currentQuestionIndex.toInt()
    val currentQuestion = questions.getOrNull(curIdx)
    val slots = remember(match, extraTeams) { match.allTeamSlots(extraTeams) }
    val pollActiveNow = match.audiencePollActive && match.audiencePollQuestionIndex == match.currentQuestionIndex
    val fiftyFiftyUsed = match.eliminatedOptions.isNotEmpty()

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
                        Column(modifier = Modifier.weight(1f)) {
                            Text("لوحة المذيع / المالك", color = ArenaColors.GoldLight, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
                            Text(
                                "السؤال: ${if (curIdx >= 0) "${curIdx + 1}/${questions.size}" else "لم يبدأ"} • ${match.safeTeamCount} فرق • 👁 ${audience.size}",
                                color = ArenaColors.TextMuted,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = { showRenameDialog = true }) {
                                Icon(Icons.Filled.Edit, contentDescription = "تعديل أسماء الفرق والجولة", tint = ArenaColors.GoldLight, modifier = Modifier.size(18.dp))
                            }
                            if (match.statusEnum != LiveMatchStatus.FINISHED) {
                                OutlinedButton(
                                    onClick = onFinishMatch,
                                    border = BorderStroke(1.dp, ArenaColors.Crimson),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp),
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
                        val ptsLabel = if (match.doublePointsActive) "${currentQuestion.points * 2} نقطة (×2)" else "${currentQuestion.points} نقطة"
                        if (currentQuestion.hasHeaderImage) {
                            QuestionHeaderImage(
                                imageBase64 = currentQuestion.imageBase64,
                                imageUrl = currentQuestion.imageUrl,
                                maxHeight = 140.dp,
                                onDarkBackground = true,
                            )
                        }
                        Text(
                            text = "🔑 الإجابة (لك فقط): $ansLabel  •  ($ptsLabel)",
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

        // Studio Lifelines & Drama Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ArenaColors.CardGlass,
                border = BorderStroke(1.dp, if (match.doublePointsActive) ArenaColors.Gold else ArenaColors.CardBorder),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "✨ وسائل المساعدة وإثارة الاستوديو",
                        color = ArenaColors.GoldLight,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Black,
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = onTriggerFiftyFifty,
                            enabled = currentQuestion != null && currentQuestion.typeEnum == LiveQuestionType.MCQ && !fiftyFiftyUsed,
                            border = BorderStroke(1.dp, if (fiftyFiftyUsed) ArenaColors.CardBorder else ArenaColors.TeamA),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("host_lifeline_5050"),
                        ) {
                            Icon(Icons.Filled.Filter2, contentDescription = null, tint = if (fiftyFiftyUsed) ArenaColors.TextMuted else ArenaColors.TeamA, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(if (fiftyFiftyUsed) "تم 50:50" else "50:50", color = if (fiftyFiftyUsed) ArenaColors.TextMuted else ArenaColors.TeamA, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onToggleAudiencePoll(!pollActiveNow) },
                            enabled = currentQuestion != null && currentQuestion.typeEnum != LiveQuestionType.ORAL_BUZZER && match.audienceEnabled,
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (pollActiveNow) ArenaColors.Emerald.copy(alpha = 0.22f) else Color.Transparent,
                            ),
                            border = BorderStroke(1.dp, if (pollActiveNow) ArenaColors.Emerald else ArenaColors.CardBorder),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("host_lifeline_audience_poll"),
                        ) {
                            Icon(Icons.Filled.Poll, contentDescription = null, tint = if (pollActiveNow) ArenaColors.Emerald else ArenaColors.TextPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(if (pollActiveNow) "إغلاق التصويت" else "اسأل الجمهور", color = if (pollActiveNow) ArenaColors.Emerald else ArenaColors.TextPrimary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onToggleDoublePoints(!match.doublePointsActive) },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (match.doublePointsActive) ArenaColors.Gold.copy(alpha = 0.25f) else Color.Transparent,
                            ),
                            border = BorderStroke(1.dp, if (match.doublePointsActive) ArenaColors.Gold else ArenaColors.CardBorder),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("host_lifeline_double_points"),
                        ) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = if (match.doublePointsActive) ArenaColors.GoldLight else ArenaColors.Gold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(2.dp))
                            Text(if (match.doublePointsActive) "×2 مفعّل" else "نقاط ×2", color = ArenaColors.GoldLight, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Dynamic Judging Cards for ALL 2–4 Teams
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                slots.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { slot ->
                            val otherSelected = slots.any { it.key != slot.key && it.selectedOption >= 0L }
                            HostJudgeTeamCard(
                                teamKey = slot.key,
                                teamName = slot.name,
                                score = slot.score,
                                accent = ArenaColors.accentForTeam(slot.key),
                                isBuzzed = match.buzzedTeam == slot.key,
                                isBusy = isJudging,
                                selectedOptText = slot.selectedOption.takeIf { it >= 0 }?.let { idx ->
                                    currentQuestion?.options?.getOrNull(idx.toInt()) ?: "خيار ${idx + 1}"
                                },
                                onCorrect = { onJudgeTeam(slot.key, true, match.buzzedTeam == "NONE" && otherSelected) },
                                onWrong = { onJudgeTeam(slot.key, false, false) },
                                onPlus5 = { onAdjustScore(slot.key, 5L) },
                                onMinus5 = { onAdjustScore(slot.key, -5L) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Room Capacity & Audience Settings Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ArenaColors.CardGlass,
                border = BorderStroke(1.dp, ArenaColors.TeamA.copy(alpha = 0.4f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("سعة الغرفة والفرق والجمهور", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${match.safeTeamCount} فرق • ${match.safeMaxPlayersPerTeam} لاعب/فريق • جمهور: ${if (match.audienceEnabled) "حتى ${match.safeMaxSpectators}" else "مغلق"}",
                                color = ArenaColors.TeamA,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        OutlinedButton(
                            onClick = { showCapacityDialog = true },
                            border = BorderStroke(1.dp, ArenaColors.Gold),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp).testTag("host_edit_capacity_button"),
                        ) {
                            Icon(Icons.Filled.Tune, contentDescription = null, tint = ArenaColors.GoldLight, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تعديل", color = ArenaColors.GoldLight, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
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

        // Live Voice & Roster Moderation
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
                            Text("تحكم الصوت واللاعبين", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
                    val allPlayers = buildList {
                        slots.forEach { slot ->
                            slot.memberUids.forEachIndexed { idx, uid ->
                                add(Triple(uid, slot.memberNames.getOrElse(idx) { "لاعب ${slot.key}" }, slot.key))
                            }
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
                                    "${ArenaColors.badgeEmojiForTeam(team)} $name",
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
                                        Text(if (isMuted) "فك" else "كتم", color = if (isMuted) ArenaColors.Crimson else ArenaColors.Emerald, style = MaterialTheme.typography.labelSmall)
                                    }
                                    IconButton(onClick = { onKickPlayer(uid, team, name) }) {
                                        Icon(Icons.Filled.PersonRemove, contentDescription = "إخراج اللاعب", tint = ArenaColors.Crimson.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Connected Audience Moderation & Promote-to-Team
        if (match.audienceEnabled) {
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
                                Icon(Icons.Filled.Groups, contentDescription = null, tint = ArenaColors.GoldLight, modifier = Modifier.size(18.dp))
                                Text("الجمهور المتصل (${audience.size})", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = { showAudienceList = !showAudienceList }) {
                                Text(if (showAudienceList) "إخفاء" else "عرض", color = ArenaColors.GoldLight, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (showAudienceList) {
                            if (audience.isEmpty()) {
                                Text("لا يوجد جمهور متصل حالياً.", color = ArenaColors.TextMuted, style = MaterialTheme.typography.bodySmall)
                            } else {
                                audience.forEach { viewer ->
                                    var menuExpanded by remember(viewer.uid) { mutableStateOf(false) }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            "${ArenaColors.badgeEmojiForTeam(viewer.cheeringTeam)} ${viewer.displayName} ${viewer.reactionEnum?.emoji.orEmpty()}",
                                            color = ArenaColors.TextPrimary,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box {
                                                TextButton(onClick = { menuExpanded = true }) {
                                                    Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = ArenaColors.Emerald, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(3.dp))
                                                    Text("لفريق", color = ArenaColors.Emerald, style = MaterialTheme.typography.labelSmall)
                                                }
                                                DropdownMenu(
                                                    expanded = menuExpanded,
                                                    onDismissRequest = { menuExpanded = false },
                                                ) {
                                                    slots.forEach { slot ->
                                                        DropdownMenuItem(
                                                            text = { Text("${ArenaColors.badgeEmojiForTeam(slot.key)} ترقية إلى ${slot.name}") },
                                                            onClick = {
                                                                menuExpanded = false
                                                                onPromoteAudience(viewer.uid, viewer.displayName, slot.key)
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                            IconButton(onClick = { onKickAudience(viewer.uid, viewer.displayName) }) {
                                                Icon(Icons.Filled.PersonRemove, contentDescription = "إزالة من الجمهور", tint = ArenaColors.Crimson.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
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
                        Text("سؤال يدوي", fontWeight = FontWeight.Bold)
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
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            "${idx + 1}. [${q.category} • ${q.difficultyEnum.labelAr} • ${q.points}ن]" + if (q.hasHeaderImage) " • 📷" else "",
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

        item { Spacer(Modifier.height(104.dp)) }
    }

    if (showAddDialog) {
        AddLiveQuestionDialog(
            onDismiss = { showAddDialog = false },
            onAdd = {
                onAddQuestion(it)
                showAddDialog = false
            },
            onError = onNotify,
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
            teamCount = match.safeTeamCount,
            initialTeamA = match.teamAName,
            initialTeamB = match.teamBName,
            initialTeamC = extraTeams.firstOrNull { it.teamKey == "C" }?.teamName ?: "فريق الأبطال",
            initialTeamD = extraTeams.firstOrNull { it.teamKey == "D" }?.teamName ?: "فريق العباقرة",
            initialRound = match.roundName,
            onDismiss = { showRenameDialog = false },
            onSave = { a, b, r, c, d ->
                onRenameTeams(a, b, r, c, d)
                showRenameDialog = false
            },
        )
    }
    if (showCapacityDialog) {
        RoomCapacityDialog(
            initialTeamCount = match.safeTeamCount,
            initialMaxPlayers = match.safeMaxPlayersPerTeam,
            initialMaxSpectators = match.safeMaxSpectators,
            initialAudienceEnabled = match.audienceEnabled,
            initialAudienceChatEnabled = match.audienceChatEnabled,
            onDismiss = { showCapacityDialog = false },
            onSave = { tc, mp, ms, ae, ace ->
                onUpdateRoomCapacity(tc, mp, ms, ae, ace)
                showCapacityDialog = false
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
    teamKey: String,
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
                if (isBuzzed) "⚡ $teamName" else "${ArenaColors.badgeEmojiForTeam(teamKey)} $teamName",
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
                    Icon(Icons.Filled.Check, contentDescription = "إجابة صحيحة لفريق $teamName", modifier = Modifier.size(18.dp))
                }
                Button(
                    onClick = onWrong,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = ArenaColors.Crimson, contentColor = Color.White),
                    contentPadding = PaddingValues(0.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "إجابة خاطئة لفريق $teamName", modifier = Modifier.size(18.dp))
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
private fun RoomCapacityDialog(
    initialTeamCount: Int,
    initialMaxPlayers: Int,
    initialMaxSpectators: Int,
    initialAudienceEnabled: Boolean,
    initialAudienceChatEnabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Int, Boolean, Boolean) -> Unit,
) {
    var teamCount by remember { mutableIntStateOf(initialTeamCount.coerceIn(2, 4)) }
    var maxPlayers by remember { mutableIntStateOf(initialMaxPlayers.coerceIn(1, 15)) }
    var maxSpectators by remember { mutableIntStateOf(initialMaxSpectators.coerceIn(0, 200)) }
    var audienceEnabled by remember { mutableStateOf(initialAudienceEnabled) }
    var audienceChatEnabled by remember { mutableStateOf(initialAudienceChatEnabled) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ArenaColors.StageMid,
        title = { Text("تعديل سعة الفرق والجمهور", color = ArenaColors.TextPrimary, fontWeight = FontWeight.Black) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("عدد الفرق", color = ArenaColors.GoldLight, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 3, 4).forEach { count ->
                        FilterChip(
                            selected = teamCount == count,
                            onClick = { teamCount = count },
                            label = { Text("$count فرق", fontWeight = FontWeight.Bold) },
                        )
                    }
                }
                Text("أقصى عدد لاعبين لكل فريق", color = ArenaColors.GoldLight, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconButton(onClick = { if (maxPlayers > 1) maxPlayers-- }) {
                        Icon(Icons.Filled.Remove, contentDescription = "إنقاص العدد", tint = ArenaColors.GoldLight)
                    }
                    Text("$maxPlayers لاعب", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                    IconButton(onClick = { if (maxPlayers < 15) maxPlayers++ }) {
                        Icon(Icons.Filled.Add, contentDescription = "زيادة العدد", tint = ArenaColors.GoldLight)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("تفعيل الجمهور المباشر", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = audienceEnabled, onCheckedChange = { audienceEnabled = it })
                }
                if (audienceEnabled) {
                    Text("السعة القصوى للجمهور", color = ArenaColors.GoldLight, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(20, 50, 100, 150, 200)) { cap ->
                            FilterChip(
                                selected = maxSpectators == cap,
                                onClick = { maxSpectators = cap },
                                label = { Text("$cap") },
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("السماح بدردشة الجمهور", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(checked = audienceChatEnabled, onCheckedChange = { audienceChatEnabled = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val effectiveMaxSpec = if (audienceEnabled) maxSpectators.coerceAtLeast(10) else 0
                    onSave(teamCount, maxPlayers, effectiveMaxSpec, audienceEnabled, audienceChatEnabled)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ArenaColors.Gold, contentColor = Color(0xFF061021)),
            ) {
                Text("حفظ التعديلات", fontWeight = FontWeight.Black)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", color = ArenaColors.TextMuted) } },
    )
}

@Composable
private fun AddLiveQuestionDialog(
    onDismiss: () -> Unit,
    onAdd: (DraftLiveQuestion) -> Unit,
    onError: (String) -> Unit = {},
) {
    var category by remember { mutableStateOf(AbaqiraQuestionBank.categories.first()) }
    var type by remember { mutableStateOf(LiveQuestionType.MCQ) }
    var difficulty by remember { mutableStateOf(LiveDifficulty.MEDIUM) }
    var questionText by remember { mutableStateOf("") }
    var imageBase64 by remember { mutableStateOf("") }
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
                QuestionImagePickerField(
                    imageBase64 = imageBase64,
                    onDarkBackground = true,
                    accentColor = ArenaColors.Gold,
                    onImagePicked = { b64 -> imageBase64 = b64 },
                    onRemoveImage = { imageBase64 = "" },
                    onError = onError,
                )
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
                            imageBase64 = imageBase64,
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
    teamCount: Int,
    initialTeamA: String,
    initialTeamB: String,
    initialTeamC: String,
    initialTeamD: String,
    initialRound: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String?, String?) -> Unit,
) {
    var teamA by remember { mutableStateOf(initialTeamA) }
    var teamB by remember { mutableStateOf(initialTeamB) }
    var teamC by remember { mutableStateOf(initialTeamC) }
    var teamD by remember { mutableStateOf(initialTeamD) }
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
        title = { Text("تعديل أسماء الفرق والجولة", color = ArenaColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = teamA, onValueChange = { teamA = it }, label = { Text("🔵 اسم الفريق الأول") }, colors = fieldColors, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = teamB, onValueChange = { teamB = it }, label = { Text("🔴 اسم الفريق الثاني") }, colors = fieldColors, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (teamCount >= 3) {
                    OutlinedTextField(value = teamC, onValueChange = { teamC = it }, label = { Text("🟢 اسم الفريق الثالث") }, colors = fieldColors, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                if (teamCount >= 4) {
                    OutlinedTextField(value = teamD, onValueChange = { teamD = it }, label = { Text("🟣 اسم الفريق الرابع") }, colors = fieldColors, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(value = round, onValueChange = { round = it }, label = { Text("اسم الجولة الحالية") }, colors = fieldColors, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        teamA,
                        teamB,
                        round,
                        if (teamCount >= 3) teamC else null,
                        if (teamCount >= 4) teamD else null,
                    )
                },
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
