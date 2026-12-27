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
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.SupportCategory
import com.example.data.SupportMessage
import com.example.data.SupportStatus
import com.example.data.SupportTicket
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
    "مشكلة في تحميل أو فتح كتاب PDF",
    "الإشعارات مش بتوصلني",
)

private fun formatSupportTime(ms: Long): String {
    if (ms <= 0L) return ""
    return runCatching {
        SimpleDateFormat("d MMM • h:mm a", Locale("ar")).format(Date(ms))
    }.getOrDefault("")
}

@Composable
fun SupportCenterScreen(
    viewModel: SupportViewModel,
    onClose: () -> Unit,
) {
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val aiStreaming by viewModel.aiStreaming.collectAsStateWithLifecycle()
    val escalating by viewModel.escalating.collectAsStateWithLifecycle()
    val myTickets by viewModel.myTickets.collectAsStateWithLifecycle()
    val ticketMessages by viewModel.selectedTicketMessages.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = AI, 1 = Human Tickets
    var activeTicketId by remember { mutableStateOf<String?>(null) }
    var showEscalateDialog by remember { mutableStateOf(false) }

    val unreadUserCount = myTickets.count { it.unreadByUser }
    val activeTicket = myTickets.firstOrNull { it.id == activeTicketId }

    BackHandler {
        if (activeTicketId != null) {
            activeTicketId = null
            viewModel.openTicket("", asAdmin = false)
        } else {
            onClose()
        }
    }

    LaunchedEffect(activeTicketId) {
        if (!activeTicketId.isNullOrBlank()) {
            viewModel.openTicket(activeTicketId.orEmpty(), asAdmin = false)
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
                        onClick = {
                            if (activeTicketId != null) {
                                activeTicketId = null
                                viewModel.openTicket("", asAdmin = false)
                            } else {
                                onClose()
                            }
                        },
                        modifier = Modifier.testTag("support_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = Color.White,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier.size(42.dp),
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
                            text = if (activeTicket != null) activeTicket.subject else "الدعم الفني الذكي",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (activeTicket != null) {
                                "الحالة: ${activeTicket.statusEnum.labelAr}"
                            } else {
                                "رد فوري بالذكاء الاصطناعي + تحويل للدعم البشري"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (selectedTab == 0 && activeTicketId == null) {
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

            if (activeTicket == null) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("المساعد الذكي (AI)", fontWeight = FontWeight.Bold) },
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
                                Text("تذاكري (${myTickets.size})", fontWeight = FontWeight.Bold)
                                if (unreadUserCount > 0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.error,
                                    ) {
                                        Text(
                                            text = "$unreadUserCount",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onError,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                            }
                        },
                        icon = { Icon(Icons.Filled.Forum, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("support_tab_tickets"),
                    )
                }

                if (selectedTab == 0) {
                    SupportAiChatPane(
                        messages = aiMessages,
                        streaming = aiStreaming,
                        escalating = escalating,
                        onSend = { viewModel.sendAiSupportMessage(it) },
                        onEscalateClick = { showEscalateDialog = true },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    MySupportTicketsPane(
                        tickets = myTickets,
                        onOpenTicket = { activeTicketId = it.id },
                        onNewTicket = { showEscalateDialog = true },
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                SupportTicketThreadPane(
                    ticket = activeTicket,
                    messages = ticketMessages,
                    asAdmin = false,
                    onSendReply = { text, cb ->
                        viewModel.sendTicketReply(activeTicket, text, asAdmin = false, onDone = cb)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    if (showEscalateDialog) {
        EscalateSupportDialog(
            escalating = escalating,
            onSubmit = { subject, category, note ->
                viewModel.escalateToHuman(subject, category, note) { ticketId ->
                    showEscalateDialog = false
                    selectedTab = 1
                    activeTicketId = ticketId
                }
            },
            onDismiss = { if (!escalating) showEscalateDialog = false },
        )
    }
}

@Composable
private fun SupportAiChatPane(
    messages: List<SupportAiChatItem>,
    streaming: Boolean,
    escalating: Boolean,
    onSend: (String) -> Unit,
    onEscalateClick: () -> Unit,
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
        // Quick handoff bar
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "مش لاقي حل؟ حوّل المحادثة لفريق الدعم البشري",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = onEscalateClick,
                    enabled = !escalating,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp).testTag("support_escalate_top_button"),
                ) {
                    Text(if (escalating) "جاري التحويل..." else "دعم بشري", fontWeight = FontWeight.Bold)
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
                                Text("جاري التفكير...", style = MaterialTheme.typography.bodySmall)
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
                            onClick = onEscalateClick,
                            enabled = !escalating,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp).testTag("support_escalate_suggestion_button"),
                        ) {
                            Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تحويل الآن للدعم البشري", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Composer
        Surface(
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("اكتب مشكلتك هنا...") },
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
private fun MySupportTicketsPane(
    tickets: List<SupportTicket>,
    onOpenTicket: (SupportTicket) -> Unit,
    onNewTicket: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "new_ticket_cta") {
            Button(
                onClick = onNewTicket,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("support_new_ticket_button"),
            ) {
                Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("فتح تذكرة جديدة للدعم البشري", fontWeight = FontWeight.Bold)
            }
        }
        if (tickets.isEmpty()) {
            item(key = "empty_tickets") {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Filled.Forum,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp),
                        )
                        Text("لا توجد تذاكر دعم حالياً", fontWeight = FontWeight.Bold)
                        Text(
                            "جرّب المساعد الذكي أولاً أو افتح تذكرة مباشرة وسيرد عليك فريقنا.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(tickets, key = { it.id }) { ticket ->
                SupportTicketSummaryCard(
                    ticket = ticket,
                    highlightUnread = ticket.unreadByUser,
                    showStudentInfo = false,
                    onClick = { onOpenTicket(ticket) },
                )
            }
        }
    }
}

@Composable
fun SupportTicketSummaryCard(
    ticket: SupportTicket,
    highlightUnread: Boolean,
    showStudentInfo: Boolean,
    onClick: () -> Unit,
) {
    val statusColor = when (ticket.statusEnum) {
        SupportStatus.OPEN -> Color(0xFFD97706)
        SupportStatus.IN_PROGRESS -> Color(0xFF2563EB)
        SupportStatus.RESOLVED -> Color(0xFF059669)
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlightUnread) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = BorderStroke(
            width = if (highlightUnread) 1.5.dp else 1.dp,
            color = if (highlightUnread) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("support_ticket_card_${ticket.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = ticket.subject,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = ticket.statusEnum.labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
            if (showStudentInfo) {
                Text(
                    text = "${ticket.userName}${if (ticket.userEmail.isNotBlank()) " • ${ticket.userEmail}" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (ticket.lastMessagePreview.isNotBlank()) {
                Text(
                    text = ticket.lastMessagePreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = ticket.categoryEnum.labelAr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = formatSupportTime(ticket.updatedAtMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun SupportTicketThreadPane(
    ticket: SupportTicket,
    messages: List<SupportMessage>,
    asAdmin: Boolean,
    onSendReply: (String, (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    var reply by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (ticket.aiSummary.isNotBlank()) {
                item(key = "ai_summary") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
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
                                text = ticket.aiSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }
            }
            items(messages, key = { it.id }) { msg ->
                val isMine = if (asAdmin) msg.senderRole == "ADMIN" else msg.senderRole == "USER"
                val roleLabel = when (msg.senderRole) {
                    "ADMIN" -> "فريق الدعم الفني"
                    "AI" -> "المساعد الذكي (AI)"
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
                        shape = RoundedCornerShape(16.dp),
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

        Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = reply,
                    onValueChange = { reply = it },
                    placeholder = { Text(if (asAdmin) "اكتب رد الدعم للطالب..." else "اكتب متابعة أو استفسار إضافي...") },
                    maxLines = 3,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.weight(1f).testTag("support_ticket_reply_input"),
                )
                Surface(
                    shape = CircleShape,
                    color = if (reply.isNotBlank() && !sending) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = reply.isNotBlank() && !sending) {
                            sending = true
                            val toSend = reply
                            onSendReply(toSend) { ok ->
                                sending = false
                                if (ok) reply = ""
                            }
                        }
                        .testTag("support_ticket_reply_send_button"),
                ) {
                    if (sending) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(12.dp).size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "إرسال الرد",
                            tint = if (reply.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EscalateSupportDialog(
    escalating: Boolean,
    onSubmit: (subject: String, category: SupportCategory, extraNote: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var subject by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(SupportCategory.TECHNICAL) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("تحويل للدعم البشري", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "سنرفق ملخص محادثتك مع المساعد الذكي تلقائياً ليصل فريقنا للحل أسرع.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("عنوان المشكلة") },
                    placeholder = { Text("مثال: الكود مش راضي يفعّل الكورس") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("escalate_subject_input"),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SupportCategory.entries) { item ->
                        FilterChip(
                            selected = category == item,
                            onClick = { category = item },
                            label = { Text(item.labelAr) },
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("تفاصيل إضافية (اختياري)") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(subject, category, note) },
                enabled = !escalating,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("escalate_submit_button"),
            ) {
                if (escalating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (escalating) "جاري التحويل..." else "إرسال لفريق الدعم", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !escalating) { Text("إلغاء") }
        },
    )
}
