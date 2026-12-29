package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LiveMatch
import com.example.data.LiveVoiceMode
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
    val Gold = Color(0xFFFBBF24)
    val GoldLight = Color(0xFFFDE68A)
    val Emerald = Color(0xFF10B981)
    val Crimson = Color(0xFFEF4444)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextMuted = Color(0xFF94A3B8)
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
            )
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
            // Center gold spark divider
            val midX = w * animatedRatio
            drawRect(color = ArenaColors.Gold, topLeft = Offset(midX - 2.dp.toPx(), 0f), size = Size(4.dp.toPx(), h))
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
    modifier: Modifier = Modifier,
) {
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
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (isSpeaking) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = ArenaColors.Emerald, modifier = Modifier.size(14.dp))
                }
                Text(
                    text = if (isBuzzed) "ضغط البازر!" else teamLabel,
                    color = if (isBuzzed) ArenaColors.GoldLight else accentColor,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            Text(
                text = teamName,
                color = ArenaColors.TextPrimary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = score.toString(),
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (streak >= 2L) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = ArenaColors.Gold, modifier = Modifier.size(13.dp))
                        Text("$streak", color = ArenaColors.GoldLight, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    text = "${memberNames.size} لاعب",
                    color = ArenaColors.TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            if (captainName.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = ArenaColors.Gold, modifier = Modifier.size(12.dp))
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
                    color = accentColor.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f)),
                    modifier = Modifier.clickable(onClick = onJoinClick).testTag("join_team_$teamLabel"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = accentColor, modifier = Modifier.size(14.dp))
                        Text("انضم", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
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
    modifier: Modifier = Modifier,
) {
    val canSpeak = match.canUserSpeak(currentUserId, isAdmin)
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
        remoteSpeakingRecent && match.activeSpeakerRole == "HOST" -> ArenaColors.Gold
        remoteSpeakingRecent && match.activeSpeakerRole == "TEAM_A" -> ArenaColors.TeamA
        remoteSpeakingRecent && match.activeSpeakerRole == "TEAM_B" -> ArenaColors.TeamB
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
                // Live Mic Button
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
                            imageVector = when {
                                isMicOn -> Icons.Filled.Mic
                                canSpeak -> Icons.Filled.MicOff
                                else -> Icons.Filled.MicOff
                            },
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
