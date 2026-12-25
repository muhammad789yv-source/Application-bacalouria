package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.DisposableEffect
import com.example.data.AccountStatus
import com.example.data.ChatRoom
import com.example.data.GroupChatMessage
import com.example.data.MediaAttachment
import com.example.data.UiState
import com.example.data.UserRole
import com.example.ui.components.AuthorAvatarCircle
import com.example.ui.components.ForumAttachmentControls
import com.example.ui.components.ForumAttachmentViewer
import com.example.ui.components.formatArabicRelativeTime
import com.example.utils.VoiceNotePlayer

@Composable
fun ForumGroupChatTab(
    activeRoomId: String,
    messagesState: UiState<List<GroupChatMessage>>,
    currentUserId: String,
    currentStatus: AccountStatus,
    isAdmin: Boolean,
    chatLocked: Boolean,
    onSelectRoom: (String) -> Unit,
    onSendMessage: (text: String, replyTo: GroupChatMessage?, attachment: MediaAttachment?) -> Unit,
    onToggleLike: (GroupChatMessage) -> Unit,
    onTogglePin: (GroupChatMessage) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onReportMessage: (GroupChatMessage) -> Unit,
    onModerateAuthor: (authorId: String, status: AccountStatus) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboard = LocalClipboardManager.current
    var draft by remember { mutableStateOf("") }
    var pendingAttachment by remember { mutableStateOf<MediaAttachment?>(null) }
    var replyTarget by remember { mutableStateOf<GroupChatMessage?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val audioPlayer = remember(context) { VoiceNotePlayer(context) }
    var playingAudioKey by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    DisposableEffect(Unit) {
        onDispose { audioPlayer.release() }
    }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val displayedMessages = remember(messages, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) messages else messages.filter {
            it.text.contains(q, ignoreCase = true) || it.authorName.contains(q, ignoreCase = true)
        }
    }
    val activeRoom = remember(activeRoomId) {
        ChatRoom.entries.firstOrNull { it.id == activeRoomId } ?: ChatRoom.GENERAL
    }
    val pinnedMessage = messages.lastOrNull { it.pinned }
    val canSend = isAdmin || (!chatLocked && currentStatus == AccountStatus.ACTIVE)

    LaunchedEffect(displayedMessages.size, activeRoomId) {
        if (displayedMessages.isNotEmpty() && searchQuery.isBlank()) {
            listState.animateScrollToItem(displayedMessages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Study Room Selector Strip
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(ChatRoom.entries, key = { it.id }) { room ->
                FilterChip(
                    selected = activeRoomId == room.id,
                    onClick = {
                        replyTarget = null
                        onSelectRoom(room.id)
                    },
                    label = {
                        Text(
                            text = room.labelAr,
                            fontWeight = if (activeRoomId == room.id) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    modifier = Modifier.testTag("chat_room_${room.id}"),
                )
            }
        }

        // Room header bar with message count and search toggle
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${activeRoom.labelAr} • ${messages.size} رسالة",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = activeRoom.subtitleAr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = {
                    showSearch = !showSearch
                    if (!showSearch) searchQuery = ""
                }) {
                    Icon(
                        imageVector = if (showSearch) Icons.Filled.Close else Icons.Filled.Search,
                        contentDescription = "بحث في المحادثة",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        if (showSearch) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("ابحث داخل غرفة ${activeRoom.labelAr}...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }

        // Pinned message banner
        if (pinnedMessage != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(16.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "رسالة مثبّتة • ${pinnedMessage.authorName}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Text(
                            text = pinnedMessage.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (isAdmin) {
                        IconButton(onClick = { onTogglePin(pinnedMessage) }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "إلغاء التثبيت",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Messages area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                UiState.Loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.5.dp)
                }

                is UiState.Error -> Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = messagesState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                is UiState.Success -> if (displayedMessages.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(64.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Forum,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (searchQuery.isNotBlank()) "لا توجد رسائل مطابقة للبحث"
                            else "ابدأ المحادثة في غرفة ${activeRoom.labelAr}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "اسأل زملاءك أو شارك ملخصاً مفيداً أو شجّع غيرك على المذاكرة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(displayedMessages, key = { it.id }) { msg ->
                            val isMine = msg.authorId == currentUserId
                            val isLiked = currentUserId in msg.likedBy
                            ChatBubbleItem(
                                message = msg,
                                isMine = isMine,
                                isLiked = isLiked,
                                isAdmin = isAdmin,
                                playingAudioKey = playingAudioKey,
                                audioPlayer = audioPlayer,
                                onPlayingAudioChanged = { playingAudioKey = it },
                                onReply = { replyTarget = msg },
                                onToggleLike = { onToggleLike(msg) },
                                onTogglePin = { onTogglePin(msg) },
                                onCopy = {
                                    clipboard.setText(AnnotatedString(msg.text))
                                    onNotify("تم نسخ الرسالة")
                                },
                                onDelete = { onDeleteMessage(msg.id) },
                                onReport = { onReportMessage(msg) },
                                onMuteAuthor = { onModerateAuthor(msg.authorId, AccountStatus.MUTED) },
                                onBanAuthor = { onModerateAuthor(msg.authorId, AccountStatus.BANNED) },
                                onNotify = onNotify,
                            )
                        }
                    }
                }
            }
        }

        // Composer / Moderation State Banner
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (replyTarget != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Reply,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "رد على ${replyTarget?.authorName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = replyTarget?.text.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { replyTarget = null }) {
                                Icon(Icons.Filled.Close, contentDescription = "إلغاء الرد", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                if (!canSend) {
                    val lockedMsg = when {
                        currentStatus == AccountStatus.BANNED -> "تم حظر حسابك من المشاركة في المحادثة بواسطة الإدارة."
                        currentStatus == AccountStatus.MUTED -> "تم كتم حسابك مؤقتاً — يمكنك القراءة فقط حالياً."
                        else -> "المحادثة مغلقة مؤقتاً من قِبل المالك (وضع القراءة فقط)."
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (chatLocked) Icons.Filled.Lock else Icons.Filled.VolumeOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = lockedMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                } else {
                    ForumAttachmentControls(
                        pendingAttachment = pendingAttachment,
                        onAttachmentReady = { pendingAttachment = it },
                        onNotify = onNotify,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val canSubmit = draft.isNotBlank() || pendingAttachment != null
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { if (it.length <= 800) draft = it },
                            placeholder = {
                                Text(
                                    text = if (chatLocked && isAdmin) "إرسال كمشرف (الغرفة مقفلة للطلاب)..." else "اكتب رسالتك أو أرفق صورة/ملف/صوت...",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_message_input"),
                            shape = RoundedCornerShape(22.dp),
                            maxLines = 3,
                        )
                        Surface(
                            shape = CircleShape,
                            color = if (canSubmit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = canSubmit) {
                                    onSendMessage(draft, replyTarget, pendingAttachment)
                                    draft = ""
                                    replyTarget = null
                                    pendingAttachment = null
                                }
                                .testTag("send_chat_message_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "إرسال الرسالة",
                                    tint = if (canSubmit) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleItem(
    message: GroupChatMessage,
    isMine: Boolean,
    isLiked: Boolean,
    isAdmin: Boolean,
    playingAudioKey: String?,
    audioPlayer: VoiceNotePlayer,
    onPlayingAudioChanged: (String?) -> Unit,
    onReply: () -> Unit,
    onToggleLike: () -> Unit,
    onTogglePin: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
    onMuteAuthor: () -> Unit,
    onBanAuthor: () -> Unit,
    onNotify: (String) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val timeText = remember(message.createdAt) {
        formatArabicRelativeTime(message.createdAt)
    }

    val bubbleColor = when {
        isMine -> MaterialTheme.colorScheme.primaryContainer
        message.authorRoleEnum == UserRole.OWNER -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
        message.authorRoleEnum == UserRole.MODERATOR -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
        else -> MaterialTheme.colorScheme.surface
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 310.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isMine) 18.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 18.dp,
            ),
            color = bubbleColor,
            shadowElevation = if (isMine) 0.dp else 1.dp,
            border = if (message.pinned) BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary) else null,
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                // Author header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!isMine) {
                        AuthorAvatarCircle(name = message.authorName, size = 24.dp)
                    }
                    Text(
                        text = if (isMine) "أنت" else message.authorName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    AuthorRoleBadge(role = message.authorRoleEnum)
                    if (message.authorRoleEnum == UserRole.STUDENT && message.authorTrack.isNotBlank()) {
                        Text(
                            text = "• ${message.authorTrack}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.minimumInteractiveComponentSize().size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "خيارات الرسالة",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("رد على الرسالة") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onReply()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("نسخ النص") },
                                leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onCopy()
                                },
                            )
                            if (isAdmin) {
                                DropdownMenuItem(
                                    text = { Text(if (message.pinned) "إلغاء التثبيت" else "تثبيت الرسالة") },
                                    leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onTogglePin()
                                    },
                                )
                            }
                            if (!isMine) {
                                DropdownMenuItem(
                                    text = { Text("إبلاغ عن محتوى") },
                                    leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onReport()
                                    },
                                )
                            }
                            if (isMine || isAdmin) {
                                DropdownMenuItem(
                                    text = { Text("حذف الرسالة", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDelete()
                                    },
                                )
                            }
                            if (isAdmin && !isMine && message.authorRoleEnum != UserRole.OWNER) {
                                DropdownMenuItem(
                                    text = { Text("كتم الكاتب") },
                                    leadingIcon = { Icon(Icons.Filled.VolumeOff, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onMuteAuthor()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("حظر الكاتب", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.Block,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onBanAuthor()
                                    },
                                )
                            }
                        }
                    }
                }

                // Reply preview quote
                if (!message.replyToText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Text(
                                text = message.replyToName ?: "رسالة",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            Text(
                                text = message.replyToText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                message.attachment?.let { attachment ->
                    ForumAttachmentViewer(
                        attachment = attachment,
                        itemKey = "chat_${message.id}",
                        playingAudioKey = playingAudioKey,
                        audioPlayer = audioPlayer,
                        onPlayingAudioChanged = onPlayingAudioChanged,
                        onNotify = onNotify,
                        modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
                    )
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Footer row: timestamp + like pill + quick reply
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isLiked) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onToggleLike)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = if (isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                contentDescription = "إعجاب",
                                tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            if (message.likedBy.isNotEmpty()) {
                                Text(
                                    text = message.likedBy.size.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Transparent,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onReply)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Reply,
                            contentDescription = "رد سريع",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AuthorRoleBadge(role: UserRole) {
    when (role) {
        UserRole.OWNER -> Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.tertiary,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.WorkspacePremium,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(11.dp),
                )
                Text(
                    text = "المالك",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        UserRole.MODERATOR -> Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.secondary,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(11.dp),
                )
                Text(
                    text = "مشرف",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        UserRole.STUDENT -> Unit
    }
}
