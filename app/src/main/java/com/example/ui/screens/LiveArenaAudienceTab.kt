package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AudienceReaction
import com.example.data.LiveAudienceMember
import com.example.data.LiveExtraTeam
import com.example.data.LiveMatch
import com.example.data.LiveMatchMessage

@Composable
fun LiveArenaAudienceTab(
    match: LiveMatch,
    extraTeams: List<LiveExtraTeam>,
    audience: List<LiveAudienceMember>,
    messages: List<LiveMatchMessage>,
    currentUserId: String,
    myRole: String,
    isAdmin: Boolean,
    onSelectCheeringTeam: (String) -> Unit,
    onSendReaction: (AudienceReaction) -> Unit,
    onSendMessage: (String) -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    val slots = remember(match, extraTeams) { match.allTeamSlots(extraTeams) }
    val myMember = audience.firstOrNull { it.uid == currentUserId }
    val myCheer = myMember?.cheeringTeam ?: "NONE"
    val canChat = isAdmin || myRole != "SPECTATOR" || match.audienceChatEnabled

    Column(modifier = Modifier.fillMaxSize().padding(bottom = 112.dp)) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Audience Header Banner
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, ArenaColors.Gold.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(ArenaColors.StageMid, ArenaColors.TeamADeep.copy(alpha = 0.55f), ArenaColors.StageMid),
                                ),
                            )
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ArenaColors.Gold.copy(alpha = 0.2f),
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Visibility, contentDescription = "الجمهور المباشر", tint = ArenaColors.GoldLight, modifier = Modifier.size(22.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "مدرّج الجمهور المباشر",
                                color = ArenaColors.TextPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                            )
                            Text(
                                text = if (match.audienceEnabled) {
                                    "👥 ${audience.size} مشاهد متصل • السعة القصوى ${match.safeMaxSpectators}"
                                } else {
                                    "الجمهور مغلق مؤقتاً من المالك"
                                },
                                color = ArenaColors.GoldLight,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }

            if (match.audienceEnabled) {
                // Cheering Team Picker
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "اختر الفريق اللي بتشجعه",
                            color = ArenaColors.TextPrimary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(slots, key = { it.key }) { slot ->
                                val accent = ArenaColors.accentForTeam(slot.key)
                                val selected = myCheer == slot.key
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectCheeringTeam(slot.key) },
                                    label = {
                                        Text(
                                            "${ArenaColors.badgeEmojiForTeam(slot.key)} ${slot.name}",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = accent.copy(alpha = 0.28f),
                                        selectedLabelColor = ArenaColors.TextPrimary,
                                        containerColor = ArenaColors.CardGlass,
                                        labelColor = ArenaColors.TextMuted,
                                    ),
                                    border = BorderStroke(1.dp, if (selected) accent else ArenaColors.CardBorder),
                                    modifier = Modifier.testTag("cheer_team_${slot.key}"),
                                )
                            }
                            item {
                                val selected = myCheer == "NONE"
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectCheeringTeam("NONE") },
                                    label = { Text("محايد", style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ArenaColors.Gold.copy(alpha = 0.2f),
                                        selectedLabelColor = ArenaColors.GoldLight,
                                        containerColor = ArenaColors.CardGlass,
                                        labelColor = ArenaColors.TextMuted,
                                    ),
                                    border = BorderStroke(1.dp, if (selected) ArenaColors.Gold else ArenaColors.CardBorder),
                                )
                            }
                        }
                    }
                }

                // Fan War Progress Bar
                item {
                    AudienceFanWarBar(slots = slots, audience = audience)
                }

                // Quick Reaction Burst Bar
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "تفاعل فوري على المسرح",
                            color = ArenaColors.TextMuted,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        LiveReactionQuickBar(onReact = onSendReaction)
                    }
                }

                // Active Audience Viewers Strip
                if (audience.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Filled.Groups, contentDescription = null, tint = ArenaColors.TeamA, modifier = Modifier.size(16.dp))
                                Text(
                                    "المتواجدون الآن (${audience.size})",
                                    color = ArenaColors.TextPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(audience.take(40), key = { it.uid.ifBlank { it.id } }) { viewer ->
                                    val dotColor = ArenaColors.accentForTeam(viewer.cheeringTeam)
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = ArenaColors.CardGlass,
                                        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f)),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Box(modifier = Modifier.size(7.dp).background(dotColor, CircleShape))
                                            Text(
                                                viewer.displayName,
                                                color = ArenaColors.TextPrimary,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                            )
                                            viewer.reactionEnum?.let { rx ->
                                                Text(rx.emoji, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Live Chat Header
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Icon(Icons.Filled.ChatBubbleOutline, contentDescription = null, tint = ArenaColors.GoldLight, modifier = Modifier.size(16.dp))
                    Text(
                        "الدردشة المباشرة (${messages.size})",
                        color = ArenaColors.GoldLight,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Black,
                    )
                }
            }

            if (messages.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ArenaColors.CardGlass.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, ArenaColors.CardBorder),
                    ) {
                        Text(
                            "شجّع فريقك أو اكتب تعليقك المباشر هنا!",
                            color = ArenaColors.TextMuted,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                        )
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val accent = ArenaColors.accentForTeam(msg.senderRole)
                val roleLabel = when (msg.senderRole) {
                    "HOST" -> "المالك"
                    "TEAM_A" -> "فريق أ"
                    "TEAM_B" -> "فريق ب"
                    "TEAM_C" -> "فريق ج"
                    "TEAM_D" -> "فريق د"
                    else -> "جمهور"
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ArenaColors.CardGlass,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(msg.senderName, color = accent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                            Surface(shape = RoundedCornerShape(6.dp), color = accent.copy(alpha = 0.16f)) {
                                Text(
                                    roleLabel,
                                    color = accent,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(msg.text, color = ArenaColors.TextPrimary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Chat composer (honors audienceChatEnabled for spectators)
        if (canChat) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("اكتب رسالة تشجيعية مباشرة...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = ArenaColors.TextPrimary,
                        unfocusedTextColor = ArenaColors.TextPrimary,
                        focusedBorderColor = ArenaColors.Gold,
                        unfocusedBorderColor = ArenaColors.CardBorder,
                    ),
                    modifier = Modifier.weight(1f).testTag("audience_chat_input"),
                )
                IconButton(
                    onClick = {
                        val clean = draft.trim()
                        if (clean.isNotEmpty()) {
                            onSendMessage(clean)
                            draft = ""
                        }
                    },
                    modifier = Modifier.testTag("audience_chat_send_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال رسالة", tint = ArenaColors.Gold)
                }
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = ArenaColors.CardGlass,
                border = BorderStroke(1.dp, ArenaColors.CardBorder),
            ) {
                Text(
                    "دردشة الجمهور مغلقة حالياً من المالك — يمكنك التشجيع وإرسال التفاعلات!",
                    color = ArenaColors.TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }
}
