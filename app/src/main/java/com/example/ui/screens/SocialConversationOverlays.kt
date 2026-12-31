package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddReaction
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DirectChat
import com.example.data.DirectMessage
import com.example.data.FileBlobRepository
import com.example.data.MediaAttachment
import com.example.data.PremiumThemePreset
import com.example.data.SocialConstants
import com.example.data.SocialSpace
import com.example.data.SpaceMessage
import com.example.data.SpamBotAppeal
import com.example.data.UiState
import com.example.ui.components.AuthorAvatarCircle
import com.example.ui.components.ForumAttachmentControls
import com.example.ui.components.ForumAttachmentViewer
import com.example.ui.components.GlowingActionCircle
import com.example.ui.components.PremiumNameRow
import com.example.ui.components.VerifiedStarBadge
import com.example.ui.components.chatWallpaperBackground
import com.example.ui.components.formatArabicRelativeTime
import com.example.ui.components.glowAura
import com.example.utils.VoiceNotePlayer
import kotlinx.coroutines.delay

private val ChatHeaderStart = Color(0xFF008F80)
private val ChatHeaderEnd = Color(0xFF0284C7)
private val SentBubbleColor = Color(0xFF008F80)
private val ChannelHeaderStart = Color(0xFF4338CA)
private val ChannelHeaderEnd = Color(0xFF7C3AED)

@Composable
fun DirectChatOverlay(
    chat: DirectChat,
    currentUserId: String,
    myName: String,
    isAppAdmin: Boolean,
    isOtherBlocked: Boolean,
    messagesState: UiState<List<DirectMessage>>,
    blobRepository: FileBlobRepository?,
    autoDownloadMedia: Boolean,
    onOpenSettings: (() -> Unit)?,
    onBack: () -> Unit,
    onSend: (text: String, replyTo: DirectMessage?, attachment: MediaAttachment?) -> Unit,
    onEdit: (msgId: String, newText: String) -> Unit,
    onDelete: (msgId: String) -> Unit,
    onBlockToggle: (block: Boolean, uid: String, name: String, track: String) -> Unit,
    onReportUser: (uid: String, name: String, reason: String) -> Unit,
    onNotify: (String) -> Unit,
) {
    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BackHandler(onBack = onBack)
        val context = LocalContext.current
        val clipboard = LocalClipboardManager.current
        val audioPlayer = remember(context) { VoiceNotePlayer(context) }
        var playingAudioKey by remember { mutableStateOf<String?>(null) }
        DisposableEffect(Unit) { onDispose { audioPlayer.stop { playingAudioKey = null } } }

        val otherUid = chat.otherUserId(currentUserId)
        val otherName = chat.otherName(currentUserId)
        val otherTrack = chat.otherTrack(currentUserId)
        var draft by remember { mutableStateOf("") }
        var pendingAttachment by remember { mutableStateOf<MediaAttachment?>(null) }
        var replyTarget by remember { mutableStateOf<DirectMessage?>(null) }
        var headerMenuOpen by remember { mutableStateOf(false) }
        var editingMessage by remember { mutableStateOf<DirectMessage?>(null) }
        var showReportUser by remember { mutableStateOf(false) }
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
            // Header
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
                    Text(
                        if (isOtherBlocked) "محظور • محادثة خاصة" else "محادثة خاصة • $otherTrack",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
                Box {
                    IconButton(onClick = { headerMenuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "خيارات المحادثة", tint = Color.White)
                    }
                    DropdownMenu(expanded = headerMenuOpen, onDismissRequest = { headerMenuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(if (isOtherBlocked) "فك الحظر" else "حظر المستخدم", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                headerMenuOpen = false
                                onBlockToggle(!isOtherBlocked, otherUid, otherName, otherTrack)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("إبلاغ عن المستخدم", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                headerMenuOpen = false
                                showReportUser = true
                            },
                        )
                    }
                }
            }

            // Messages list with static cached geometric wallpaper
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .chatWallpaperBackground(),
            ) {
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
                            Text("يمكنك إرسال صور، ملفات PDF، ورسائل صوتية بأمان.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                    val dmVerified = msg.senderVerified || msg.senderEmoji.isNotBlank()
                                    val dmAccent = if (msg.senderTheme.isNotBlank()) Color(PremiumThemePreset.fromKey(msg.senderTheme).accentHex) else Color(0xFFFDE047)
                                    Surface(
                                        shape = RoundedCornerShape(
                                            topStart = 20.dp,
                                            topEnd = 20.dp,
                                            bottomStart = if (isMine) 5.dp else 20.dp,
                                            bottomEnd = if (isMine) 20.dp else 5.dp,
                                        ),
                                        color = if (isMine) SentBubbleColor else MaterialTheme.colorScheme.surface,
                                        shadowElevation = if (isMine) 2.dp else 1.5.dp,
                                        border = when {
                                            dmVerified -> BorderStroke(1.5.dp, dmAccent.copy(alpha = 0.8f))
                                            !isMine -> BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                                            else -> null
                                        },
                                        modifier = Modifier.widthIn(max = 312.dp),
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (dmVerified) {
                                                PremiumNameRow(
                                                    name = if (isMine) "أنت" else msg.senderName,
                                                    isOwner = msg.senderEmoji == "👑",
                                                    isVerified = msg.senderVerified,
                                                    statusEmoji = msg.senderEmoji,
                                                    textColor = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                                    badgeSize = 14.dp,
                                                )
                                            }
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
                                            if (msg.attachment.hasContent) {
                                                ForumAttachmentViewer(
                                                    attachment = msg.attachment,
                                                    itemKey = "dm_${msg.id}",
                                                    playingAudioKey = playingAudioKey,
                                                    audioPlayer = audioPlayer,
                                                    onPlayingAudioChanged = { playingAudioKey = it },
                                                    onNotify = onNotify,
                                                    blobRepository = blobRepository,
                                                    autoDownloadMedia = autoDownloadMedia,
                                                )
                                            }
                                            if (msg.text.isNotBlank()) {
                                                Text(
                                                    text = msg.text,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = (msg.createdAt?.let { formatArabicRelativeTime(it) } ?: "الآن") + if (msg.edited) " • معدّلة" else "",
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
                                                        if (!isOtherBlocked) {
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
                                                        DropdownMenuItem(
                                                            text = { Text("مشاركة") },
                                                            leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                                            onClick = {
                                                                menuOpen = false
                                                                val intent = Intent(Intent.ACTION_SEND).apply {
                                                                    type = "text/plain"
                                                                    putExtra(Intent.EXTRA_TEXT, msg.text)
                                                                }
                                                                context.startActivity(Intent.createChooser(intent, "مشاركة الرسالة"))
                                                            },
                                                        )
                                                        if (isMine) {
                                                            DropdownMenuItem(
                                                                text = { Text("تعديل") },
                                                                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                                                onClick = { menuOpen = false; editingMessage = msg },
                                                            )
                                                        }
                                                        if (isMine || isAppAdmin) {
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

            // Composer or Blocked banner
            if (isOtherBlocked) {
                Surface(color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("قمت بحظر $otherName. ألغِ الحظر للمراسلة.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Button(onClick = { onBlockToggle(false, otherUid, otherName, otherTrack) }) {
                            Text("فك الحظر")
                        }
                    }
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp,
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ForumAttachmentControls(
                            pendingAttachment = pendingAttachment,
                            onAttachmentReady = { pendingAttachment = it },
                            onNotify = onNotify,
                            blobRepository = blobRepository,
                            onOpenSettings = onOpenSettings,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = draft,
                                onValueChange = { if (it.length <= 1200) draft = it },
                                placeholder = { Text("اكتب رسالة خاصة...") },
                                shape = RoundedCornerShape(26.dp),
                                maxLines = 4,
                                modifier = Modifier.weight(1f).testTag("dm_message_input"),
                            )
                        val canSendNow = draft.isNotBlank() || pendingAttachment?.hasContent == true
                        Surface(
                            onClick = {
                                if (canSendNow) {
                                    onSend(draft, replyTarget, pendingAttachment)
                                    draft = ""
                                    replyTarget = null
                                    pendingAttachment = null
                                }
                            },
                            enabled = canSendNow,
                            shape = CircleShape,
                            color = if (canSendNow) SentBubbleColor else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(48.dp).testTag("dm_send_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "إرسال",
                                    tint = if (canSendNow) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                    }
                }
            }
        }

        editingMessage?.let { target ->
            EditMessageDialog(
                initialText = target.text,
                onDismiss = { editingMessage = null },
                onSave = { updated ->
                    onEdit(target.id, updated)
                    editingMessage = null
                },
            )
        }

        if (showReportUser) {
            SocialReportDialog(
                title = "إبلاغ عن $otherName",
                onDismiss = { showReportUser = false },
                onSubmit = { reason ->
                    onReportUser(otherUid, otherName, reason)
                    showReportUser = false
                },
            )
        }
    }
}

@Composable
fun SocialSpaceChatOverlay(
    space: SocialSpace,
    currentUserId: String,
    isAppAdmin: Boolean,
    messagesState: UiState<List<SpaceMessage>>,
    blobRepository: FileBlobRepository?,
    autoDownloadMedia: Boolean,
    onOpenSettings: (() -> Unit)?,
    onBack: () -> Unit,
    onSend: (text: String, replyTo: SpaceMessage?, attachment: MediaAttachment?) -> Unit,
    onCreatePoll: (question: String, options: List<String>) -> Unit,
    onVotePoll: (msgId: String, optionIndex: Int) -> Unit,
    onToggleReaction: (SpaceMessage, emoji: String) -> Unit,
    onToggleLike: (SpaceMessage) -> Unit,
    onTogglePin: (SpaceMessage) -> Unit,
    onEditMessage: (msgId: String, newText: String) -> Unit,
    onDeleteMessage: (msgId: String) -> Unit,
    onMarkViewed: (msgId: String) -> Unit,
    onJoin: () -> Unit,
    onLeave: () -> Unit,
    onUpdateSettings: (name: String, desc: String, username: String, onlyAdminsPost: Boolean, inviteEnabled: Boolean, publicSpace: Boolean, slowModeSeconds: Long) -> Unit,
    onPromoteAdmin: (uid: String, name: String) -> Unit,
    onDemoteAdmin: (uid: String, name: String) -> Unit,
    onKickMember: (uid: String, name: String) -> Unit,
    onBanMember: (uid: String, name: String) -> Unit,
    onUnbanMember: (uid: String) -> Unit,
    onToggleSuspended: (Boolean) -> Unit,
    onRegenerateInvite: () -> Unit,
    onDeleteSpace: () -> Unit,
    onAddFriendOrMessage: (uid: String, name: String, track: String) -> Unit,
    onBlockUser: (uid: String, name: String, track: String) -> Unit,
    onReport: (targetType: String, targetId: String, parentSpaceId: String?, authorId: String, authorName: String, snippet: String, reason: String) -> Unit,
    onShareInvite: () -> Unit,
    onNotify: (String) -> Unit,
    appeals: List<SpamBotAppeal> = emptyList(),
    onToggleSpamBot: (Boolean) -> Unit = {},
    onSendBotMessage: (String) -> Unit = {},
    onSubmitSpamBotAppeal: (appealType: String, reason: String) -> Unit = { _, _ -> },
    onResolveSpamBotAppeal: (appeal: SpamBotAppeal, approve: Boolean) -> Unit = { _, _ -> },
    onRestoreAllBanned: () -> Unit = {},
    onRequestVerification: () -> Unit = {},
) {
    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BackHandler(onBack = onBack)
        val context = LocalContext.current
        val clipboard = LocalClipboardManager.current
        val audioPlayer = remember(context) { VoiceNotePlayer(context) }
        var playingAudioKey by remember { mutableStateOf<String?>(null) }
        DisposableEffect(Unit) { onDispose { audioPlayer.stop { playingAudioKey = null } } }

        var draft by remember { mutableStateOf("") }
        var pendingAttachment by remember { mutableStateOf<MediaAttachment?>(null) }
        var replyTarget by remember { mutableStateOf<SpaceMessage?>(null) }
        var showInfoSheet by remember { mutableStateOf(false) }
        var showPollDialog by remember { mutableStateOf(false) }
        var editingMessage by remember { mutableStateOf<SpaceMessage?>(null) }
        var reportingSpace by remember { mutableStateOf(false) }
        var reportingMessage by remember { mutableStateOf<SpaceMessage?>(null) }
        var showSpamBotDialog by remember { mutableStateOf(false) }
        var slowRemainingSec by remember { mutableLongStateOf(0L) }

        val messages = (messagesState as? UiState.Success)?.data.orEmpty()
        val pinnedMessage = messages.lastOrNull { it.pinned }
        val isMember = space.isMember(currentUserId) || isAppAdmin
        val isSpaceAdmin = space.isSpaceAdmin(currentUserId)
        val canManage = space.isOwner(currentUserId) || isAppAdmin
        val isBanned = space.isBanned(currentUserId) && !isAppAdmin
        val isExpired = space.isSubscriptionExpired()
        val canPost = space.canPost(currentUserId, isAppAdmin)
        val headerStart = when {
            space.suspended || isExpired -> MaterialTheme.colorScheme.error
            space.isChannel -> ChannelHeaderStart
            else -> ChatHeaderStart
        }
        val headerEnd = when {
            space.suspended || isExpired -> MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
            space.isChannel -> ChannelHeaderEnd
            else -> ChatHeaderEnd
        }
        val listState = rememberLazyListState()

        fun handleBotCommand(rawCmd: String) {
            val cmd = rawCmd.trim().lowercase()
            val response = when {
                cmd.startsWith("/الاوامر") || cmd.startsWith("/سبام") || cmd == "/help" ->
                    "أهلاً بك في بوت سبام 🤖\nالأوامر المتاحة:\n• /الاوامر — عرض قائمة الأوامر\n• /حسابي — فحص حالة حسابك والبلاغات\n• /البلاغات — ملخص الحظر وطلبات الاسترجاع\n• /استرجاع — خطوات فك الحظر واسترجاع الحساب\nكما يمكنك الضغط على أيقونة الروبوت بالأعلى لفتح لوحة البوت الكاملة!"
                cmd.startsWith("/حسابي") ->
                    "تقرير بوت سبام عن حسابك:\n• الحالة: ${if (isBanned) "محظور ⚠️" else "سليم ومفعّل ✅"}\n• الصلاحية: ${if (isAppAdmin) "إدارة التطبيق" else if (isSpaceAdmin) "مشرف المساحة" else "عضو"}\n• القناة/الجروب: ${if (isExpired) "اشتراك منتهي" else if (space.suspended) "موقوف مؤقتاً" else "نشط وآمن"}"
                cmd.startsWith("/البلاغات") ->
                    "ملخص الأمان من بوت سبام:\n• الحماية التلقائية: ${if (space.spamBotEnabled) "مفعّلة 🛡️" else "متوقفة"}\n• الحسابات المحظورة: ${space.bannedUids.size}\n• طلبات الاسترجاع المعلّقة: ${appeals.count { it.spaceId == space.id && it.status == SocialConstants.APPEAL_PENDING }}"
                cmd.startsWith("/استرجاع") ->
                    "لاسترجاع حساب محظور أو مراجعة بلاغ:\nافتح بوت سبام من أيقونة الروبوت بالأعلى → تبويب «استرجاع» وأرسل طلبك، أو يضغط المشرف «استرجاع حسابات الكل»."
                else -> null
            }
            if (response != null) {
                onSendBotMessage(response)
            }
        }

        LaunchedEffect(messages.size) {
            if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
        }
        LaunchedEffect(slowRemainingSec) {
            if (slowRemainingSec > 0L) {
                delay(1000L)
                slowRemainingSec = (slowRemainingSec - 1L).coerceAtLeast(0L)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding(),
        ) {
            // Telegram-Pro Glowing Header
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
                    modifier = Modifier
                        .size(44.dp)
                        .glowAura(Color.White, alpha = 0.25f, radiusMultiplier = 0.68f)
                        .clip(RoundedCornerShape(15.dp))
                        .background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (space.isChannel) Icons.Filled.Campaign else Icons.Filled.Groups,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(23.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f).clickable { showInfoSheet = true }) {
                    PremiumNameRow(
                        name = space.name,
                        isOwner = false,
                        isVerified = space.isVerifiedActive(),
                        statusEmoji = if (space.isVerifiedActive()) space.verifiedEmoji else "",
                        textColor = Color.White,
                        badgeSize = 16.dp,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (space.suspended || isExpired) Color(0xFFFCA5A5) else Color(0xFF4ADE80)),
                        )
                        Text(
                            text = buildString {
                                append(if (space.isChannel) "قناة" else "جروب")
                                append(" • ${space.memberCount} عضو")
                                if (space.isVerifiedActive() && space.remainingVerificationDays() > 0) {
                                    append(" • موثّق (${space.remainingVerificationDays()}ي)")
                                }
                                if (space.username.isNotBlank()) append(" • @${space.username}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                GlowingActionCircle(
                    icon = Icons.Filled.SmartToy,
                    contentDescription = "بوت سبام",
                    accent = Color(0xFF38BDF8),
                    onClick = { showSpamBotDialog = true },
                    size = 48.dp,
                    iconSize = 20.dp,
                    modifier = Modifier.testTag("open_spam_bot_btn"),
                )
                IconButton(onClick = onShareInvite) {
                    Icon(Icons.Filled.Share, contentDescription = "مشاركة رابط الدعوة", tint = Color.White)
                }
                IconButton(onClick = { showInfoSheet = true }) {
                    Icon(Icons.Filled.Info, contentDescription = "معلومات وإعدادات", tint = Color.White)
                }
            }

            if (space.suspended || isExpired) {
                Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = when {
                                isExpired -> "انتهى اشتراك التوثيق وتم حظر المساحة تلقائياً لحين التجديد."
                                space.suspendReason.isNotBlank() -> space.suspendReason
                                else -> "تم إيقاف هذه المساحة مؤقتاً بواسطة إدارة التطبيق."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        if (isExpired && canManage) {
                            Button(
                                onClick = onRequestVerification,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(48.dp),
                            ) { Text("تجديد", fontWeight = FontWeight.Bold) }
                        }
                    }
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

            // Messages list with static cached geometric wallpaper
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .chatWallpaperBackground(),
            ) {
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
                            Text("يدعم الصور، ملفات PDF، الصوت، والتصويتات التفاعلية.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                LaunchedEffect(msg.id) { onMarkViewed(msg.id) }
                                val isMine = msg.senderId == currentUserId
                                val liked = currentUserId in msg.likedBy
                                var menuOpen by remember { mutableStateOf(false) }
                                var showEmojiRow by remember { mutableStateOf(false) }
                                val isBot = msg.isBotMessage || msg.messageType == SocialConstants.MSG_TYPE_BOT
                                val isOwnerOrVerified = !isBot && (msg.isOwnerMessage || msg.senderVerified)
                                val senderAccent = if (msg.senderTheme.isNotBlank()) Color(PremiumThemePreset.fromKey(msg.senderTheme).accentHex) else Color(0xFFF59E0B)
                                val bubbleColor = when {
                                    isBot -> Color(0xFF0EA5E9).copy(alpha = 0.12f)
                                    isMine && !space.isChannel -> headerStart
                                    else -> MaterialTheme.colorScheme.surface
                                }
                                val bubbleBorder = when {
                                    isBot -> BorderStroke(1.5.dp, Color(0xFF0284C7).copy(alpha = 0.55f))
                                    isOwnerOrVerified -> BorderStroke(1.8.dp, senderAccent.copy(alpha = 0.85f))
                                    isMine && !space.isChannel -> null
                                    else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = when {
                                        isBot -> Arrangement.Center
                                        isMine && !space.isChannel -> Arrangement.Start
                                        else -> Arrangement.End
                                    },
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(
                                            topStart = 20.dp,
                                            topEnd = 20.dp,
                                            bottomStart = if (isMine && !space.isChannel && !isBot) 5.dp else 20.dp,
                                            bottomEnd = if (!isMine && !space.isChannel && !isBot) 5.dp else 20.dp,
                                        ),
                                        color = bubbleColor,
                                        shadowElevation = if (isBot) 4.dp else if (isOwnerOrVerified) 3.dp else 2.dp,
                                        border = bubbleBorder,
                                        modifier = Modifier.widthIn(max = if (space.isChannel || isBot) 365.dp else 284.dp),
                                    ) {
                                        val onBubbleColor = if (isMine && !space.isChannel && !isBot) Color.White else MaterialTheme.colorScheme.onSurface
                                        val subtleColor = if (isMine && !space.isChannel && !isBot) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                if (isBot) {
                                                    Icon(Icons.Filled.SmartToy, contentDescription = null, tint = Color(0xFF0284C7), modifier = Modifier.size(16.dp))
                                                    Text(
                                                        text = msg.botName.ifBlank { SocialConstants.BOT_NAME } + " 🤖",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = Color(0xFF0284C7),
                                                    )
                                                } else {
                                                    PremiumNameRow(
                                                        name = if (isMine) "أنت" else msg.senderName,
                                                        isOwner = msg.isOwnerMessage,
                                                        isVerified = msg.senderVerified,
                                                        statusEmoji = msg.senderEmoji,
                                                        textColor = if (isMine && !space.isChannel) Color.White else if (msg.isOwnerMessage) Color(0xFFD97706) else headerStart,
                                                        badgeSize = 15.dp,
                                                        modifier = Modifier.weight(1f, fill = false),
                                                    )
                                                }
                                                if (msg.pinned) {
                                                    Icon(Icons.Filled.PushPin, contentDescription = "مثبتة", tint = if (isMine && !space.isChannel && !isBot) Color.White else headerStart, modifier = Modifier.size(13.dp))
                                                }
                                                Spacer(Modifier.weight(1f))
                                                Box {
                                                    Icon(
                                                        Icons.Filled.MoreVert,
                                                        contentDescription = "خيارات",
                                                        tint = subtleColor,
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
                                                            text = { Text("تفاعل بإيموجي") },
                                                            leadingIcon = { Icon(Icons.Filled.AddReaction, contentDescription = null) },
                                                            onClick = { menuOpen = false; showEmojiRow = !showEmojiRow },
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
                                                        DropdownMenuItem(
                                                            text = { Text("مشاركة") },
                                                            leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                                            onClick = {
                                                                menuOpen = false
                                                                val intent = Intent(Intent.ACTION_SEND).apply {
                                                                    type = "text/plain"
                                                                    putExtra(Intent.EXTRA_TEXT, "${space.name}:\n${msg.text}")
                                                                }
                                                                context.startActivity(Intent.createChooser(intent, "مشاركة الرسالة"))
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
                                                            DropdownMenuItem(
                                                                text = { Text("حظر هذا المستخدم", color = MaterialTheme.colorScheme.error) },
                                                                leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                                                onClick = {
                                                                    menuOpen = false
                                                                    onBlockUser(msg.senderId, msg.senderName, msg.senderTrack)
                                                                },
                                                            )
                                                            DropdownMenuItem(
                                                                text = { Text("إبلاغ عن الرسالة", color = MaterialTheme.colorScheme.error) },
                                                                leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                                                onClick = {
                                                                    menuOpen = false
                                                                    reportingMessage = msg
                                                                },
                                                            )
                                                        }
                                                        if (isMine && !msg.isPoll) {
                                                            DropdownMenuItem(
                                                                text = { Text("تعديل") },
                                                                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                                                onClick = { menuOpen = false; editingMessage = msg },
                                                            )
                                                        }
                                                        if (canManage || isSpaceAdmin) {
                                                            DropdownMenuItem(
                                                                text = { Text(if (msg.pinned) "إلغاء التثبيت" else "تثبيت") },
                                                                leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                                                                onClick = { menuOpen = false; onTogglePin(msg) },
                                                            )
                                                        }
                                                        if (isMine || canManage || isSpaceAdmin) {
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
                                                        Text(msg.replyToName ?: "رسالة", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = onBubbleColor)
                                                        Text(msg.replyToText, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = subtleColor)
                                                    }
                                                }
                                            }

                                            if (msg.attachment.hasContent) {
                                                ForumAttachmentViewer(
                                                    attachment = msg.attachment,
                                                    itemKey = "sp_${msg.id}",
                                                    playingAudioKey = playingAudioKey,
                                                    audioPlayer = audioPlayer,
                                                    onPlayingAudioChanged = { playingAudioKey = it },
                                                    onNotify = onNotify,
                                                    blobRepository = blobRepository,
                                                    autoDownloadMedia = autoDownloadMedia,
                                                )
                                            }

                                            if (msg.isPoll) {
                                                val totalVotes = msg.pollVotes.size
                                                val myVote = msg.pollVotes[currentUserId]?.toInt()
                                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Text(
                                                        "📊 ${msg.pollQuestion.orEmpty().ifBlank { msg.text }}",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = onBubbleColor,
                                                    )
                                                    msg.pollOptions.forEachIndexed { idx, opt ->
                                                        val count = msg.pollVotes.values.count { it.toInt() == idx }
                                                        val pct = if (totalVotes == 0) 0f else count.toFloat() / totalVotes
                                                        val selected = myVote == idx
                                                        Surface(
                                                            onClick = { onVotePoll(msg.id, idx) },
                                                            shape = RoundedCornerShape(10.dp),
                                                            color = if (selected) headerStart.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                                            border = if (selected) BorderStroke(1.dp, headerStart) else null,
                                                            modifier = Modifier.fillMaxWidth(),
                                                        ) {
                                                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                                                    Text(opt, style = MaterialTheme.typography.bodySmall, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = onBubbleColor)
                                                                    Text("${(pct * 100).toInt()}% ($count)", style = MaterialTheme.typography.labelSmall, color = subtleColor)
                                                                }
                                                                LinearProgressIndicator(
                                                                    progress = { pct },
                                                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Text("إجمالي الأصوات: $totalVotes", style = MaterialTheme.typography.labelSmall, color = subtleColor)
                                                }
                                            } else if (msg.text.isNotBlank()) {
                                                Text(text = msg.text, style = MaterialTheme.typography.bodyMedium, color = onBubbleColor)
                                            }

                                            // Emoji reaction picker bar
                                            if (showEmojiRow) {
                                                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    items(SocialConstants.REACTION_EMOJIS) { emoji ->
                                                        Surface(
                                                            onClick = {
                                                                onToggleReaction(msg, emoji)
                                                                showEmojiRow = false
                                                            },
                                                            shape = RoundedCornerShape(999.dp),
                                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                                        ) {
                                                            Text(emoji, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                                        }
                                                    }
                                                }
                                            }

                                            // Active reaction chips
                                            if (msg.reactions.isNotEmpty()) {
                                                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    items(msg.reactions.entries.toList()) { (emoji, uids) ->
                                                        if (uids.isNotEmpty()) {
                                                            val reactedByMe = currentUserId in uids
                                                            Surface(
                                                                onClick = { onToggleReaction(msg, emoji) },
                                                                shape = RoundedCornerShape(999.dp),
                                                                color = if (reactedByMe) headerStart.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                                                border = if (reactedByMe) BorderStroke(1.dp, headerStart) else null,
                                                            ) {
                                                                Text(
                                                                    "$emoji ${uids.size}",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            // Meta footer (time, edited, views, like)
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Text(
                                                    text = (msg.createdAt?.let { formatArabicRelativeTime(it) } ?: "الآن") + if (msg.edited) " • معدّلة" else "",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = subtleColor,
                                                )
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Icon(Icons.Filled.Visibility, contentDescription = "المشاهدات", tint = subtleColor, modifier = Modifier.size(13.dp))
                                                    Text("${msg.viewCount.coerceAtLeast(1L)}", style = MaterialTheme.typography.labelSmall, color = subtleColor)
                                                }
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
                                    if (!isMine && !space.isChannel && !isBot) {
                                        Spacer(Modifier.width(6.dp))
                                        AuthorAvatarCircle(name = msg.senderName, size = 34.dp)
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

            // Composer / Follow / Banned / Suspended / Read-only footer
            when {
                isBanned -> Surface(color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "تم حظرك من هذه المساحة بواسطة الإدارة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(14.dp),
                    )
                }
                !isMember -> Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onJoin,
                        enabled = !space.suspended,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = headerStart),
                        modifier = Modifier.fillMaxWidth().padding(12.dp).height(48.dp),
                    ) {
                        Text(if (space.isChannel) "متابعة القناة" else "الانضمام للجروب", fontWeight = FontWeight.Bold)
                    }
                }
                !canPost -> Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = when {
                            space.suspended -> "هذه المساحة موقوفة مؤقتاً."
                            space.isChannel -> "هذه قناة بث — المشرفون فقط ينشرون، ويمكنك التفاعل والتصويت ومشاركة الرابط."
                            else -> "الإرسال متاح للمشرفين فقط في هذا الجروب حالياً."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
                else -> Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp,
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (space.slowModeSeconds > 0L && slowRemainingSec > 0L && !isSpaceAdmin && !isAppAdmin) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(14.dp), tint = headerStart)
                            Text("الوضع البطيء: انتظر ${slowRemainingSec} ثانية قبل الإرسال.", style = MaterialTheme.typography.labelSmall, color = headerStart)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ForumAttachmentControls(
                            pendingAttachment = pendingAttachment,
                            onAttachmentReady = { pendingAttachment = it },
                            onNotify = onNotify,
                            blobRepository = blobRepository,
                            onOpenSettings = onOpenSettings,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { showPollDialog = true }) {
                            Icon(Icons.Filled.Poll, contentDescription = "إنشاء تصويت", tint = headerStart)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                        val slowBlocked = slowRemainingSec > 0L && !isSpaceAdmin && !isAppAdmin
                        val canSendNow = (draft.isNotBlank() || pendingAttachment?.hasContent == true) && !slowBlocked
                        Surface(
                            onClick = {
                                if (canSendNow) {
                                    val outgoingText = draft
                                    onSend(outgoingText, replyTarget, pendingAttachment)
                                    val trimmed = outgoingText.trim()
                                    if (trimmed.startsWith("/")) {
                                        handleBotCommand(trimmed)
                                    } else if (space.spamBotEnabled) {
                                        SocialConstants.analyzeSpamMessage(trimmed)?.let { warning ->
                                            onSendBotMessage("تحذير من بوت سبام 🤖: $warning\nيرجى الالتزام بقواعد الجروب لتجنب الحظر.")
                                        }
                                    }
                                    draft = ""
                                    replyTarget = null
                                    pendingAttachment = null
                                    if (space.slowModeSeconds > 0L && !isSpaceAdmin && !isAppAdmin) {
                                        slowRemainingSec = space.slowModeSeconds
                                    }
                                }
                            },
                            enabled = canSendNow,
                            shape = CircleShape,
                            color = if (canSendNow) headerStart else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(48.dp).testTag("space_send_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال", tint = if (canSendNow) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            }
                        }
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
                isSpaceAdmin = isSpaceAdmin,
                isAppAdmin = isAppAdmin,
                isMember = isMember,
                onDismiss = { showInfoSheet = false },
                onCopyInvite = {
                    val link = "${SocialConstants.INVITE_DEEP_PREFIX}${space.inviteCode}"
                    clipboard.setText(AnnotatedString(link))
                    onNotify("تم نسخ رابط الدعوة!")
                },
                onShareInvite = onShareInvite,
                onRegenerateInvite = onRegenerateInvite,
                onUpdateSettings = { n, d, un, ao, ie, pub, slow ->
                    onUpdateSettings(n, d, un, ao, ie, pub, slow)
                    showInfoSheet = false
                },
                onPromoteAdmin = onPromoteAdmin,
                onDemoteAdmin = onDemoteAdmin,
                onKickMember = onKickMember,
                onBanMember = onBanMember,
                onUnbanMember = onUnbanMember,
                onMessageMember = { uid, name, track ->
                    showInfoSheet = false
                    onAddFriendOrMessage(uid, name, track)
                },
                onToggleSuspended = { suspended ->
                    onToggleSuspended(suspended)
                    showInfoSheet = false
                },
                onReportSpace = {
                    showInfoSheet = false
                    reportingSpace = true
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

        if (showPollDialog) {
            CreatePollDialog(
                onDismiss = { showPollDialog = false },
                onCreate = { q, opts ->
                    onCreatePoll(q, opts)
                    showPollDialog = false
                },
            )
        }

        editingMessage?.let { target ->
            EditMessageDialog(
                initialText = target.text,
                onDismiss = { editingMessage = null },
                onSave = { updated ->
                    onEditMessage(target.id, updated)
                    editingMessage = null
                },
            )
        }

        if (reportingSpace) {
            SocialReportDialog(
                title = "إبلاغ عن ${space.name}",
                onDismiss = { reportingSpace = false },
                onSubmit = { reason ->
                    onReport("SPACE", space.id, space.id, space.ownerId, space.ownerName, space.name, reason)
                    reportingSpace = false
                },
            )
        }

        if (showSpamBotDialog) {
            SpamBotDialog(
                space = space,
                currentUserId = currentUserId,
                isSpaceAdmin = isSpaceAdmin,
                isAppAdmin = isAppAdmin,
                appeals = appeals,
                onDismiss = { showSpamBotDialog = false },
                onToggleBotEnabled = onToggleSpamBot,
                onRunBotCommand = { cmd -> handleBotCommand(cmd) },
                onSubmitAppeal = onSubmitSpamBotAppeal,
                onResolveAppeal = onResolveSpamBotAppeal,
                onRestoreAllBanned = {
                    onRestoreAllBanned()
                    showSpamBotDialog = false
                },
                onUnbanMember = onUnbanMember,
                onCheckSpamText = SocialConstants::analyzeSpamMessage,
            )
        }

        reportingMessage?.let { msg ->
            SocialReportDialog(
                title = "إبلاغ عن رسالة",
                onDismiss = { reportingMessage = null },
                onSubmit = { reason ->
                    onReport("SPACE_MESSAGE", msg.id, space.id, msg.senderId, msg.senderName, msg.text.take(200), reason)
                    reportingMessage = null
                },
            )
        }
    }
}
