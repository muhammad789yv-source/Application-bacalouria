package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.data.SupportMessage
import com.example.data.SupportStatus
import com.example.data.SupportTicket

@Composable
fun AdminSupportSection(
    tickets: List<SupportTicket>,
    selectedMessages: List<SupportMessage>,
    ticketsError: String?,
    onOpenTicket: (String) -> Unit,
    onSendAdminReply: (SupportTicket, String, (Boolean) -> Unit) -> Unit,
    onUpdateStatus: (String, SupportStatus) -> Unit,
    onDeleteTicket: (String) -> Unit,
    onReload: () -> Unit,
) {
    var filterStatus by remember { mutableStateOf<String>("ALL") }
    var activeTicketId by remember { mutableStateOf<String?>(null) }
    var pendingDeleteTicket by remember { mutableStateOf<SupportTicket?>(null) }

    val activeTicket = tickets.firstOrNull { it.id == activeTicketId }

    LaunchedEffect(activeTicketId) {
        onOpenTicket(activeTicketId.orEmpty())
    }

    val filtered = remember(tickets, filterStatus) {
        when (filterStatus) {
            "OPEN" -> tickets.filter { it.statusEnum == SupportStatus.OPEN }
            "IN_PROGRESS" -> tickets.filter { it.statusEnum == SupportStatus.IN_PROGRESS }
            "RESOLVED" -> tickets.filter { it.statusEnum == SupportStatus.RESOLVED }
            else -> tickets
        }
    }

    if (activeTicket != null) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth().height(580.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IconButton(onClick = { activeTicketId = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع للتذاكر")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeTicket.subject,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${activeTicket.userName} • ${activeTicket.categoryEnum.labelAr}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { pendingDeleteTicket = activeTicket }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "حذف التذكرة",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    items(SupportStatus.entries) { st ->
                        FilterChip(
                            selected = activeTicket.statusEnum == st,
                            onClick = { onUpdateStatus(activeTicket.id, st) },
                            label = { Text(st.labelAr) },
                            leadingIcon = if (activeTicket.statusEnum == st) {
                                { Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                        )
                    }
                }
                SupportTicketThreadPane(
                    ticket = activeTicket,
                    messages = selectedMessages,
                    asAdmin = true,
                    onSendReply = { text, cb -> onSendAdminReply(activeTicket, text, cb) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "صندوق الدعم الفني",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    val openCount = tickets.count { it.statusEnum == SupportStatus.OPEN }
                    val unreadCount = tickets.count { it.unreadByAdmin }
                    Text(
                        text = "مفتوحة: $openCount • غير مقروءة: $unreadCount • الإجمالي: ${tickets.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unreadCount > 0) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (unreadCount > 0) FontWeight.Bold else FontWeight.Normal,
                    )
                }
                IconButton(onClick = onReload) {
                    Icon(Icons.Filled.Refresh, contentDescription = "تحديث التذاكر")
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = filterStatus == "ALL",
                        onClick = { filterStatus = "ALL" },
                        label = { Text("الكل (${tickets.size})") },
                    )
                }
                item {
                    FilterChip(
                        selected = filterStatus == "OPEN",
                        onClick = { filterStatus = "OPEN" },
                        label = { Text("مفتوحة (${tickets.count { it.statusEnum == SupportStatus.OPEN }})") },
                    )
                }
                item {
                    FilterChip(
                        selected = filterStatus == "IN_PROGRESS",
                        onClick = { filterStatus = "IN_PROGRESS" },
                        label = { Text("قيد المتابعة (${tickets.count { it.statusEnum == SupportStatus.IN_PROGRESS }})") },
                    )
                }
                item {
                    FilterChip(
                        selected = filterStatus == "RESOLVED",
                        onClick = { filterStatus = "RESOLVED" },
                        label = { Text("تم الحل (${tickets.count { it.statusEnum == SupportStatus.RESOLVED }})") },
                    )
                }
            }

            if (!ticketsError.isNullOrBlank()) {
                Text(
                    text = ticketsError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (filtered.isEmpty()) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("لا توجد تذاكر دعم في هذا القسم", fontWeight = FontWeight.Bold)
                        Text(
                            "عندما يحوّل أي طالب محادثته من المساعد الذكي للدعم البشري ستظهر هنا فوراً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                filtered.forEach { ticket ->
                    SupportTicketSummaryCard(
                        ticket = ticket,
                        highlightUnread = ticket.unreadByAdmin,
                        showStudentInfo = true,
                        onClick = { activeTicketId = ticket.id },
                    )
                }
            }
        }
    }

    pendingDeleteTicket?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTicket = null },
            title = { Text("حذف تذكرة الدعم") },
            text = { Text("هل تريد حذف تذكرة «${target.subject}» وجميع رسائلها نهائياً؟") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTicket(target.id)
                        if (activeTicketId == target.id) activeTicketId = null
                        pendingDeleteTicket = null
                    },
                    modifier = Modifier.testTag("admin_confirm_delete_ticket"),
                ) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTicket = null }) { Text("إلغاء") }
            },
        )
    }
}
