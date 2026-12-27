package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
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
import com.example.ui.components.AuthorAvatarCircle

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
    var filterStatus by remember { mutableStateOf("ALL") }
    var activeConvId by remember { mutableStateOf<String?>(null) }
    var pendingDeleteConv by remember { mutableStateOf<SupportTicket?>(null) }

    val activeConv = tickets.firstOrNull { it.id == activeConvId }

    LaunchedEffect(activeConvId) {
        onOpenTicket(activeConvId.orEmpty())
    }

    val filtered = remember(tickets, filterStatus) {
        when (filterStatus) {
            "OPEN" -> tickets.filter { it.statusEnum == SupportStatus.OPEN || it.unreadByAdmin }
            "IN_PROGRESS" -> tickets.filter { it.statusEnum == SupportStatus.IN_PROGRESS }
            "RESOLVED" -> tickets.filter { it.statusEnum == SupportStatus.RESOLVED }
            else -> tickets
        }
    }

    if (activeConv != null) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth().height(580.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(onClick = { activeConvId = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع للمحادثات")
                        }
                        AuthorAvatarCircle(name = activeConv.userName.ifBlank { "طالب" }, size = 38.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeConv.userName.ifBlank { "طالب" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = activeConv.userEmail.ifBlank { "محادثة مباشرة" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { pendingDeleteConv = activeConv }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "حذف المحادثة",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    val statuses = listOf(
                        SupportStatus.OPEN to "بانتظار رد",
                        SupportStatus.IN_PROGRESS to "جارية",
                        SupportStatus.RESOLVED to "مكتملة",
                    )
                    items(statuses) { (st, label) ->
                        FilterChip(
                            selected = activeConv.statusEnum == st,
                            onClick = { onUpdateStatus(activeConv.id, st) },
                            label = { Text(label) },
                            leadingIcon = if (activeConv.statusEnum == st) {
                                { Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                        )
                    }
                }
                SupportDirectChatPane(
                    conversation = activeConv,
                    messages = selectedMessages,
                    asAdmin = true,
                    onSendMessage = { text, cb -> onSendAdminReply(activeConv, text, cb) },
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
                Icon(Icons.Filled.Chat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "الرسائل المباشرة — محادثات الدعم",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    val waitingCount = tickets.count { it.statusEnum == SupportStatus.OPEN || it.unreadByAdmin }
                    Text(
                        text = "رسائل جديدة/بانتظار رد: $waitingCount • إجمالي المحادثات: ${tickets.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (waitingCount > 0) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (waitingCount > 0) FontWeight.Bold else FontWeight.Normal,
                    )
                }
                IconButton(onClick = onReload) {
                    Icon(Icons.Filled.Refresh, contentDescription = "تحديث المحادثات")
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
                        label = { Text("بانتظار رد (${tickets.count { it.statusEnum == SupportStatus.OPEN || it.unreadByAdmin }})") },
                    )
                }
                item {
                    FilterChip(
                        selected = filterStatus == "IN_PROGRESS",
                        onClick = { filterStatus = "IN_PROGRESS" },
                        label = { Text("جارية (${tickets.count { it.statusEnum == SupportStatus.IN_PROGRESS }})") },
                    )
                }
                item {
                    FilterChip(
                        selected = filterStatus == "RESOLVED",
                        onClick = { filterStatus = "RESOLVED" },
                        label = { Text("مكتملة (${tickets.count { it.statusEnum == SupportStatus.RESOLVED }})") },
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
                        Text("لا توجد محادثات دعم حالياً", fontWeight = FontWeight.Bold)
                        Text(
                            "أول ما أي طالب يبعت رسالة للدعم الفني المباشر هتظهر هنا وتقدر ترد عليه فوراً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                filtered.forEach { conv ->
                    SupportConversationRow(
                        conversation = conv,
                        highlightUnread = conv.unreadByAdmin,
                        onClick = { activeConvId = conv.id },
                    )
                }
            }
        }
    }

    pendingDeleteConv?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteConv = null },
            title = { Text("حذف المحادثة") },
            text = { Text("هل تريد حذف محادثة «${target.userName}» وجميع رسائلها نهائياً؟") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTicket(target.id)
                        if (activeConvId == target.id) activeConvId = null
                        pendingDeleteConv = null
                    },
                    modifier = Modifier.testTag("admin_confirm_delete_conv"),
                ) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteConv = null }) { Text("إلغاء") }
            },
        )
    }
}
