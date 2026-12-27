package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SupportMessage
import com.example.data.SupportStatus
import com.example.data.SupportTicket
import com.example.ui.components.AuthorAvatarCircle
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart
import com.example.ui.viewmodel.SupportAiChatItem
import com.example.ui.viewmodel.SupportViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val QUICK_SUPPORT_ISSUES = listOf(
    "مشكلة في تفعيل كود كورس",
    "الفيديو مش بيشتغل عندي",
    "نسيت رمز التحقق بخطوتين",
    "مشكلة في تحميل كتاب PDF",
    "الإشعارات مش بتوصلني",
)

private val DIRECT_STARTER_MESSAGES = listOf(
    "السلام عليكم، عندي مشكلة محتاج مساعدة",
    "محتاج مساعدة في كود كورس",
    "الفيديو أو الكتاب مش بيفتح معايا",
)

internal fun formatSupportTime(ms: Long): String {
    if (ms <= 0L) return ""
    return runCatching {
        SimpleDateFormat("h:mm a", Locale("ar")).format(Date(ms))
    }.getOrDefault("")
}

@Composable
fun SupportCenterScreen(
    viewModel: SupportViewModel,
    initialTab: Int = 0,
    onClose: () -> Unit,
) {
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val aiStreaming by viewModel.aiStreaming.collectAsStateWithLifecycle()
    val escalating by viewModel.escalating.collectAsStateWithLifecycle()
    val sendingDirect by viewModel.sendingDirect.collectAsStateWithLifecycle()
    val activeConv by viewModel.activeUserConversation.collectAsStateWithLifecycle()
    val directMessages by viewModel.userDirectMessages.collectAsStateWithLifecycle()

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    val hasUnreadReply = activeConv?.unreadByUser == true

    BackHandler(onBack = onClose)

    LaunchedEffect(selectedTab, activeConv?.id, hasUnreadReply) {
        if (selectedTab == 1 && hasUnreadReply) {
            viewModel.markUserConversationRead()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding(),
        ) {
            // Gradient Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(HeroGradientStart, HeroGradientMid, HeroGradientEnd),
                        ),
                    )
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("support_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = Color.White,
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.22f),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SupportAgent,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.padding(9.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "الدعم الفني المباشر",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF34D399)),
                            )
                            Text(
                                text = if (selectedTab == 0) {
                                    "مساعد ذكي فوري + تحويل مباشر للفريق"
                                } else {
                                    "رسائل مباشرة مع فريق الدعم الفني"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (selectedTab == 0) {
                        IconButton(onClick = { viewModel.resetAiChat() }) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "محادثة جديدة",
                                tint = Color.White,
                            )
                        }
                    }
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("المساعد الذكي", fontWeight = FontWeight.Bold) },
                    icon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("support_tab_ai"),
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("رسائل مباشرة", fontWeight = FontWeight.Bold)
                            if (hasUnreadReply) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFD97706),
                                ) {
                                    Text(
                                        text = "جديد",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                    },
                    icon = { Icon(Icons.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("support_tab_direct"),
                )
            }

            if (selectedTab == 0) {
                SupportAiChatPane(
                    messages = aiMessages,
                    streaming = aiStreaming,
                    escalating = escalating,
                    onSend = { viewModel.sendAiSupportMessage(it) },
                    onSwitchToHuman = {
                        viewModel.openDirectHumanChatFromAi {
                            selectedTab = 1
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            } else {
                SupportDirectChatPane(
                    conversation = activeConv,
                    messages = directMessages,
                    asAdmin = false,
                    sending = sendingDirect,
                    forwardingAi = escalating,
                    onSendMessage = { text, cb ->
                        viewModel.sendDirectHumanMessage(text, cb)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SupportAiChatPane(
    messages: List<SupportAiChatItem>,
    streaming: Boolean,
    escalating: Boolean,
    onSend: (String) -> Unit,
    onSwitchToHuman: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Prominent direct human chat banner
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.SupportAgent,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "عايز تراسل فريق الدعم مباشرة؟",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = onSwitchToHuman,
                    enabled = !escalating,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(48.dp).testTag("support_switch_human_button"),
                ) {
                    Text(if (escalating) "جاري..." else "رسالة مباشرة", fontWeight = FontWeight.Bold)
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (messages.size <= 1) {
                item(key = "quick_chips") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(QUICK_SUPPORT_ISSUES) { issue ->
                            FilterChip(
                                selected = false,
                                onClick = { onSend(issue) },
                                label = { Text(issue) },
                            )
                        }
                    }
                }
            }
            items(messages, key = { it.id }) { item ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (item.fromUser) Alignment.End else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (item.fromUser) 18.dp else 4.dp,
                            bottomEnd = if (item.fromUser) 4.dp else 18.dp,
                        ),
                        color = when {
                            item.fromUser -> MaterialTheme.colorScheme.primary
                            item.isError -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.widthIn(max = 320.dp),
                    ) {
                        if (item.text.isBlank() && !item.fromUser && streaming) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text("جاري الرد...", style = MaterialTheme.typography.bodySmall)
                            }
                        } else {
                            Text(
                                text = item.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = when {
                                    item.fromUser -> MaterialTheme.colorScheme.onPrimary
                                    item.isError -> MaterialTheme.colorScheme.onErrorContainer
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                    if (item.suggestEscalation && !item.fromUser) {
                        Button(
                            onClick = onSwitchToHuman,
                            enabled = !escalating,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp).testTag("support_escalate_suggestion_button"),
                        ) {
                            Icon(Icons.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تحدث مع الدعم البشري الآن", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Composer
        Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("اكتب مشكلتك للمساعد الذكي...") },
                    maxLines = 3,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.weight(1f).testTag("support_ai_input"),
                )
                Surface(
                    shape = CircleShape,
                    color = if (input.isNotBlank() && !streaming) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = input.isNotBlank() && !streaming) {
                            val toSend = input
                            input = ""
                            onSend(toSend)
                        }
                        .testTag("support_ai_send_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "إرسال",
                        tint = if (input.isNotBlank() && !streaming) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun SupportConversationRow(
    conversation: SupportTicket,
    highlightUnread: Boolean,
    onClick: () -> Unit,
) {
    val (statusLabel, statusColor) = when (conversation.statusEnum) {
        SupportStatus.OPEN -> "بانتظار رد" to Color(0xFFD97706)
        SupportStatus.IN_PROGRESS -> "جارية" to Color(0xFF2563EB)
        SupportStatus.RESOLVED -> "مكتملة" to Color(0xFF059669)
    }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlightUnread) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = BorderStroke(
            width = if (highlightUnread) 1.5.dp else 1.dp,
            color = if (highlightUnread) Color(0xFFD97706)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("support_conv_row_${conversation.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box {
                AuthorAvatarCircle(name = conversation.userName.ifBlank { "طالب" }, size = 48.dp)
                if (highlightUnread) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(13.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFD97706)),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = conversation.userName.ifBlank { "طالب" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (highlightUnread) FontWeight.ExtraBold else FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = formatSupportTime(conversation.updatedAtMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (highlightUnread) Color(0xFFB45309) else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (highlightUnread) FontWeight.Bold else FontWeight.Normal,
                    )
                }
                Text(
                    text = conversation.lastMessagePreview.ifBlank { conversation.subject },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (highlightUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (highlightUnread) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = statusColor.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    if (conversation.userEmail.isNotBlank()) {
                        Text(
                            text = conversation.userEmail,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SupportDirectChatPane(
    conversation: SupportTicket?,
    messages: List<SupportMessage>,
    asAdmin: Boolean,
    sending: Boolean = false,
    forwardingAi: Boolean = false,
    onSendMessage: (String, (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    var reply by remember { mutableStateOf("") }
    var localSending by remember { mutableStateOf(false) }
    val isBusy = sending || localSending
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (forwardingAi) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(
                        text = "جاري إرسال ملخص محادثتك مع المساعد الذكي للفريق...",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!conversation?.aiSummary.isNullOrBlank() && asAdmin) {
                item(key = "ai_summary") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "ملخص الذكاء الاصطناعي للمشكلة",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                            Text(
                                text = conversation?.aiSummary.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }
            }

            if (messages.isEmpty()) {
                item(key = "direct_welcome") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Chat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp),
                            )
                            Text(
                                text = "ابدأ المحادثة المباشرة الآن",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "اكتب رسالتك مباشرة وستصل لفريق الدعم فوراً في نفس الشات.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (!asAdmin) {
                    item(key = "direct_starters") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(DIRECT_STARTER_MESSAGES) { starter ->
                                FilterChip(
                                    selected = false,
                                    enabled = !isBusy,
                                    onClick = {
                                        localSending = true
                                        onSendMessage(starter) { localSending = false }
                                    },
                                    label = { Text(starter) },
                                )
                            }
                        }
                    }
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    val isMine = if (asAdmin) msg.senderRole == "ADMIN" else msg.senderRole == "USER"
                    val roleLabel = when (msg.senderRole) {
                        "ADMIN" -> "فريق الدعم"
                        "AI" -> "المساعد الذكي"
                        else -> msg.senderName.ifBlank { "الطالب" }
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
                    ) {
                        Text(
                            text = "$roleLabel • ${formatSupportTime(msg.createdAtMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomStart = if (isMine) 18.dp else 4.dp,
                                bottomEnd = if (isMine) 4.dp else 18.dp,
                            ),
                            color = when {
                                isMine -> MaterialTheme.colorScheme.primary
                                msg.senderRole == "AI" -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier.widthIn(max = 320.dp),
                        ) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = when {
                                    isMine -> MaterialTheme.colorScheme.onPrimary
                                    msg.senderRole == "AI" -> MaterialTheme.colorScheme.onSecondaryContainer
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }
        }

        Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = reply,
                    onValueChange = { reply = it },
                    placeholder = { Text(if (asAdmin) "اكتب ردك المباشر للطالب..." else "اكتب رسالتك المباشرة لفريق الدعم...") },
                    maxLines = 3,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.weight(1f).testTag("support_direct_input"),
                )
                Surface(
                    shape = CircleShape,
                    color = if (reply.isNotBlank() && !isBusy) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = reply.isNotBlank() && !isBusy) {
                            localSending = true
                            val toSend = reply
                            onSendMessage(toSend) { ok ->
                                localSending = false
                                if (ok) reply = ""
                            }
                        }
                        .testTag("support_direct_send_button"),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(12.dp).size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "إرسال الرسالة",
                            tint = if (reply.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        }
    }
}
