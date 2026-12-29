package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LiveAudienceMember
import com.example.data.LiveExtraTeam
import com.example.data.LiveMatch
import com.example.data.LiveMatchAnalytics
import com.example.data.ScoreProgressionPoint
import java.util.Locale

@Composable
fun LiveArenaAnalyticsTab(
    match: LiveMatch,
    analytics: LiveMatchAnalytics?,
    extraTeams: List<LiveExtraTeam> = emptyList(),
    audience: List<LiveAudienceMember> = emptyList(),
) {
    val context = LocalContext.current
    val slots = remember(match, extraTeams) { match.allTeamSlots(extraTeams) }
    val ranked = remember(slots) { slots.sortedByDescending { it.score } }
    val teamNameByKey = remember(slots) { slots.associate { it.key to it.name } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Winner / Live Standing Card (2–4 teams)
        item {
            val topScore = ranked.firstOrNull()?.score ?: 0L
            val leaders = ranked.filter { it.score == topScore }
            val winnerLabel = if (leaders.size == 1) {
                "المتقدم: ${leaders.first().name}"
            } else {
                "تعادل متكافئ بين ${leaders.size} فرق!"
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, ArenaColors.Gold.copy(alpha = 0.6f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF3B2506), ArenaColors.CardGlass, ArenaColors.TeamADeep.copy(alpha = 0.6f)),
                            ),
                        )
                        .padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(shape = CircleShape, color = ArenaColors.Gold.copy(alpha = 0.2f), modifier = Modifier.size(44.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = ArenaColors.Gold, modifier = Modifier.size(24.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(winnerLabel, color = ArenaColors.GoldLight, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                            Text(
                                ranked.joinToString("  •  ") { "${it.name}: ${it.score}" },
                                color = ArenaColors.TextPrimary.copy(alpha = 0.9f),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val summary = buildString {
                                appendLine("🏆 تقرير حلبة العباقرة: ${match.title}")
                                ranked.forEachIndexed { idx, slot ->
                                    appendLine("${idx + 1}. ${ArenaColors.badgeEmojiForTeam(slot.key)} ${slot.name}: ${slot.score} نقطة (${slot.correct}/${slot.answered} صح)")
                                }
                                if (match.audienceEnabled) {
                                    appendLine("👥 الجمهور المتصل: ${audience.size} مشاهد")
                                }
                                appendLine("🎙️ المقدم/المالك: ${match.hostName}")
                                analytics?.mvpList?.firstOrNull()?.let {
                                    appendLine("⭐ نجم المباراة: ${it.userName} (${it.netPoints} نقطة)")
                                }
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }
                            context.startActivity(Intent.createChooser(intent, "مشاركة تقرير المباراة"))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ArenaColors.Gold, contentColor = Color(0xFF0A1224)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("مشاركة تقرير المباراة الكامل", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Ranked Multi-Team Standings (especially rich for 3–4 teams)
        if (slots.size >= 3) {
            item {
                Text("الترتيب المباشر للفرق", color = ArenaColors.GoldLight, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            itemsIndexed(ranked, key = { _, s -> s.key }) { idx, slot ->
                val accent = ArenaColors.accentForTeam(slot.key)
                val acc = if (slot.answered == 0L) 0 else ((slot.correct * 100f) / slot.answered).toInt()
                val avgSec = if (slot.avgMs <= 0L) "—" else String.format(Locale.US, "%.1fث", slot.avgMs / 1000f)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ArenaColors.CardGlass,
                    border = BorderStroke(1.dp, if (idx == 0) ArenaColors.Gold else accent.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (idx == 0) ArenaColors.Gold else accent.copy(alpha = 0.2f),
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("${idx + 1}", color = if (idx == 0) Color(0xFF061021) else accent, fontWeight = FontWeight.Black)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(slot.name, color = ArenaColors.TextPrimary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("الدقة: $acc% • السرعة: $avgSec • اللاعبون: ${slot.memberNames.size}", color = ArenaColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                        }
                        Text("${slot.score} ن", color = accent, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        // Audience Pulse Summary Card
        if (match.audienceEnabled) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ArenaColors.CardGlass,
                    border = BorderStroke(1.dp, ArenaColors.CardBorder),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Groups, contentDescription = null, tint = ArenaColors.TeamA, modifier = Modifier.size(18.dp))
                            Text("ملخص الجمهور والتفاعل", color = ArenaColors.TextPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text("👁 ${audience.size}/${match.safeMaxSpectators}", color = ArenaColors.GoldLight, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        AudienceFanWarBar(slots = slots, audience = audience)
                    }
                }
            }
        }

        // Head-to-Head KPIs (Teams A & B)
        if (slots.size == 2) {
            item {
                val accA = ((analytics?.teamAAccuracy ?: 0f) * 100).toInt()
                val accB = ((analytics?.teamBAccuracy ?: 0f) * 100).toInt()
                val avgA = String.format(Locale.US, "%.1fث", analytics?.teamAAvgSec ?: 0f)
                val avgB = String.format(Locale.US, "%.1fث", analytics?.teamBAvgSec ?: 0f)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricDuelCard(
                        title = "نسبة الدقة",
                        teamAValue = "$accA%",
                        teamBValue = "$accB%",
                        icon = Icons.Filled.Analytics,
                        modifier = Modifier.weight(1f),
                    )
                    MetricDuelCard(
                        title = "متوسط السرعة",
                        teamAValue = avgA,
                        teamBValue = avgB,
                        icon = Icons.Filled.Speed,
                        modifier = Modifier.weight(1f),
                    )
                    MetricDuelCard(
                        title = "خطف الأسئلة",
                        teamAValue = "${analytics?.teamASteals ?: 0}",
                        teamBValue = "${analytics?.teamBSteals ?: 0}",
                        icon = Icons.Filled.Bolt,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Score Progression Line Chart (A vs B)
        if (analytics != null && analytics.scoreTimeline.size >= 2 && slots.size == 2) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ArenaColors.CardGlass,
                    border = BorderStroke(1.dp, ArenaColors.CardBorder),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "تطور النقاط عبر الأسئلة",
                            color = ArenaColors.TextPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(8.dp))
                        ScoreProgressionChart(
                            points = analytics.scoreTimeline,
                            modifier = Modifier.fillMaxWidth().height(160.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            LegendDot(color = ArenaColors.TeamA, label = match.teamAName)
                            LegendDot(color = ArenaColors.TeamB, label = match.teamBName)
                        }
                    }
                }
            }
        }

        // Category Breakdown
        if (analytics != null && analytics.categoryStats.isNotEmpty() && slots.size == 2) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ArenaColors.CardGlass,
                    border = BorderStroke(1.dp, ArenaColors.CardBorder),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "تحليل التفوق حسب التصنيف",
                            color = ArenaColors.TextPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        analytics.categoryStats.forEach { stat ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(stat.category, color = ArenaColors.TextPrimary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${stat.teamACorrect}/${stat.teamAAnswered}  مقابل  ${stat.teamBCorrect}/${stat.teamBAnswered}",
                                        color = ArenaColors.TextMuted,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(7.dp)
                                            .background(ArenaColors.StageDeep, RoundedCornerShape(4.dp)),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(stat.teamAAccuracy.coerceIn(0f, 1f))
                                                .height(7.dp)
                                                .background(ArenaColors.TeamA, RoundedCornerShape(4.dp)),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(7.dp)
                                            .background(ArenaColors.StageDeep, RoundedCornerShape(4.dp)),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(stat.teamBAccuracy.coerceIn(0f, 1f))
                                                .height(7.dp)
                                                .background(ArenaColors.TeamB, RoundedCornerShape(4.dp)),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // MVP Leaderboard (supports A..D)
        if (analytics != null && analytics.mvpList.isNotEmpty()) {
            item {
                Text(
                    "نجوم المباراة (MVP)",
                    color = ArenaColors.GoldLight,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            itemsIndexed(analytics.mvpList) { idx, player ->
                val accent = ArenaColors.accentForTeam(player.team)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ArenaColors.CardGlass,
                    border = BorderStroke(1.dp, if (idx == 0) ArenaColors.Gold else ArenaColors.CardBorder),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (idx == 0) ArenaColors.Gold else accent.copy(alpha = 0.25f),
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (idx == 0) {
                                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = Color(0xFF061021), modifier = Modifier.size(18.dp))
                                } else {
                                    Text("${idx + 1}", color = accent, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(player.userName, color = ArenaColors.TextPrimary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${teamNameByKey[player.team] ?: player.team} • ${player.correctCount}/${player.totalCount} صح",
                                color = ArenaColors.TextMuted,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        Text(
                            "${player.netPoints} ن",
                            color = if (idx == 0) ArenaColors.GoldLight else accent,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
        } else {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ArenaColors.CardGlass,
                    border = BorderStroke(1.dp, ArenaColors.CardBorder),
                ) {
                    Text(
                        "التحليل التفصيلي سيظهر تلقائياً بمجرد بدء احتساب أول إجابة من المالك.",
                        color = ArenaColors.TextMuted,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }

        item { Spacer(Modifier.height(104.dp)) }
    }
}

@Composable
private fun MetricDuelCard(
    title: String,
    teamAValue: String,
    teamBValue: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = ArenaColors.CardGlass,
        border = BorderStroke(1.dp, ArenaColors.CardBorder),
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = ArenaColors.Gold, modifier = Modifier.size(16.dp))
            Spacer(Modifier.height(2.dp))
            Text(title, color = ArenaColors.TextMuted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(teamAValue, color = ArenaColors.TeamA, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
            Text(teamBValue, color = ArenaColors.TeamB, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
        Text(label, color = ArenaColors.TextMuted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ScoreProgressionChart(
    points: List<ScoreProgressionPoint>,
    modifier: Modifier = Modifier,
) {
    val maxVal = points.maxOf { maxOf(it.teamAScore, it.teamBScore) }.coerceAtLeast(20L).toFloat()
    val minVal = points.minOf { minOf(it.teamAScore, it.teamBScore, 0L) }.toFloat()
    val range = (maxVal - minVal).coerceAtLeast(1f)

    Canvas(modifier = modifier) {
        val pad = 12.dp.toPx()
        val w = size.width - pad * 2
        val h = size.height - pad * 2
        val stepX = if (points.size <= 1) w else w / (points.size - 1)

        for (i in 0..3) {
            val y = pad + (h * i / 3f)
            drawLine(
                color = ArenaColors.CardBorder.copy(alpha = 0.5f),
                start = Offset(pad, y),
                end = Offset(size.width - pad, y),
                strokeWidth = 1.dp.toPx(),
            )
        }

        val pathA = Path()
        val pathB = Path()
        points.forEachIndexed { idx, p ->
            val x = pad + idx * stepX
            val yA = pad + h - ((p.teamAScore - minVal) / range) * h
            val yB = pad + h - ((p.teamBScore - minVal) / range) * h
            if (idx == 0) {
                pathA.moveTo(x, yA)
                pathB.moveTo(x, yB)
            } else {
                pathA.lineTo(x, yA)
                pathB.lineTo(x, yB)
            }
            drawCircle(ArenaColors.TeamA, radius = 3.5.dp.toPx(), center = Offset(x, yA))
            drawCircle(ArenaColors.TeamB, radius = 3.5.dp.toPx(), center = Offset(x, yB))
        }
        drawPath(pathA, ArenaColors.TeamA, style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(pathB, ArenaColors.TeamB, style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
