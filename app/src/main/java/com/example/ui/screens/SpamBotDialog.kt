package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SocialConstants
import com.example.data.SocialSpace
import com.example.data.SpamBotAppeal

/**
 * Interactive WhatsApp/Telegram-style «بوت سبام» dialog inside groups & channels.
 * Handles spam scanning, account recovery appeals, restoring all banned accounts, and report review.
 */
@Composable
fun SpamBotDialog(
    space: SocialSpace,
    currentUserId: String,
    isSpaceAdmin: Boolean,
    isAppAdmin: Boolean,
    appeals: List<SpamBotAppeal>,
    onDismiss: () -> Unit,
    onToggleBotEnabled: (Boolean) -> Unit,
    onRunBotCommand: (commandText: String) -> Unit,
    onSubmitAppeal: (appealType: String, reason: String) -> Unit,
    onResolveAppeal: (appeal: SpamBotAppeal, approve: Boolean) -> Unit,
    onRestoreAllBanned: () -> Unit,
    onUnbanMember: (uid: String) -> Unit,
    onCheckSpamText: (String) -> String?,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var testMessage by remember { mutableStateOf("") }
    var scanResult by remember { mutableStateOf<String?>(null) }
    var appealReason by remember { mutableStateOf("") }

    val canModerate = isSpaceAdmin || isAppAdmin
    val spaceAppeals = remember(appeals, space.id) { appeals.filter { it.spaceId == space.id } }
    val pendingAppeals = spaceAppeals.filter { it.status == SocialConstants.APPEAL_PENDING }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF6366F1)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.SmartToy, contentDescription = null, tint = Color.White)
                }
                Column {
                    Text("بوت سبام 🤖", fontWeight = FontWeight.ExtraBold)
                    Text(
                        if (space.spamBotEnabled) "نشط • يراقب السبام ويسترجع الحسابات" else "معطّل حالياً",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (space.spamBotEnabled) Color(0xFF059669) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("الأوامر والفحص") })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("استرجاع (${pendingAppeals.size})") })
                    Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("المحظورون (${space.bannedUids.size})") })
                }

                when (selectedTab) {
                    0 -> Column(
                        modifier = Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (canModerate) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("تفعيل الحماية التلقائية من السبام", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                Switch(checked = space.spamBotEnabled, onCheckedChange = onToggleBotEnabled)
                            }
                        }

                        Text("أوامر البوت الفورية (تُنشر في الجروب):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        val commands = listOf(
                            "/الاوامر" to "عرض قائمة أوامر بوت سبام",
                            "/حسابي" to "فحص حالة حسابك والبلاغات",
                            "/البلاغات" to "ملخص حالة الأمان والحظر بالجروب",
                            "/استرجاع" to "شرح خطوات استرجاع الحساب المقيّد",
                        )
                        commands.forEach { (cmd, desc) ->
                            Surface(
                                onClick = {
                                    onRunBotCommand(cmd)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF0EA5E9).copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, Color(0xFF0EA5E9).copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(desc, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    Text(cmd, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0284C7))
                                }
                            }
                        }

                        Text("فحص رسالة ضد السبام والروابط:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = testMessage,
                            onValueChange = { testMessage = it },
                            placeholder = { Text("الصق رسالة أو رابطاً لفحصه...") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedButton(
                            onClick = {
                                val flag = onCheckSpamText(testMessage)
                                scanResult = flag ?: "آمنة تماماً ✅ — لم يتم رصد روابط أو كلمات سبام."
                            },
                            enabled = testMessage.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("فحص الآن")
                        }
                        scanResult?.let { res ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (res.contains("✅")) Color(0xFF059669).copy(alpha = 0.12f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(res, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                            }
                        }
                    }

                    1 -> Column(
                        modifier = Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (canModerate) {
                            Button(
                                onClick = onRestoreAllBanned,
                                enabled = space.bannedUids.isNotEmpty() || pendingAppeals.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("spam_bot_restore_all_btn"),
                            ) {
                                Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("استرجاع حسابات الكل وفك الحظر", fontWeight = FontWeight.Bold)
                            }
                        }

                        if (!canModerate || space.isBanned(currentUserId) || space.suspended) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("تقديم طلب استرجاع حساب / مراجعة بلاغ", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    OutlinedTextField(
                                        value = appealReason,
                                        onValueChange = { if (it.length <= 400) appealReason = it },
                                        placeholder = { Text("اشرح سبب طلب الاسترجاع أو إزالة البلاغ...") },
                                        minLines = 2,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Button(
                                        onClick = {
                                            val type = when {
                                                space.suspended -> "UNSUSPEND"
                                                space.isBanned(currentUserId) -> "UNBAN"
                                                else -> "ACCOUNT_RESTORE"
                                            }
                                            onSubmitAppeal(type, appealReason.trim())
                                            appealReason = ""
                                        },
                                        enabled = appealReason.trim().length >= 3,
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                    ) { Text("إرسال لبوت سبام", fontWeight = FontWeight.Bold) }
                                }
                            }
                        }

                        if (spaceAppeals.isEmpty()) {
                            Text("لا توجد طلبات استرجاع حالياً.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            spaceAppeals.forEach { appeal ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                            Text(appeal.requesterName.ifBlank { "مستخدم" }, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                            Text(
                                                when (appeal.status) {
                                                    SocialConstants.APPEAL_APPROVED -> "تم الاسترجاع ✅"
                                                    SocialConstants.APPEAL_REJECTED -> "مرفوض"
                                                    else -> "قيد المراجعة"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (appeal.status == SocialConstants.APPEAL_APPROVED) Color(0xFF059669) else MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Text(appeal.reason, style = MaterialTheme.typography.bodySmall)
                                        if (canModerate && appeal.status == SocialConstants.APPEAL_PENDING) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Button(
                                                    onClick = { onResolveAppeal(appeal, true) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                                                    modifier = Modifier.weight(1f).height(48.dp),
                                                ) {
                                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("استرجاع")
                                                }
                                                OutlinedButton(
                                                    onClick = { onResolveAppeal(appeal, false) },
                                                    modifier = Modifier.weight(1f).height(48.dp),
                                                ) {
                                                    Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("رفض")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> if (space.bannedUids.isEmpty()) {
                        Text(
                            "لا يوجد حسابات محظورة في هذه المساحة ✅",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 300.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(space.bannedUids, key = { it }) { uid ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(space.memberDisplayName(uid), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                        if (canModerate) {
                                            TextButton(onClick = { onUnbanMember(uid) }) {
                                                Text("استرجاع", fontWeight = FontWeight.Bold, color = Color(0xFF059669))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } },
    )
}
