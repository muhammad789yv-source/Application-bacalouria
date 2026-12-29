package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AudienceReaction
import com.example.data.LiveAudienceMember
import com.example.data.LiveExtraTeam
import com.example.data.LiveMatch
import com.example.data.LiveTeamSlot
import com.example.data.LiveVoiceMode
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

object ArenaColors {
    val StageDeep = Color(0xFF060C1D)
    val StageMid = Color(0xFF0C1A3B)
    val StageTeal = Color(0xFF092A2D)
    val CardGlass = Color(0xFF121E3A)
    val CardBorder = Color(0xFF283A63)
    val TeamA = Color(0xFF38BDF8)
    val TeamADeep = Color(0xFF0C4A6E)
    val TeamB = Color(0xFFFB7185)
    val TeamBDeep = Color(0xFF881337)
    val TeamC = Color(0xFF34D399)
    val TeamCDeep = Color(0xFF065F46)
    val TeamD = Color(0xFFA78BFA)
    val TeamDDeep = Color(0xFF4C1D95)
    val Gold = Color(0xFFFBBF24)
    val GoldLight = Color(0xFFFDE68A)
    val Emerald = Color(0xFF10B981)
    val Crimson = Color(0xFFEF4444)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextMuted = Color(0xFF94A3B8)

    fun accentForTeam(key: String): Color = when (key.uppercase()) {
        "A", "TEAM_A" -> TeamA
        "B", "TEAM_B" -> TeamB
        "C", "TEAM_C" -> TeamC
        "D", "TEAM_D" -> TeamD
        "HOST" -> Gold
        else -> TextMuted
    }

    fun deepForTeam(key: String): Color = when (key.uppercase()) {
        "A", "TEAM_A" -> TeamADeep
        "B", "TEAM_B" -> TeamBDeep
        "C", "TEAM_C" -> TeamCDeep
        "D", "TEAM_D" -> TeamDDeep
        else -> CardGlass
    }

    fun badgeEmojiForTeam(key: String): String = when (key.uppercase()) {
        "A", "TEAM_A" -> "🔵"
        "B", "TEAM_B" -> "🔴"
        "C", "TEAM_C" -> "🟢"
        "D", "TEAM_D" -> "🟣"
        else -> "⚪"
    }
}

@Composable
fun PulsingLiveDot(
    color: Color = ArenaColors.Crimson,
    size: Dp = 8.dp,
    modifier: Modifier = Modifier,
) {
    val tr = rememberInfiniteTransition(label = "live_dot")
    val alpha by tr.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "live_dot_alpha",
    )
    Box(
        modifier = modifier
            .size(size)
            .alpha(alpha)
            .background(color, CircleShape),
    )
}

@Composable
fun StudioTimerRing(
    remainingSeconds: Int,
    totalSeconds: Int,
    running: Boolean,
    size: Dp = 84.dp,
    modifier: Modifier = Modifier,
) {
    val safeTotal = totalSeconds.coerceAtLeast(1)
    val targetFraction = (remainingSeconds.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 280),
        label = "timer_ring",
    )
    val isUrgent = running && remainingSeconds in 1..5
    val ringColor by animateColorAsState(
        targetValue = when {
            remainingSeconds <= 5 && running -> ArenaColors.Crimson
            remainingSeconds <= 10 && running -> Color(0xFFF97316)
            running -> ArenaColors.Gold
            else -> ArenaColors.TextMuted
        },
        label = "timer_color",
    )
    val pulse = if (isUrgent) {
        val tr = rememberInfiniteTransition(label = "urgent_pulse")
        tr.animateFloat(
            initialValue = 1f,
            targetValue = 1.09f,
            animationSpec = infiniteRepeatable(tween(320), RepeatMode.Reverse),
            label = "urgent_scale",
        ).value
    } else 1f

    Box(
        modifier = modifier.size(size).scale(pulse),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokePx = 7.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawCircle(
                color = ArenaColors.CardBorder.copy(alpha = 0.55f),
                radius = (this.size.minDimension - strokePx) / 2f,
                style = Stroke(width = strokePx),
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedFraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = remainingSeconds.coerceAtLeast(0).toString(),
                color = ringColor,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = if (running) "ثانية" else "موقوف",
                color = ArenaColors.TextMuted,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun ScoreTugOfWarBar(
    teamAName: String,
    teamAScore: Long,
    teamBName: String,
    teamBScore: Long,
    modifier: Modifier = Modifier,
) {
    val safeA = teamAScore.coerceAtLeast(0L).toFloat()
    val safeB = teamBScore.coerceAtLeast(0L).toFloat()
    val targetRatio = if (safeA + safeB <= 0f) 0.5f else (safeA / (safeA + safeB)).coerceIn(0.12f, 0.88f)
    val animatedRatio by animateFloatAsState(
        targetValue = targetRatio,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 220f),
        label = "tug_ratio",
    )
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "$teamAName • $teamAScore",
                color = ArenaColors.TeamA,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "$teamBScore • $teamBName",
                color = ArenaColors.TeamB,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(5.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp)),
        ) {
            val w = size.width
            val h = size.height
            drawRect(color = ArenaColors.TeamB, size = Size(w, h))
            drawRect(color = ArenaColors.TeamA, size = Size(w * animatedRatio, h))
            val midX = w * animatedRatio
            drawRect(color = ArenaColors.Gold, topLeft = Offset(midX - 2.dp.toPx(), 0f), size = Size(4.dp.toPx(), h))
        }
    }
}

@Composable
fun MultiTeamScoreStandingsBar(
    slots: List<LiveTeamSlot>,
    modifier: Modifier = Modifier,
) {
    if (slots.size <= 2) {
        val a = slots.getOrNull(0)
        val b = slots.getOrNull(1)
        if (a != null && b != null) {
            ScoreTugOfWarBar(
                teamAName = a.name,
                teamAScore = a.score,
                teamBName = b.name,
                teamBScore = b.score,
                modifier = modifier,
            )
        }
        return
    }
    val weights = slots.map { it.score.coerceAtLeast(0L).toFloat() }
    val total = weights.sum()
    val fractions = if (total <= 0f) {
        List(slots.size) { 1f / slots.size }
    } else {
        // Guarantee a tiny sliver so every team remains visible
        val raw = weights.map { (it / total).coerceAtLeast(0.08f) }
        val rSum = raw.sum()
        raw.map { it / rSum }
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            slots.forEach { slot ->
                Text(
                    text = "${slot.key}: ${slot.score}",
                    color = ArenaColors.accentForTeam(slot.key),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(ArenaColors.StageDeep),
        ) {
            slots.forEachIndexed { idx, slot ->
                val f by animateFloatAsState(
                    targetValue = fractions.getOrElse(idx) { 0.25f },
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 240f),
                    label = "multi_bar_${slot.key}",
                )
                Box(
                    modifier = Modifier
                        .weight(f.coerceAtLeast(0.05f))
                        .height(10.dp)
                        .background(ArenaColors.accentForTeam(slot.key)),
                )
            }
        }
    }
}

@Composable
fun AudienceFanWarBar(
    slots: List<LiveTeamSlot>,
    audience: List<LiveAudienceMember>,
    modifier: Modifier = Modifier,
) {
    val activeCheers = audience.filter { it.cheeringTeam != "NONE" }
    val totalCheers = activeCheers.size
    val counts = slots.associate { slot ->
        slot.key to activeCheers.count { it.cheeringTeam == slot.key }
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = ArenaColors.CardGlass.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, ArenaColors.CardBorder),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "🔥 معركة الجماهير",
                    color = ArenaColors.GoldLight,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    if (totalCheers > 0) "$totalCheers مشجع نشط" else "كن أول مشجع!",
                    color = ArenaColors.TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(ArenaColors.StageDeep),
            ) {
                if (totalCheers == 0) {
                    slots.forEach { slot ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(12.dp)
                                .background(ArenaColors.accentForTeam(slot.key).copy(alpha = 0.28f)),
                        )
                    }
                } else {
                    slots.forEach { slot ->
                        val c = counts[slot.key] ?: 0
                        if (c > 0) {
                            val pct = c.toFloat() / totalCheers.toFloat()
                            val animPct by animateFloatAsState(targetValue = pct, animationSpec = spring(stiffness = 220f), label = "fan_${slot.key}")
                            Box(
                                modifier = Modifier
                                    .weight(animPct.coerceAtLeast(0.05f))
                                    .height(12.dp)
                                    .background(ArenaColors.accentForTeam(slot.key)),
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                slots.forEach { slot ->
                    val c = counts[slot.key] ?: 0
                    val pct = if (totalCheers == 0) 0 else ((c * 100f) / totalCheers).roundToInt()
                    Text(
                        text = "${slot.key}: $pct%",
                        color = ArenaColors.accentForTeam(slot.key),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun LiveReactionQuickBar(
    onReact: (AudienceReaction) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        contentPadding = PaddingValues(horizontal = 2.dp),
    ) {
        items(AudienceReaction.entries, key = { it.name }) { rx ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ArenaColors.CardGlass.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, ArenaColors.Gold.copy(alpha = 0.35f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { onReact(rx) }
                    .semantics { contentDescription = "إرسال تفاعل ${rx.labelAr}" }
                    .testTag("reaction_chip_${rx.name}"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(rx.emoji, fontSize = 18.sp)
                }
            }
        }
    }
}

private data class FloatingBurst(
    val id: String,
    val emoji: String,
    val xFraction: Float,
)

@Composable
fun FloatingReactionOverlay(
    audience: List<LiveAudienceMember>,
    modifier: Modifier = Modifier,
) {
    val bursts = remember { mutableStateListOf<FloatingBurst>() }
    val seenMap = remember { mutableMapOf<String, Long>() }

    val signature = audience.map { "${it.uid}:${it.reactionAtMs}:${it.reaction}" }
    LaunchedEffect(signature) {
        val now = System.currentTimeMillis()
        audience.forEach { member ->
            val rx = member.reactionEnum ?: return@forEach
            val prevAt = seenMap[member.uid] ?: 0L
            if (member.reactionAtMs > prevAt && (now - member.reactionAtMs) < 12_000L) {
                seenMap[member.uid] = member.reactionAtMs
                val seed = abs((member.uid.hashCode() + member.reactionAtMs).hashCode())
                val xFrac = 0.14f + (seed % 72) / 100f
                bursts.add(FloatingBurst(id = "${member.uid}_${member.reactionAtMs}", emoji = rx.emoji, xFraction = xFrac))
                if (bursts.size > 16) bursts.removeAt(0)
            } else if (prevAt == 0L) {
                seenMap[member.uid] = member.reactionAtMs
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        bursts.forEach { burst ->
            val progress = remember(burst.id) { Animatable(0f) }
            LaunchedEffect(burst.id) {
                progress.animateTo(1f, animationSpec = tween(durationMillis = 2400, easing = LinearEasing))
                delay(50L)
                bursts.removeAll { it.id == burst.id }
            }
            val y = heightPx * (0.78f - progress.value * 0.62f)
            val sway = sin(progress.value * 6.5f) * 18f
            val x = widthPx * burst.xFraction + sway
            val alpha = when {
                progress.value < 0.15f -> progress.value / 0.15f
                progress.value > 0.72f -> (1f - progress.value) / 0.28f
                else -> 1f
            }.coerceIn(0f, 1f)
            val scale = 0.8f + progress.value * 0.55f

            Text(
                text = burst.emoji,
                fontSize = 28.sp,
                modifier = Modifier
                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .scale(scale)
                    .alpha(alpha),
            )
        }
    }
}

@Composable
fun LiveVoiceWaveform(
    level: Int,
    color: Color,
    barCount: Int = 9,
    modifier: Modifier = Modifier,
) {
    val active = level > 3
    val infinite = rememberInfiniteTransition(label = "wave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "wave_phase",
    )
    Canvas(modifier = modifier.height(22.dp).width(58.dp)) {
        val gap = 2.5.dp.toPx()
        val barW = (size.width - gap * (barCount - 1)) / barCount
        val norm = (level / 100f).coerceIn(0f, 1f)
        for (i in 0 until barCount) {
            val wave = if (active) (0.35f + 0.65f * ((sin(phase + i * 0.9f) + 1f) / 2f)) else 0.16f
            val h = (size.height * (if (active) (0.2f + 0.8f * norm * wave) else 0.18f)).coerceAtLeast(3.dp.toPx())
            val x = i * (barW + gap)
            drawRoundRect(
                color = if (active) color else ArenaColors.TextMuted.copy(alpha = 0.4f),
                topLeft = Offset(x, (size.height - h) / 2f),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}

@Composable
fun ArenaTeamPodiumCard(
    teamLabel: String,
    teamName: String,
    score: Long,
    streak: Long,
    memberNames: List<String>,
    captainName: String,
    accentColor: Color,
    deepColor: Color,
    isMyTeam: Boolean,
    isBuzzed: Boolean,
    isSpeaking: Boolean,
    canJoin: Boolean,
    onJoinClick: () -> Unit,
    maxMembers: Int = 5,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val teamFull = memberNames.size >= maxMembers
    val borderColor = when {
        isBuzzed -> ArenaColors.Gold
        isSpeaking -> ArenaColors.Emerald
        isMyTeam -> accentColor
        else -> accentColor.copy(alpha = 0.35f)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(if (isBuzzed || isSpeaking) 2.dp else 1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .background(Brush.verticalGradient(listOf(deepColor.copy(alpha = 0.88f), ArenaColors.CardGlass.copy(alpha = 0.96f))))
                .padding(if (compact) 10.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (isSpeaking) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = "يتحدث الآن", tint = ArenaColors.Emerald, modifier = Modifier.size(14.dp))
                }
                Text(
                    text = if (isBuzzed) "ضغط البازر!" else "فريق $teamLabel",
                    color = if (isBuzzed) ArenaColors.GoldLight else accentColor,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            Text(
                text = teamName,
                color = ArenaColors.TextPrimary,
                style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = score.toString(),
                color = Color.White,
                fontSize = if (compact) 25.sp else 30.sp,
                fontWeight = FontWeight.Black,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (streak >= 2L) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocalFireDepartment, contentDescription = "سلسلة إجابات صحيحة", tint = ArenaColors.Gold, modifier = Modifier.size(13.dp))
                        Text("$streak", color = ArenaColors.GoldLight, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    text = "${memberNames.size}/$maxMembers",
                    color = if (teamFull) ArenaColors.GoldLight else ArenaColors.TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (teamFull) FontWeight.Bold else FontWeight.Normal,
                )
            }
            if (!compact && captainName.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = "كابتن الفريق", tint = ArenaColors.Gold, modifier = Modifier.size(12.dp))
                    Text(
                        text = captainName,
                        color = ArenaColors.TextPrimary.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            if (isMyTeam) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor.copy(alpha = 0.22f),
                ) {
                    Text(
                        text = "فريقك ✓",
                        color = accentColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            } else if (canJoin) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (teamFull) ArenaColors.CardBorder.copy(alpha = 0.4f) else accentColor.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, if (teamFull) ArenaColors.CardBorder else accentColor.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(enabled = !teamFull, onClick = onJoinClick)
                        .testTag("join_team_$teamLabel"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (!teamFull) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = accentColor, modifier = Modifier.size(14.dp))
                        }
                        Text(
                            if (teamFull) "مكتمل" else "انضم",
                            color = if (teamFull) ArenaColors.TextMuted else ArenaColors.TextPrimary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LiveVoiceStudioDock(
    match: LiveMatch,
    currentUserId: String,
    isAdmin: Boolean,
    isMicOn: Boolean,
    localLevel: Int,
    speakerphoneOn: Boolean,
    outputMuted: Boolean,
    onToggleMic: () -> Unit,
    onToggleSpeakerphone: () -> Unit,
    onToggleOutputMute: () -> Unit,
    onHostChangeVoiceMode: (LiveVoiceMode) -> Unit,
    extraTeams: List<LiveExtraTeam> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val canSpeak = match.canUserSpeak(currentUserId, isAdmin, extraTeams)
    val remoteSpeakingRecent = (System.currentTimeMillis() - match.activeSpeakerUpdatedAtMs) < 3500L && match.activeSpeakerUid.isNotBlank()
    val shownName = when {
        isMicOn -> "أنت تتحدث الآن"
        remoteSpeakingRecent -> match.activeSpeakerName.ifBlank { "مشارك" }
        else -> match.voiceModeEnum.labelAr
    }
    val shownLevel = when {
        isMicOn -> localLevel
        remoteSpeakingRecent -> match.activeSpeakerLevel.toInt()
        else -> 0
    }
    val accent = when {
        isMicOn -> ArenaColors.Emerald
        remoteSpeakingRecent -> ArenaColors.accentForTeam(match.activeSpeakerRole)
        else -> ArenaColors.TextMuted
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = ArenaColors.CardGlass.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, if (isMicOn || remoteSpeakingRecent) accent.copy(alpha = 0.8f) else ArenaColors.CardBorder),
        shadowElevation = 10.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = when {
                        isMicOn -> ArenaColors.Emerald
                        canSpeak -> ArenaColors.Gold
                        else -> ArenaColors.CardBorder.copy(alpha = 0.6f)
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canSpeak || isMicOn, onClick = onToggleMic)
                        .testTag("live_voice_mic_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isMicOn) Icons.Filled.Mic else Icons.Filled.MicOff,
                            contentDescription = if (isMicOn) "إغلاق الميكروفون" else "تشغيل الميكروفون",
                            tint = if (isMicOn || canSpeak) Color(0xFF061021) else ArenaColors.TextMuted,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(
                            imageVector = if (isMicOn || remoteSpeakingRecent) Icons.Filled.RecordVoiceOver else Icons.Filled.Hearing,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (!match.voiceEnabled) "الصوت مكتوم من المالك" else shownName,
                            color = ArenaColors.TextPrimary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = when {
                            isMicOn -> "صوتك مباشر على الهواء..."
                            !match.voiceEnabled -> "بانتظار فتح الصوت"
                            !canSpeak -> "مسموح فقط لـ: ${match.voiceModeEnum.labelAr}"
                            else -> "اضغط زر المايك للتحدث مباشرة"
                        },
                        color = ArenaColors.TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }

                LiveVoiceWaveform(level = shownLevel, color = accent)

                IconButton(
                    onClick = onToggleSpeakerphone,
                    modifier = Modifier.testTag("live_voice_speaker_button"),
                ) {
                    Icon(
                        imageVector = if (speakerphoneOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.Filled.PhoneInTalk,
                        contentDescription = if (speakerphoneOn) "مكبر الصوت" else "سماعة الأذن",
                        tint = if (speakerphoneOn) ArenaColors.TeamA else ArenaColors.TextMuted,
                    )
                }

                IconButton(
                    onClick = onToggleOutputMute,
                    modifier = Modifier.testTag("live_voice_output_mute_button"),
                ) {
                    Icon(
                        imageVector = if (outputMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.Filled.GraphicEq,
                        contentDescription = if (outputMuted) "إلغاء كتم السماع" else "كتم السماع",
                        tint = if (outputMuted) ArenaColors.Crimson else ArenaColors.Emerald,
                    )
                }
            }

            if (isAdmin) {
                Spacer(Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                ) {
                    items(LiveVoiceMode.entries) { vm ->
                        FilterChip(
                            selected = match.voiceModeEnum == vm,
                            onClick = { onHostChangeVoiceMode(vm) },
                            label = {
                                Text(
                                    vm.shortAr,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ArenaColors.Gold.copy(alpha = 0.25f),
                                selectedLabelColor = ArenaColors.GoldLight,
                                containerColor = ArenaColors.StageDeep.copy(alpha = 0.7f),
                                labelColor = ArenaColors.TextMuted,
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (match.voiceModeEnum == vm) ArenaColors.Gold else ArenaColors.CardBorder,
                            ),
                        )
                    }
                }
            }
        }
    }
}
