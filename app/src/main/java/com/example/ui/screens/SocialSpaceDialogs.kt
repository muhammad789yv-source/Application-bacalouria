package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DirectoryUser
import com.example.data.SocialConstants
import com.example.data.SocialSpace
import com.example.data.UserBlock
import com.example.ui.components.AuthorAvatarCircle

@Composable
fun SpaceInfoDialog(
    space: SocialSpace,
    currentUserId: String,
    canManage: Boolean,
    isSpaceAdmin: Boolean,
    isAppAdmin: Boolean,
    isMember: Boolean,
    onDismiss: () -> Unit,
    onCopyInvite: () -> Unit,
    onShareInvite: () -> Unit,
    onRegenerateInvite: () -> Unit,
    onUpdateSettings: (name: String, desc: String, username: String, onlyAdminsPost: Boolean, inviteEnabled: Boolean, publicSpace: Boolean, slowModeSeconds: Long) -> Unit,
    onPromoteAdmin: (uid: String, name: String) -> Unit,
    onDemoteAdmin: (uid: String, name: String) -> Unit,
    onKickMember: (uid: String, name: String) -> Unit,
    onBanMember: (uid: String, name: String) -> Unit,
    onUnbanMember: (uid: String) -> Unit,
    onMuteMember: (uid: String, name: String) -> Unit = { _, _ -> },
    onUnmuteMember: (uid: String, name: String) -> Unit = { _, _ -> },
    onMessageMember: (uid: String, name: String, track: String) -> Unit,
    onToggleSuspended: (Boolean) -> Unit,
    onReportSpace: () -> Unit,
    onLeave: () -> Unit,
    onDelete: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var name by remember(space) { mutableStateOf(space.name) }
    var desc by remember(space) { mutableStateOf(space.description) }
    var username by remember(space) { mutableStateOf(space.username) }
    var onlyAdminsPost by remember(space) { mutableStateOf(space.onlyAdminsPost) }
    var inviteEnabled by remember(space) { mutableStateOf(space.inviteEnabled) }
    var publicSpace by remember(space) { mutableStateOf(space.publicSpace) }
    var slowModeSec by remember(space) { mutableLongStateOf(space.slowModeSeconds) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    if (space.isChannel) "إدارة القناة والرابط" else "إدارة الجروب والرابط",
                    fontWeight = FontWeight.Bold,
                )
                if (space.username.isNotBlank()) {
                    Text("@${space.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("الإعدادات") })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("الأعضاء (${space.memberUids.size})") })
                    Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("المحظورون (${space.bannedUids.size})") })
                }

                when (selectedTab) {
                    0 -> Column(
                        modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text("رابط الدعوة", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = "${SocialConstants.INVITE_DEEP_PREFIX}${space.inviteCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = onCopyInvite, modifier = Modifier.weight(1f).height(48.dp)) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("نسخ")
                                    }
                                    Button(onClick = onShareInvite, modifier = Modifier.weight(1f).height(48.dp)) {
                                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("مشاركة")
                                    }
                                }
                                if (canManage) {
                                    TextButton(onClick = onRegenerateInvite, modifier = Modifier.align(Alignment.End)) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("تجديد الرابط وإلغاء القديم")
                                    }
                                }
                            }
                        }

                        if (canManage) {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { if (it.length <= 80) name = it },
                                label = { Text("الاسم") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = SocialConstants.normalizeUsername(it) },
                                label = { Text("معرّف عام (@username)") },
                                prefix = { Text("@") },
                                supportingText = { Text("4–24 حرف إنجليزي/أرقام/_") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = desc,
                                onValueChange = { if (it.length <= 300) desc = it },
                                label = { Text("الوصف") },
                                minLines = 2,
                                maxLines = 3,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text("عام في البحث والاستكشاف", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = publicSpace, onCheckedChange = { publicSpace = it })
                            }
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text("تفعيل رابط الدعوة", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = inviteEnabled, onCheckedChange = { inviteEnabled = it })
                            }
                            if (space.isGroup) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text("الإرسال للمشرفين فقط", style = MaterialTheme.typography.bodySmall)
                                    Switch(checked = onlyAdminsPost, onCheckedChange = { onlyAdminsPost = it })
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text("الوضع البطيء", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(SocialConstants.SLOW_MODE_OPTIONS) { sec ->
                                        FilterChip(
                                            selected = slowModeSec == sec,
                                            onClick = { slowModeSec = sec },
                                            label = { Text(if (sec == 0L) "إيقاف" else "${sec}ث") },
                                        )
                                    }
                                }
                            }
                        } else if (space.description.isNotBlank()) {
                            Text(space.description, style = MaterialTheme.typography.bodySmall)
                        }

                        if (isAppAdmin) {
                            OutlinedButton(
                                onClick = { onToggleSuspended(!space.suspended) },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Icon(
                                    if (space.suspended) Icons.Filled.PlayCircle else Icons.Filled.PauseCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (space.suspended) "إعادة تفعيل المساحة" else "إيقاف مؤقت (صلاحية المالك)")
                            }
                        }

                        if (!canManage) {
                            OutlinedButton(
                                onClick = onReportSpace,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Icon(Icons.Filled.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("إبلاغ عن ${if (space.isChannel) "القناة" else "الجروب"}", color = MaterialTheme.colorScheme.error)
                            }
                        }

                        if (isMember && !space.isOwner(currentUserId)) {
                            OutlinedButton(
                                onClick = onLeave,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("مغادرة")
                            }
                        }

                        if (canManage) {
                            OutlinedButton(
                                onClick = { confirmDelete = true },
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("حذف ${if (space.isChannel) "القناة" else "الجروب"} نهائياً", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    1 -> LazyColumn(
                        modifier = Modifier.heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(space.memberUids, key = { it }) { uid ->
                            val memberName = space.memberDisplayName(uid)
                            val memberIsOwner = space.isOwner(uid)
                            val memberIsAdmin = uid in space.adminUids
                            val memberIsMuted = space.isMuted(uid)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (memberIsMuted) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        AuthorAvatarCircle(name = memberName, size = 32.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(memberName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                buildString {
                                                    append(
                                                        when {
                                                            memberIsOwner -> "المالك"
                                                            memberIsAdmin -> "مشرف"
                                                            else -> "عضو"
                                                        },
                                                    )
                                                    if (memberIsMuted) append(" • مكتوم 🔒")
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (memberIsMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        if (uid != currentUserId) {
                                            TextButton(onClick = { onMessageMember(uid, memberName, "بكالوريا") }) {
                                                Text("ملف / مراسلة")
                                            }
                                        }
                                    }
                                    if ((canManage || isSpaceAdmin) && !memberIsOwner && uid != currentUserId) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            item {
                                                TextButton(
                                                    onClick = {
                                                        if (memberIsMuted) onUnmuteMember(uid, memberName)
                                                        else onMuteMember(uid, memberName)
                                                    },
                                                ) {
                                                    Icon(
                                                        if (memberIsMuted) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                    Spacer(Modifier.width(3.dp))
                                                    Text(if (memberIsMuted) "فك الكتم" else "كتم", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                            if (canManage) {
                                                item {
                                                    TextButton(
                                                        onClick = {
                                                            if (memberIsAdmin) onDemoteAdmin(uid, memberName)
                                                            else onPromoteAdmin(uid, memberName)
                                                        },
                                                    ) {
                                                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(15.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(if (memberIsAdmin) "إزالة الإشراف" else "ترقية مشرف", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                            }
                                            item {
                                                TextButton(onClick = { onKickMember(uid, memberName) }) {
                                                    Icon(Icons.Filled.PersonRemove, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(3.dp))
                                                    Text("طرد", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                            item {
                                                TextButton(onClick = { onBanMember(uid, memberName) }) {
                                                    Icon(Icons.Filled.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(3.dp))
                                                    Text("حظر", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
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
                            "لا يوجد أعضاء محظورون حالياً.",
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
                                val bName = space.memberDisplayName(uid)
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
                                        Text(bName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                        if (canManage || isSpaceAdmin) {
                                            TextButton(onClick = { onUnbanMember(uid) }) {
                                                Text("فك الحظر", fontWeight = FontWeight.Bold)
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
        confirmButton = {
            if (canManage && selectedTab == 0) {
                Button(
                    onClick = {
                        onUpdateSettings(name, desc, username, onlyAdminsPost, inviteEnabled, publicSpace, slowModeSec)
                    },
                    enabled = name.trim().length >= 2 && (username.isBlank() || SocialConstants.isValidUsername(username)),
                ) { Text("حفظ", fontWeight = FontWeight.Bold) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } },
    )

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("تأكيد الحذف النهائي", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف «${space.name}» وإلغاء رابطه نهائياً. هل أنت متأكد؟") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("حذف نهائياً") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("إلغاء") } },
        )
    }
}

@Composable
fun CreatePollDialog(
    onDismiss: () -> Unit,
    onCreate: (question: String, options: List<String>) -> Unit,
) {
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    val validOptions = options.map { it.trim() }.filter { it.isNotEmpty() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إنشاء تصويت جديد", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { if (it.length <= 240) question = it },
                    label = { Text("السؤال") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("poll_question_input"),
                )
                options.forEachIndexed { idx, value ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = value,
                            onValueChange = { if (it.length <= 80) options[idx] = it },
                            label = { Text("الخيار ${idx + 1}") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                        if (options.size > 2) {
                            IconButton(onClick = { options.removeAt(idx) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف خيار")
                            }
                        }
                    }
                }
                if (options.size < 6) {
                    TextButton(onClick = { options.add("") }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة خيار")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(question.trim(), validOptions) },
                enabled = question.trim().length >= 3 && validOptions.size >= 2,
                modifier = Modifier.testTag("poll_send_button"),
            ) { Text("نشر التصويت", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

@Composable
fun SocialReportDialog(
    title: String,
    onDismiss: () -> Unit,
    onSubmit: (reason: String) -> Unit,
) {
    var selectedReason by remember { mutableStateOf(SocialConstants.REPORT_REASONS.first()) }
    var customReason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("اختر سبب البلاغ ليتم مراجعته من قِبل الإدارة:", style = MaterialTheme.typography.bodySmall)
                SocialConstants.REPORT_REASONS.forEach { reason ->
                    Surface(
                        onClick = { selectedReason = reason },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selectedReason == reason) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = if (selectedReason == reason) BorderStroke(1.dp, MaterialTheme.colorScheme.error) else null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(reason, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                    }
                }
                OutlinedTextField(
                    value = customReason,
                    onValueChange = { if (it.length <= 200) customReason = it },
                    label = { Text("تفاصيل إضافية (اختياري)") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalReason = if (customReason.isNotBlank()) "$selectedReason — ${customReason.trim()}" else selectedReason
                    onSubmit(finalReason)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("submit_report_button"),
            ) { Text("إرسال البلاغ", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

@Composable
fun EditMessageDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var draft by remember(initialText) { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل الرسالة", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 1200) draft = it },
                minLines = 2,
                maxLines = 5,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(draft.trim()) },
                enabled = draft.trim().isNotEmpty(),
            ) { Text("حفظ التعديل", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

@Composable
fun UsernameAndPrivacyDialog(
    myDirectory: DirectoryUser?,
    blockedUsers: List<UserBlock>,
    onDismiss: () -> Unit,
    onClaimUsername: (String) -> Unit,
    onSavePrivacy: (allowSearch: Boolean, allowDm: Boolean, bio: String) -> Unit,
    onUnblock: (uid: String, name: String) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var handleInput by remember(myDirectory?.username) { mutableStateOf(myDirectory?.username.orEmpty()) }
    var allowSearch by remember(myDirectory?.allowSearchByUsername) { mutableStateOf(myDirectory?.allowSearchByUsername ?: true) }
    var allowDm by remember(myDirectory?.allowDirectMessages) { mutableStateOf(myDirectory?.allowDirectMessages ?: true) }
    var bio by remember(myDirectory?.bio) { mutableStateOf(myDirectory?.bio.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اليوزرنيم والخصوصية والحظر", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("الحساب والأمان") })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("المحظورون (${blockedUsers.size})") })
                }
                when (selectedTab) {
                    0 -> Column(
                        modifier = Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    "لا يتم عرض بريدك أو رقمك للآخرين أبداً؛ يتواصلون معك عبر @username أو كود الصداقة فقط.",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                        OutlinedTextField(
                            value = handleInput,
                            onValueChange = { handleInput = SocialConstants.normalizeUsername(it) },
                            label = { Text("اليوزرنيم الخاص بك") },
                            prefix = { Text("@") },
                            leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
                            supportingText = { Text("فريد لك • 4–24 حرف إنجليزي/أرقام/_") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("claim_username_input"),
                        )
                        Button(
                            onClick = { onClaimUsername(handleInput) },
                            enabled = SocialConstants.isValidUsername(handleInput),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("claim_username_button"),
                        ) { Text("حجز / تحديث اليوزرنيم", fontWeight = FontWeight.Bold) }
                        OutlinedTextField(
                            value = bio,
                            onValueChange = { if (it.length <= 160) bio = it },
                            label = { Text("نبذة قصيرة") },
                            maxLines = 2,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text("السماح بالبحث عني عبر @username", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Switch(checked = allowSearch, onCheckedChange = { allowSearch = it })
                        }
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("حساب خاص (الأصدقاء فقط)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "لا يستطيع أي شخص مراسلتك خاص إلا بعد قبول طلب الصداقة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = !allowDm, onCheckedChange = { allowDm = !it })
                        }
                    }

                    1 -> if (blockedUsers.isEmpty()) {
                        Text(
                            "قائمة الحظر فارغة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 300.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(blockedUsers, key = { it.blockedUserId }) { block ->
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
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(block.blockedName.ifBlank { "مستخدم" }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                            if (block.blockedUsername.isNotBlank()) {
                                                Text("@${block.blockedUsername}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        TextButton(onClick = { onUnblock(block.blockedUserId, block.blockedName) }) {
                                            Text("إلغاء الحظر", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (selectedTab == 0) {
                Button(
                    onClick = { onSavePrivacy(allowSearch, allowDm, bio) },
                    modifier = Modifier.testTag("save_privacy_button"),
                ) { Text("حفظ الخصوصية", fontWeight = FontWeight.Bold) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } },
    )
}
