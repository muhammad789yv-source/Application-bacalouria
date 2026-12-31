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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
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
import com.example.data.FileBlobRepository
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
    onDeleteMessagesBatch: (List<GroupChatMessage>) -> Unit = {},
    onReportMessage: (GroupChatMessage) -> Unit,
    onModerateAuthor: (authorId: String, status: AccountStatus) -> Unit,
    onRetry: () -> Unit = {},
    onNotify: (String) -> Unit,
    blobRepository: FileBlobRepository? = null,
    autoDownloadMedia: Boolean = true,
    onOpenSettings: (() -> Unit)? = null,
    onStartDirectChat: ((uid: String, name: String, track: String) -> Unit)? = null,
    onAddFriend: ((uid: String, name: String, track: String) -> Unit)? = null,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboard = LocalClipboardManager.current
    var draft by remember { mutableStateOf("") }
    var pendingAttachment by remember { mutableStateOf<MediaAttachment?>(null) }
    var replyTarget by remember { mutableStateOf<GroupChatMessage?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var pendingDeleteMessage by remember { mutableStateOf<GroupChatMessage?>(null) }
    var showClearRoomConfirm by remember { mutableStateOf(false) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    val audioPlayer = remember(context) { VoiceNotePlayer(context) }
    var playingAudioKey by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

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

    val showScrollToBottom by remember(displayedMessages.size) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            displayedMessages.size > 4 && lastVisible < displayedMessages.lastIndex - 1
        }
    }

    var lastScrolledRoom by remember { mutableStateOf<String?>(null) }
    var forceScrollAfterSend by remember { mutableStateOf(false) }
    LaunchedEffect(displayedMessages.size, activeRoomId, forceScrollAfterSend) {
        if (displayedMessages.isNotEmpty() && searchQuery.isBlank()) {
            val switchedRoom = lastScrolledRoom != activeRoomId
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val nearBottom = lastVisible >= displayedMessages.lastIndex - 3
            if (switchedRoom || nearBottom || forceScrollAfterSend) {
                lastScrolledRoom = activeRoomId
                forceScrollAfterSend = false
                listState.animateScrollToItem(displayedMessages.lastIndex)
            }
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
                        if (activeRoomId != room.id) {
                            replyTarget = null
                            selectionMode = false
                            selectedIds = emptySet()
                            lastScrolledRoom = null
                            audioPlayer.stop { playingAudioKey = it }
                            onSelectRoom(room.id)
                        }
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

        // Room header bar with message count, search toggle, and Owner/Admin moderation toolbar
        Surface(
            color = if (selectionMode) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (selectionMode && isAdmin) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = {
                            selectionMode = false
                            selectedIds = emptySet()
                        },
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "إلغاء التحديد")
                    }
                    Text(
                        text = "محدد: ${selectedIds.size}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        enabled = displayedMessages.isNotEmpty(),
                        onClick = {
                            selectedIds = if (displayedMessages.isNotEmpty() && selectedIds.size == displayedMessages.size) {
                                emptySet()
                            } else {
                                displayedMessages.map { it.id }.toSet()
                            }
                        },
                    ) {
                        Text(
                            if (displayedMessages.isNotEmpty() && selectedIds.size == displayedMessages.size) "إلغاء الكل"
                            else "تحديد الكل",
                        )
                    }
                    Button(
                        onClick = { showBatchDeleteConfirm = true },
                        enabled = selectedIds.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("delete_selected_messages_button"),
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("حذف (${selectedIds.size})")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                    if (isAdmin && displayedMessages.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                selectionMode = true
                                selectedIds = emptySet()
                            },
                            modifier = Modifier.testTag("chat_select_mode_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Checklist,
                                contentDescription = "تحديد رسائل للحذف",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(
                            onClick = { showClearRoomConfirm = true },
                            modifier = Modifier.testTag("clear_chat_room_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = "مسح رسائل الغرفة",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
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

                is UiState.Error -> Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                ) {
                    Text(
                        text = messagesState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("إعادة المحاولة")
                    }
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
                        items(displayedMessages.size, key = { idx -> displayedMessages[idx].id }) { index ->
                            val msg = displayedMessages[index]
                            val currentDayLabel = formatArabicDayLabel(msg.createdAt)
                            val prevDayLabel = if (index > 0) formatArabicDayLabel(displayedMessages[index - 1].createdAt) else null
                            if (currentDayLabel != null && currentDayLabel != prevDayLabel) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                                    ) {
                                        Text(
                                            text = currentDayLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                            val isMine = msg.authorId == currentUserId
                            val isLiked = currentUserId in msg.likedBy
                            val isSelected = msg.id in selectedIds
                            ChatBubbleItem(
                                message = msg,
                                isMine = isMine,
                                isLiked = isLiked,
                                isAdmin = isAdmin,
                                selectionMode = selectionMode,
                                isSelected = isSelected,
                                onToggleSelect = {
                                    selectedIds = if (isSelected) selectedIds - msg.id else selectedIds + msg.id
                                },
                                playingAudioKey = playingAudioKey,
                                audioPlayer = audioPlayer,
                                onPlayingAudioChanged = { playingAudioKey = it },
                                onReply = { replyTarget = msg },
                                onJumpToReply = { replyId ->
                                    val targetIdx = displayedMessages.indexOfFirst { it.id == replyId }
                                    if (targetIdx >= 0) {
                                        scope.launch { listState.animateScrollToItem(targetIdx) }
                                    } else {
                                        onNotify("الرسالة الأصلية غير ظاهرة ضمن الفلتر الحالي.")
                                    }
                                },
                                onToggleLike = { onToggleLike(msg) },
                                onTogglePin = { onTogglePin(msg) },
                                onCopy = {
                                    clipboard.setText(AnnotatedString(msg.text))
                                    onNotify("تم نسخ الرسالة")
                                },
                                onDelete = { pendingDeleteMessage = msg },
                                onReport = { onReportMessage(msg) },
                                onMuteAuthor = { onModerateAuthor(msg.authorId, AccountStatus.MUTED) },
                                onDirectMessage = onStartDirectChat?.let { cb ->
                                    { cb(msg.authorId, msg.authorName, msg.authorTrack) }
                                },
                                onAddFriend = onAddFriend?.let { cb ->
                                    { cb(msg.authorId, msg.authorName, msg.authorTrack) }
                                },
                                onBanAuthor = { onModerateAuthor(msg.authorId, AccountStatus.BANNED) },
                                onNotify = onNotify,
                                blobRepository = blobRepository,
                                autoDownloadMedia = autoDownloadMedia,
                            )
                        }
                    }
                    if (showScrollToBottom) {
                        SmallFloatingActionButton(
                            onClick = {
                                scope.launch {
                                    if (displayedMessages.isNotEmpty()) {
                                        listState.animateScrollToItem(displayedMessages.lastIndex)
                                    }
                                }
                            },
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp)
                                .testTag("chat_scroll_bottom_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "النزول لآخر الرسائل",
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
                    val quickPhrases = remember {
                        listOf("أحسنت!", "شكراً لك", "فكرة ممتازة", "ممكن توضيح؟", "تم الحل")
                    }
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(quickPhrases) { phrase ->
                            Surface(
                                onClick = {
                                    draft = if (draft.isBlank()) phrase else "$draft $phrase"
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            ) {
                                Text(
                                    text = phrase,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                    ForumAttachmentControls(
                        pendingAttachment = pendingAttachment,
                        onAttachmentReady = { pendingAttachment = it },
                        onNotify = onNotify,
                        blobRepository = blobRepository,
                        onOpenSettings = onOpenSettings,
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
                                    forceScrollAfterSend = true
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

    pendingDeleteMessage?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteMessage = null },
            icon = {
                Icon(
                    Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = { Text("حذف الرسالة نهائياً؟", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "سيتم حذف رسالة «${target.authorName}» نهائياً من الغرفة للجميع:\n${target.text.take(120)}",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMessage(target.id)
                        pendingDeleteMessage = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteMessage = null }) { Text("إلغاء") }
            },
        )
    }

    if (showBatchDeleteConfirm) {
        val toDelete = displayedMessages.filter { it.id in selectedIds }
        AlertDialog(
            onDismissRequest = { showBatchDeleteConfirm = false },
            icon = {
                Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            },
            title = { Text("حذف ${toDelete.size} رسالة محددة؟", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف جميع الرسائل المحددة نهائياً من غرفة ${activeRoom.labelAr} ولن يمكن التراجع عن ذلك.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMessagesBatch(toDelete)
                        showBatchDeleteConfirm = false
                        selectionMode = false
                        selectedIds = emptySet()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("حذف الكل")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDeleteConfirm = false }) { Text("إلغاء") }
            },
        )
    }

    if (showClearRoomConfirm) {
        AlertDialog(
            onDismissRequest = { showClearRoomConfirm = false },
            icon = {
                Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            },
            title = { Text("مسح كل رسائل غرفة ${activeRoom.labelAr}؟", fontWeight = FontWeight.Bold) },
            text = { Text("أنت على وشك حذف ${messages.size} رسالة من هذه الغرفة لجميع الطلاب. هل تريد المتابعة؟") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMessagesBatch(messages)
                        showClearRoomConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("نعم، مسح الغرفة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearRoomConfirm = false }) { Text("إلغاء") }
            },
        )
    }
}

@Composable
private fun ChatBubbleItem(
    message: GroupChatMessage,
    isMine: Boolean,
    isLiked: Boolean,
    isAdmin: Boolean,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    playingAudioKey: String?,
    audioPlayer: VoiceNotePlayer,
    onPlayingAudioChanged: (String?) -> Unit,
    onReply: () -> Unit,
    onJumpToReply: (String) -> Unit = {},
    onToggleLike: () -> Unit,
    onTogglePin: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
    onMuteAuthor: () -> Unit,
    onDirectMessage: (() -> Unit)? = null,
    onAddFriend: (() -> Unit)? = null,
    onBanAuthor: () -> Unit,
    onNotify: (String) -> Unit,
    blobRepository: FileBlobRepository? = null,
    autoDownloadMedia: Boolean = true,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val timeText = remember(message.createdAt) {
        formatArabicRelativeTime(message.createdAt)
    }

    val bubbleColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)
        isMine -> MaterialTheme.colorScheme.primaryContainer
        message.authorRoleEnum == UserRole.OWNER -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
        message.authorRoleEnum == UserRole.MODERATOR -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
        else -> MaterialTheme.colorScheme.surface
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (selectionMode) {
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onToggleSelect)
                } else {
                    Modifier
                },
            ),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selectionMode) {
            Icon(
                imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = if (isSelected) "محددة" else "غير محددة",
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .size(22.dp),
            )
        }
        Surface(
            modifier = Modifier.widthIn(max = 310.dp),
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isMine) 20.dp else 5.dp,
                bottomEnd = if (isMine) 5.dp else 20.dp,
            ),
            color = bubbleColor,
            shadowElevation = if (isMine) 0.dp else 1.5.dp,
            border = when {
                isSelected -> BorderStroke(1.6.dp, MaterialTheme.colorScheme.primary)
                message.pinned -> BorderStroke(1.2.dp, MaterialTheme.colorScheme.tertiary)
                !isMine -> BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant)
                else -> null
            },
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
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    AuthorRoleBadge(role = message.authorRoleEnum)
                    if (message.authorRoleEnum == UserRole.STUDENT && message.authorTrack.isNotBlank()) {
                        Text(
                            text = "• ${message.authorTrack}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "خيارات الرسالة",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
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
                            if (!isMine && onDirectMessage != null) {
                                DropdownMenuItem(
                                    text = { Text("مراسلة خاصة") },
                                    leadingIcon = { Icon(Icons.Filled.Forum, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onDirectMessage()
                                    },
                                )
                            }
                            if (!isMine && onAddFriend != null) {
                                DropdownMenuItem(
                                    text = { Text("إضافة صديق") },
                                    leadingIcon = { Icon(Icons.Filled.CheckCircle, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onAddFriend()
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

                // Reply preview quote (tappable to jump to original message)
                if (!message.replyToText.isNullOrBlank()) {
                    val replyId = message.replyToId
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .then(
                                if (!replyId.isNullOrBlank()) {
                                    Modifier.clickable { onJumpToReply(replyId) }
                                } else {
                                    Modifier
                                },
                            ),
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
                        blobRepository = blobRepository,
                        autoDownloadMedia = autoDownloadMedia,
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
                    if ((isAdmin || isMine) && !selectionMode) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onDelete)
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                .testTag("inline_delete_msg_${message.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "حذف الرسالة",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatArabicDayLabel(ts: com.google.firebase.Timestamp?): String? {
    if (ts == null) return null
    val today = java.util.Calendar.getInstance()
    val yesterday = java.util.Calendar.getInstance().apply {
        add(java.util.Calendar.DAY_OF_YEAR, -1)
    }
    val msgCal = java.util.Calendar.getInstance().apply {
        time = ts.toDate()
    }
    fun sameDay(a: java.util.Calendar, b: java.util.Calendar): Boolean =
        a.get(java.util.Calendar.YEAR) == b.get(java.util.Calendar.YEAR) &&
            a.get(java.util.Calendar.DAY_OF_YEAR) == b.get(java.util.Calendar.DAY_OF_YEAR)

    return when {
        sameDay(msgCal, today) -> "اليوم"
        sameDay(msgCal, yesterday) -> "أمس"
        else -> "${msgCal.get(java.util.Calendar.DAY_OF_MONTH)}/${msgCal.get(java.util.Calendar.MONTH) + 1}/${msgCal.get(java.util.Calendar.YEAR)}"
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
