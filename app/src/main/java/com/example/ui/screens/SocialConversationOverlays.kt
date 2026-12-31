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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DirectChat
import com.example.data.DirectMessage
import com.example.data.SocialConstants
import com.example.data.SocialSpace
import com.example.data.SpaceMessage
import com.example.data.UiState
import com.example.ui.components.AuthorAvatarCircle
import com.example.ui.components.formatArabicRelativeTime

private val ChatHeaderStart = Color(0xFF0F766E)
private val ChatHeaderEnd = Color(0xFF0D9488)
private val SentBubbleColor = Color(0xFF0F766E)
private val ChannelHeaderStart = Color(0xFF4F46E5)
private val ChannelHeaderEnd = Color(0xFF6366F1)

@Composable
fun DirectChatOverlay(
    chat: DirectChat,
    currentUserId: String,
    myName: String,
    messagesState: UiState<List<DirectMessage>>,
    onBack: () -> Unit,
    onSend: (text: String, replyTo: DirectMessage?) -> Unit,
    onDelete: (msgId: String) -> Unit,
    onNotify: (String) -> Unit,
) {
    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BackHandler(onBack = onBack)
        val clipboard = LocalClipboardManager.current
        val otherName = chat.otherName(currentUserId)
        val otherTrack = chat.otherTrack(currentUserId)
        var draft by remember { mutableStateOf("") }
        var replyTarget by remember { mutableStateOf<DirectMessage?>(null) }
        val messages = (messagesState as? UiState.Success)?.data.orEmpty()
        val listState = rememberLazyListState()

        LaunchedEffect(messages.size) {
            if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding(),
        ) {
            // WhatsApp-style Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(ChatHeaderStart, ChatHeaderEnd)))
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                }
                AuthorAvatarCircle(name = otherName, size = 40.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(otherName, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("محادثة خاصة • $otherTrack", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                }
            }

            // Messages list
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (messagesState) {
                    is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    is UiState.Error -> Text(messagesState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.align(Alignment.Center).padding(24.dp))
                    is UiState.Success -> if (messages.isEmpty()) {
                        Column(
                            modifier = Modifier.align(Alignment.Center).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("ابدأ المحادثة مع $otherName 👋", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("رسائلكما خاصة ومشفرة الصلاحيات بينكما فقط.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                val isMine = msg.senderId == currentUserId
                                var menuOpen by remember { mutableStateOf(false) }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = if (isMine) Arrangement.Start else Arrangement.End,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(
                                            topStart = 18.dp,
                                            topEnd = 18.dp,
                                            bottomStart = if (isMine) 4.dp else 18.dp,
                                            bottomEnd = if (isMine) 18.dp else 4.dp,
                                        ),
                                        color = if (isMine) SentBubbleColor else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.widthIn(max = 300.dp),
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (!msg.replyToText.isNullOrBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = if (isMine) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                                                ) {
                                                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                                        Text(msg.replyToName ?: "رسالة", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (isMine) Color.White else SentBubbleColor)
                                                        Text(msg.replyToText, style = MaterialTheme.typography.bodySmall, color = if (isMine) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                            }
                                            Text(
                                                text = msg.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = msg.createdAt?.let { formatArabicRelativeTime(it) } ?: "الآن",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isMine) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Box {
                                                    Icon(
                                                        Icons.Filled.MoreVert,
                                                        contentDescription = "خيارات",
                                                        tint = if (isMine) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp).clickable { menuOpen = true },
                                                    )
                                                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                                        DropdownMenuItem(
                                                            text = { Text("رد") },
                                                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null) },
                                                            onClick = { menuOpen = false; replyTarget = msg },
                                                        )
                                                        DropdownMenuItem(
                                                            text = { Text("نسخ") },
                                                            leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                                                            onClick = {
                                                                menuOpen = false
                                                                clipboard.setText(AnnotatedString(msg.text))
                                                                onNotify("تم نسخ الرسالة")
                                                            },
                                                        )
                                                        if (isMine) {
                                                            DropdownMenuItem(
                                                                text = { Text("حذف", color = MaterialTheme.colorScheme.error) },
                                                                leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                                                onClick = { menuOpen = false; onDelete(msg.id) },
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Reply bar
            replyTarget?.let { target ->
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("رد على ${target.senderName.ifBlank { myName }}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = SentBubbleColor)
                            Text(target.text, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { replyTarget = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "إلغاء الرد")
                        }
                    }
                }
            }

            // Input bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 1200) draft = it },
                    placeholder = { Text("اكتب رسالة خاصة...") },
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4,
                    modifier = Modifier.weight(1f).testTag("dm_message_input"),
                )
                Surface(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onSend(draft, replyTarget)
                            draft = ""
                            replyTarget = null
                        }
                    },
                    enabled = draft.isNotBlank(),
                    shape = CircleShape,
                    color = if (draft.isNotBlank()) SentBubbleColor else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(48.dp).testTag("dm_send_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "إرسال",
                            tint = if (draft.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SocialSpaceChatOverlay(
    space: SocialSpace,
    currentUserId: String,
    isAppAdmin: Boolean,
    messagesState: UiState<List<SpaceMessage>>,
    onBack: () -> Unit,
    onSend: (text: String, replyTo: SpaceMessage?) -> Unit,
    onToggleLike: (SpaceMessage) -> Unit,
    onTogglePin: (SpaceMessage) -> Unit,
    onDeleteMessage: (msgId: String) -> Unit,
    onJoin: () -> Unit,
    onLeave: () -> Unit,
    onUpdateSettings: (name: String, desc: String, onlyAdminsPost: Boolean, inviteEnabled: Boolean, publicSpace: Boolean) -> Unit,
    onRegenerateInvite: () -> Unit,
    onDeleteSpace: () -> Unit,
    onAddFriendOrMessage: (uid: String, name: String, track: String) -> Unit,
    onShareInvite: () -> Unit,
    onNotify: (String) -> Unit,
) {
    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BackHandler(onBack = onBack)
        val clipboard = LocalClipboardManager.current
        var draft by remember { mutableStateOf("") }
        var replyTarget by remember { mutableStateOf<SpaceMessage?>(null) }
        var showInfoSheet by remember { mutableStateOf(false) }

        val messages = (messagesState as? UiState.Success)?.data.orEmpty()
        val pinnedMessage = messages.lastOrNull { it.pinned }
        val isMember = space.isMember(currentUserId) || isAppAdmin
        val canManage = space.isOwner(currentUserId) || isAppAdmin
        val canPost = space.canPost(currentUserId, isAppAdmin)
        val headerStart = if (space.isChannel) ChannelHeaderStart else ChatHeaderStart
        val headerEnd = if (space.isChannel) ChannelHeaderEnd else ChatHeaderEnd
        val listState = rememberLazyListState()

        LaunchedEffect(messages.size) {
            if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding(),
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(headerStart, headerEnd)))
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                }
                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (space.isChannel) Icons.Filled.Campaign else Icons.Filled.Groups, contentDescription = null, tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f).clickable { showInfoSheet = true }) {
                    Text(space.name, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${if (space.isChannel) "قناة" else "جروب"} • ${space.memberCount} عضو",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.86f),
                    )
                }
                IconButton(onClick = onShareInvite) {
                    Icon(Icons.Filled.Share, contentDescription = "مشاركة رابط الدعوة", tint = Color.White)
                }
                IconButton(onClick = { showInfoSheet = true }) {
                    Icon(Icons.Filled.Info, contentDescription = "معلومات وإعدادات", tint = Color.White)
                }
            }

            // Pinned banner
            pinnedMessage?.let { pinned ->
                Surface(color = headerStart.copy(alpha = 0.1f), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.PushPin, contentDescription = null, tint = headerStart, modifier = Modifier.size(16.dp))
                        Text(pinned.text, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    }
                }
            }

            // Messages list
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (messagesState) {
                    is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    is UiState.Error -> Text(messagesState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.align(Alignment.Center).padding(24.dp))
                    is UiState.Success -> if (messages.isEmpty()) {
                        Column(
                            modifier = Modifier.align(Alignment.Center).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(if (space.isChannel) Icons.Filled.Campaign else Icons.Filled.Groups, contentDescription = null, tint = headerStart, modifier = Modifier.size(40.dp))
                            Text(if (space.isChannel) "لا توجد منشورات في القناة بعد" else "ابدأ أول رسالة في الجروب!", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("رابط الدعوة جاهز لمشاركته مع أصدقائك.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                val isMine = msg.senderId == currentUserId
                                val liked = currentUserId in msg.likedBy
                                var menuOpen by remember { mutableStateOf(false) }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = if (isMine && !space.isChannel) Arrangement.Start else Arrangement.End,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (isMine && !space.isChannel) headerStart else MaterialTheme.colorScheme.surface,
                                        border = if (isMine && !space.isChannel) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.widthIn(max = if (space.isChannel) 360.dp else 300.dp),
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = if (isMine) "أنت" else msg.senderName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isMine && !space.isChannel) Color.White else headerStart,
                                                )
                                                if (msg.pinned) {
                                                    Icon(Icons.Filled.PushPin, contentDescription = "مثبتة", tint = if (isMine && !space.isChannel) Color.White else headerStart, modifier = Modifier.size(13.dp))
                                                }
                                                Spacer(Modifier.weight(1f))
                                                Box {
                                                    Icon(
                                                        Icons.Filled.MoreVert,
                                                        contentDescription = "خيارات",
                                                        tint = if (isMine && !space.isChannel) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp).clickable { menuOpen = true },
                                                    )
                                                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                                        if (canPost) {
                                                            DropdownMenuItem(
                                                                text = { Text("رد") },
                                                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null) },
                                                                onClick = { menuOpen = false; replyTarget = msg },
                                                            )
                                                        }
                                                        DropdownMenuItem(
                                                            text = { Text("نسخ") },
                                                            leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                                                            onClick = {
                                                                menuOpen = false
                                                                clipboard.setText(AnnotatedString(msg.text))
                                                                onNotify("تم نسخ الرسالة")
                                                            },
                                                        )
                                                        if (!isMine) {
                                                            DropdownMenuItem(
                                                                text = { Text("مراسلة خاصة") },
                                                                onClick = {
                                                                    menuOpen = false
                                                                    onAddFriendOrMessage(msg.senderId, msg.senderName, msg.senderTrack)
                                                                },
                                                            )
                                                        }
                                                        if (canManage || space.isSpaceAdmin(currentUserId)) {
                                                            DropdownMenuItem(
                                                                text = { Text(if (msg.pinned) "إلغاء التثبيت" else "تثبيت") },
                                                                leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                                                                onClick = { menuOpen = false; onTogglePin(msg) },
                                                            )
                                                        }
                                                        if (isMine || canManage || space.isSpaceAdmin(currentUserId)) {
                                                            DropdownMenuItem(
                                                                text = { Text("حذف", color = MaterialTheme.colorScheme.error) },
                                                                leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                                                onClick = { menuOpen = false; onDeleteMessage(msg.id) },
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            if (!msg.replyToText.isNullOrBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = if (isMine && !space.isChannel) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                                                ) {
                                                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                                        Text(msg.replyToName ?: "رسالة", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                        Text(msg.replyToText, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                            }
                                            Text(
                                                text = msg.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (isMine && !space.isChannel) Color.White else MaterialTheme.colorScheme.onSurface,
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Text(
                                                    text = msg.createdAt?.let { formatArabicRelativeTime(it) } ?: "الآن",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isMine && !space.isChannel) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Row(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .clickable { onToggleLike(msg) }
                                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = if (liked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                                        contentDescription = "إعجاب",
                                                        tint = if (isMine && !space.isChannel) Color.White else headerStart,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    if (msg.likedBy.isNotEmpty()) {
                                                        Text(
                                                            text = "${msg.likedBy.size}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (isMine && !space.isChannel) Color.White else headerStart,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Reply bar
            replyTarget?.let { target ->
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("رد على ${target.senderName}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = headerStart)
                            Text(target.text, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { replyTarget = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "إلغاء الرد")
                        }
                    }
                }
            }

            // Composer / Follow / Read-only footer
            when {
                !isMember -> Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onJoin,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = headerStart),
                        modifier = Modifier.fillMaxWidth().padding(12.dp).height(48.dp),
                    ) {
                        Text(if (space.isChannel) "متابعة القناة" else "الانضمام للجروب", fontWeight = FontWeight.Bold)
                    }
                }
                !canPost -> Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (space.isChannel) "هذه قناة بث — المشرف فقط ينشر، ويمكنك التفاعل ومشاركة الرابط." else "الإرسال متاح للمشرفين فقط في هذا الجروب حالياً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
                else -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 1200) draft = it },
                        placeholder = { Text(if (space.isChannel) "اكتب منشوراً للمتابعين..." else "اكتب رسالة للجروب...") },
                        shape = RoundedCornerShape(24.dp),
                        maxLines = 4,
                        modifier = Modifier.weight(1f).testTag("space_message_input"),
                    )
                    Surface(
                        onClick = {
                            if (draft.isNotBlank()) {
                                onSend(draft, replyTarget)
                                draft = ""
                                replyTarget = null
                            }
                        },
                        enabled = draft.isNotBlank(),
                        shape = CircleShape,
                        color = if (draft.isNotBlank()) headerStart else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(48.dp).testTag("space_send_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال", tint = if (draft.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        if (showInfoSheet) {
            SpaceInfoDialog(
                space = space,
                currentUserId = currentUserId,
                canManage = canManage,
                isMember = isMember,
                onDismiss = { showInfoSheet = false },
                onCopyInvite = {
                    val link = "${SocialConstants.INVITE_DEEP_PREFIX}${space.inviteCode}"
                    clipboard.setText(AnnotatedString(link))
                    onNotify("تم نسخ رابط الدعوة!")
                },
                onShareInvite = onShareInvite,
                onRegenerateInvite = onRegenerateInvite,
                onUpdateSettings = { n, d, ao, ie, pub ->
                    onUpdateSettings(n, d, ao, ie, pub)
                    showInfoSheet = false
                },
                onLeave = {
                    showInfoSheet = false
                    onLeave()
                },
                onDelete = {
                    showInfoSheet = false
                    onDeleteSpace()
                },
            )
        }
    }
}

@Composable
private fun SpaceInfoDialog(
    space: SocialSpace,
    currentUserId: String,
    canManage: Boolean,
    isMember: Boolean,
    onDismiss: () -> Unit,
    onCopyInvite: () -> Unit,
    onShareInvite: () -> Unit,
    onRegenerateInvite: () -> Unit,
    onUpdateSettings: (name: String, desc: String, onlyAdminsPost: Boolean, inviteEnabled: Boolean, publicSpace: Boolean) -> Unit,
    onLeave: () -> Unit,
    onDelete: () -> Unit,
) {
    var name by remember(space) { mutableStateOf(space.name) }
    var desc by remember(space) { mutableStateOf(space.description) }
    var onlyAdminsPost by remember(space) { mutableStateOf(space.onlyAdminsPost) }
    var inviteEnabled by remember(space) { mutableStateOf(space.inviteEnabled) }
    var publicSpace by remember(space) { mutableStateOf(space.publicSpace) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (space.isChannel) "معلومات القناة والرابط" else "معلومات الجروب والرابط", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                Text("إعادة توليد الرابط (إلغاء القديم)")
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
                        value = desc,
                        onValueChange = { if (it.length <= 300) desc = it },
                        label = { Text("الوصف") },
                        minLines = 2,
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("تفعيل رابط الدعوة", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = inviteEnabled, onCheckedChange = { inviteEnabled = it })
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("ظاهر في القنوات/الجروبات العامة", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = publicSpace, onCheckedChange = { publicSpace = it })
                    }
                    if (space.isGroup) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text("الإرسال للمشرفين فقط", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = onlyAdminsPost, onCheckedChange = { onlyAdminsPost = it })
                        }
                    }
                } else {
                    Text(space.description.ifBlank { "لا يوجد وصف مضاف." }, style = MaterialTheme.typography.bodySmall)
                    Text("المشرف: ${space.ownerName} • الأعضاء: ${space.memberCount}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                if (canManage) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (space.isChannel) "حذف القناة نهائياً" else "حذف الجروب نهائياً")
                    }
                } else if (isMember && !space.isOwner(currentUserId)) {
                    TextButton(
                        onClick = onLeave,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (space.isChannel) "إلغاء المتابعة" else "مغادرة الجروب")
                    }
                }
            }
        },
        confirmButton = {
            if (canManage) {
                Button(
                    onClick = { onUpdateSettings(name, desc, onlyAdminsPost, inviteEnabled, publicSpace) },
                    enabled = name.trim().length >= 2,
                ) {
                    Text("حفظ")
                }
            } else {
                TextButton(onClick = onDismiss) { Text("إغلاق") }
            }
        },
        dismissButton = {
            if (canManage) TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}
