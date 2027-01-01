package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DirectChat
import com.example.data.DirectMessage
import com.example.data.DirectoryUser
import com.example.data.FileBlobRepository
import com.example.data.FriendRequest
import com.example.data.MediaAttachment
import com.example.data.PremiumThemePreset
import com.example.data.SocialConstants
import com.example.data.UiState
import com.example.ui.components.AnimatedSoundStickerBubble
import com.example.ui.components.AuthorAvatarCircle
import com.example.ui.components.EmojiStickerPickerDrawer
import com.example.ui.components.ForumAttachmentControls
import com.example.ui.components.ForumAttachmentViewer
import com.example.ui.components.FullEmojiReactionDialog
import com.example.ui.components.MessageReactionsStrip
import com.example.ui.components.PremiumNameRow
import com.example.ui.components.ReadReceiptTicks
import com.example.ui.components.ReceiptStatus
import com.example.ui.components.chatWallpaperBackground
import com.example.utils.EmojiCatalog
import com.example.utils.SoundSticker
import com.example.utils.SoundStickerCatalog
import com.example.utils.StickerAnimType
import com.example.utils.StickerSoundPlayer
import com.example.utils.VoiceNotePlayer
import java.text.BreakIterator
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val DmHeaderStart = Color(0xFF0F766E)
private val DmHeaderMid = Color(0xFF0D9488)
private val DmHeaderEnd = Color(0xFF0284C7)
private val DmSentStart = Color(0xFF0F766E)
private val DmSentEnd = Color(0xFF0284C7)

private fun dropLastGrapheme(text: String): String {
    if (text.isEmpty()) return ""
    val bi = BreakIterator.getCharacterInstance()
    bi.setText(text)
    val end = bi.last()
    val prev = bi.previous()
    return if (prev != BreakIterator.DONE && prev >= 0) text.substring(0, prev) else text.dropLast(1)
}

private fun formatDmTime(epochMs: Long): String {
    if (epochMs <= 0L) return "الآن"
    val fmt = SimpleDateFormat("hh:mm a", Locale("ar"))
    return fmt.format(Date(epochMs))
}

private fun dayBucketKey(epochMs: Long): String {
    if (epochMs <= 0L) return "today"
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return fmt.format(Date(epochMs))
}

private fun formatDaySeparator(epochMs: Long): String {
    if (epochMs <= 0L) return "اليوم"
    val today = Calendar.getInstance()
    val msg = Calendar.getInstance().apply { timeInMillis = epochMs }
    return when {
        today.get(Calendar.YEAR) == msg.get(Calendar.YEAR) &&
            today.get(Calendar.DAY_OF_YEAR) == msg.get(Calendar.DAY_OF_YEAR) -> "اليوم"
        today.get(Calendar.YEAR) == msg.get(Calendar.YEAR) &&
            today.get(Calendar.DAY_OF_YEAR) - 1 == msg.get(Calendar.DAY_OF_YEAR) -> "أمس"
        else -> SimpleDateFormat("d MMMM yyyy", Locale("ar")).format(Date(epochMs))
    }
}

@OptIn(ExperimentalFoundationApi::class)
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
    onSendSticker: (sticker: SoundSticker, replyTo: DirectMessage?) -> Unit = { _, _ -> },
    onToggleReaction: (msgId: String, emoji: String) -> Unit = { _, _ -> },
    onMarkRead: (readAtMs: Long) -> Unit = {},
    onEdit: (msgId: String, newText: String) -> Unit,
    onDelete: (msgId: String) -> Unit,
    onBlockToggle: (block: Boolean, uid: String, name: String, track: String) -> Unit,
    onReportUser: (uid: String, name: String, reason: String) -> Unit,
    onNotify: (String) -> Unit,
    otherDirectoryUser: DirectoryUser? = null,
    friendRequest: FriendRequest? = null,
    onSendFriendRequest: (uid: String, name: String, track: String) -> Unit = { _, _, _ -> },
    onRespondFriendRequest: (requestId: String, accept: Boolean) -> Unit = { _, _ -> },
    onOpenInviteCode: (String) -> Unit = {},
) {
    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val context = LocalContext.current
        val clipboard = LocalClipboardManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        val audioPlayer = remember(context) { VoiceNotePlayer(context) }
        var playingAudioKey by remember { mutableStateOf<String?>(null) }
        DisposableEffect(Unit) { onDispose { audioPlayer.stop { playingAudioKey = null } } }

        val otherUid = chat.otherUserId(currentUserId)
        val otherName = otherDirectoryUser?.displayName?.ifBlank { chat.otherName(currentUserId) } ?: chat.otherName(currentUserId)
        val otherTrack = otherDirectoryUser?.studentTrack?.ifBlank { chat.otherTrack(currentUserId) } ?: chat.otherTrack(currentUserId)
        val isFriend = friendRequest?.isAccepted == true
        val isIncomingPending = friendRequest?.isPending == true && friendRequest.toUserId == currentUserId
        val isOutgoingPending = friendRequest?.isPending == true && friendRequest.fromUserId == currentUserId
        val isPrivacyLocked = !isAppAdmin && !isOtherBlocked && otherDirectoryUser?.allowDirectMessages == false && !isFriend

        var draft by remember { mutableStateOf("") }
        var pendingAttachment by remember { mutableStateOf<MediaAttachment?>(null) }
        var replyTarget by remember { mutableStateOf<DirectMessage?>(null) }
        var headerMenuOpen by remember { mutableStateOf(false) }
        var editingMessage by remember { mutableStateOf<DirectMessage?>(null) }
        var pendingDeleteMsg by remember { mutableStateOf<DirectMessage?>(null) }
        var actionSheetMsg by remember { mutableStateOf<DirectMessage?>(null) }
        var reactionPickerMsg by remember { mutableStateOf<DirectMessage?>(null) }
        var showReportUser by remember { mutableStateOf(false) }

        // Drawer state: null = closed, 0 = 5000+ Emoji, 1 = Sound Stickers
        var drawerTab by remember { mutableStateOf<Int?>(null) }
        var autoSoundEnabled by remember { mutableStateOf(true) }

        // Track sticker playback nonces and which incoming stickers already auto-played
        val stickerPlayNonces = remember { mutableStateMapOf<String, Int>() }
        var initialHistoryCaptured by remember(chat.id) { mutableStateOf(false) }
        val autoPlayedStickerIds = remember(chat.id) { mutableSetOf<String>() }

        BackHandler {
            if (drawerTab != null) drawerTab = null else onBack()
        }

        val messages = (messagesState as? UiState.Success)?.data.orEmpty()
        val listState = rememberLazyListState()
        val lastOutgoingId = remember(messages, currentUserId) {
            messages.lastOrNull { it.senderId == currentUserId }?.id
        }

        // Scroll to latest + auto-play newly received stickers + mark incoming messages as READ
        LaunchedEffect(messagesState) {
            if (messagesState !is UiState.Success) return@LaunchedEffect
            val list = messagesState.data
            if (list.isNotEmpty()) {
                listState.animateScrollToItem(list.lastIndex)
            }
            if (!initialHistoryCaptured) {
                // Record existing stickers so opening a chat doesn't blast old audio
                list.forEach { m ->
                    if (m.isSticker) autoPlayedStickerIds.add(m.id)
                }
                initialHistoryCaptured = true
            } else {
                // Auto-play newly arrived incoming stickers live!
                list.forEach { m ->
                    if (m.isSticker && m.id !in autoPlayedStickerIds) {
                        autoPlayedStickerIds.add(m.id)
                        stickerPlayNonces[m.id] = (stickerPlayNonces[m.id] ?: 0) + 1
                        if (autoSoundEnabled) {
                            StickerSoundPlayer.play(m.stickerSoundId.orEmpty())
                        }
                    }
                }
            }
            // Mark chat as READ up to the latest incoming message timestamp
            val latestIncomingMs = list
                .filter { it.senderId != currentUserId }
                .maxOfOrNull { it.createdAtMs } ?: 0L
            val myLastRead = chat.lastReadBy[currentUserId] ?: 0L
            if (latestIncomingMs > 0L && latestIncomingMs > myLastRead) {
                onMarkRead(maxOf(latestIncomingMs, System.currentTimeMillis()))
            }
        }

        // Also update receipt when chat opens with unread message timestamp
        LaunchedEffect(chat.id) {
            val now = System.currentTimeMillis()
            val lastSender = chat.lastMessageSenderId
            val lastTime = chat.lastMessageAt?.toDate()?.time ?: 0L
            val myLastRead = chat.lastReadBy[currentUserId] ?: 0L
            if (lastSender.isNotBlank() && lastSender != currentUserId && lastTime > myLastRead) {
                onMarkRead(maxOf(lastTime, now))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding(),
        ) {
            // Sleek Gradient Header with Auto-Sound Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(DmHeaderStart, DmHeaderMid, DmHeaderEnd)))
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("dm_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f))
                        .padding(2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AuthorAvatarCircle(name = otherName, size = 40.dp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    PremiumNameRow(
                        name = otherName,
                        isOwner = otherDirectoryUser?.isOwnerAccount == true,
                        isVerified = otherDirectoryUser?.isVerifiedActive() == true,
                        statusEmoji = otherDirectoryUser?.effectiveStatusEmoji.orEmpty(),
                        textColor = Color.White,
                        badgeSize = 15.dp,
                    )
                    Text(
                        text = buildString {
                            when {
                                isOtherBlocked -> append("محظور")
                                isPrivacyLocked -> append("حساب خاص 🔒")
                                isFriend -> append("صديق ✓")
                                else -> append("محادثة خاصة")
                            }
                            if (!otherDirectoryUser?.username.isNullOrBlank()) {
                                append(" • @${otherDirectoryUser?.username}")
                            } else {
                                append(" • $otherTrack")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = {
                        autoSoundEnabled = !autoSoundEnabled
                        onNotify(
                            if (autoSoundEnabled) "تم تشغيل صوت الملصقات التلقائي 🔊"
                            else "تم كتم صوت الملصقات التلقائي 🔇",
                        )
                    },
                    modifier = Modifier.testTag("dm_toggle_sound_button"),
                ) {
                    Icon(
                        imageVector = if (autoSoundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = if (autoSoundEnabled) "كتم صوت الملصقات" else "تشغيل صوت الملصقات",
                        tint = if (autoSoundEnabled) Color.White else Color.White.copy(alpha = 0.55f),
                    )
                }
                Box {
                    IconButton(onClick = { headerMenuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "خيارات المحادثة", tint = Color.White)
                    }
                    DropdownMenu(expanded = headerMenuOpen, onDismissRequest = { headerMenuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("لوحة الإيموجي (+5000)") },
                            leadingIcon = { Icon(Icons.Filled.EmojiEmotions, contentDescription = null) },
                            onClick = {
                                headerMenuOpen = false
                                keyboard?.hide()
                                drawerTab = 0
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("ملصقات بصوت 🔊") },
                            leadingIcon = { Icon(Icons.Filled.GraphicEq, contentDescription = null) },
                            onClick = {
                                headerMenuOpen = false
                                keyboard?.hide()
                                drawerTab = 1
                            },
                        )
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

            // Messages Stream
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .chatWallpaperBackground(),
            ) {
                when (messagesState) {
                    is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    is UiState.Error -> Text(
                        messagesState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    )
                    is UiState.Success -> if (messages.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            shadowElevation = 4.dp,
                            modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text("👋", fontSize = 44.sp)
                                Text(
                                    "ابدأ المحادثة مع $otherName",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                )
                                Text(
                                    "ابعت إيموجي من +5000 إيموجي أو ملصق بصوت تلقائي 🔊",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (!isOtherBlocked && !isPrivacyLocked) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SoundStickerCatalog.ALL_STICKERS.take(3).forEach { starter ->
                                            Surface(
                                                onClick = {
                                                    if (autoSoundEnabled) StickerSoundPlayer.play(starter.soundId)
                                                    onSendSticker(starter, replyTarget)
                                                },
                                                shape = RoundedCornerShape(16.dp),
                                                color = Color.Transparent,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .background(
                                                            Brush.linearGradient(
                                                                listOf(Color(starter.colorStartHex), Color(starter.colorEndHex)),
                                                            ),
                                                        )
                                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                                ) {
                                                    Text(starter.emoji, fontSize = 26.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            itemsIndexed(messages, key = { _, m -> m.id }) { index, msg ->
                                val isMine = msg.senderId == currentUserId
                                val prevDay = if (index > 0) dayBucketKey(messages[index - 1].createdAtMs) else ""
                                val curDay = dayBucketKey(msg.createdAtMs)
                                val showDayDivider = index == 0 || curDay != prevDay

                                val receiptStatus = when {
                                    !isMine -> ReceiptStatus.SENT
                                    chat.isMessageSeenByOther(currentUserId, msg.createdAtMs) -> ReceiptStatus.SEEN
                                    chat.isMessageDeliveredToOther(currentUserId, msg.createdAtMs) -> ReceiptStatus.DELIVERED
                                    else -> ReceiptStatus.SENT
                                }

                                Column(modifier = Modifier.fillMaxWidth()) {
                                    if (showDayDivider) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(20.dp),
                                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                                shadowElevation = 1.dp,
                                            ) {
                                                Text(
                                                    text = formatDaySeparator(msg.createdAtMs),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = if (isMine) Arrangement.Start else Arrangement.End,
                                    ) {
                                        Column(
                                            horizontalAlignment = if (isMine) Alignment.Start else Alignment.End,
                                            modifier = Modifier.widthIn(max = 316.dp),
                                        ) {
                                            if (msg.isSticker) {
                                                // Animated Sound Sticker Message Bubble!
                                                val sId = msg.stickerSoundId.orEmpty().ifBlank { "sparkle" }
                                                val animType = StickerAnimType.fromKey(msg.stickerAnim)
                                                val nonce = stickerPlayNonces[msg.id] ?: 0
                                                Box(
                                                    modifier = Modifier.combinedClickable(
                                                        onClick = {
                                                            stickerPlayNonces[msg.id] = nonce + 1
                                                            StickerSoundPlayer.play(sId, minCooldownMs = 80L)
                                                        },
                                                        onLongClick = { actionSheetMsg = msg },
                                                    ),
                                                ) {
                                                    AnimatedSoundStickerBubble(
                                                        emoji = msg.stickerEmoji.orEmpty(),
                                                        label = msg.stickerLabel.orEmpty(),
                                                        soundId = sId,
                                                        colorStartHex = msg.stickerColorStart,
                                                        colorEndHex = msg.stickerColorEnd,
                                                        animType = animType,
                                                        playNonce = nonce,
                                                        onReplay = {
                                                            stickerPlayNonces[msg.id] = nonce + 1
                                                            StickerSoundPlayer.play(sId, minCooldownMs = 80L)
                                                        },
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Text(
                                                        text = formatDmTime(msg.createdAtMs),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontSize = 10.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                    if (isMine) {
                                                        ReadReceiptTicks(
                                                            status = receiptStatus,
                                                            onDarkBackground = false,
                                                            size = 14.dp,
                                                        )
                                                    }
                                                }
                                            } else {
                                                val dmVerified = msg.senderVerified || msg.senderEmoji.isNotBlank()
                                                val dmAccent = if (msg.senderTheme.isNotBlank()) {
                                                    Color(PremiumThemePreset.fromKey(msg.senderTheme).accentHex)
                                                } else Color(0xFFFDE047)
                                                val bubbleShape = RoundedCornerShape(
                                                    topStart = 20.dp,
                                                    topEnd = 20.dp,
                                                    bottomStart = if (isMine) 6.dp else 20.dp,
                                                    bottomEnd = if (isMine) 20.dp else 6.dp,
                                                )
                                                Surface(
                                                    shape = bubbleShape,
                                                    color = Color.Transparent,
                                                    shadowElevation = if (isMine) 2.5.dp else 1.5.dp,
                                                    border = when {
                                                        dmVerified -> BorderStroke(1.5.dp, dmAccent.copy(alpha = 0.85f))
                                                        !isMine -> BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                                                        else -> null
                                                    },
                                                    modifier = Modifier.combinedClickable(
                                                        onClick = { actionSheetMsg = msg },
                                                        onLongClick = { actionSheetMsg = msg },
                                                    ),
                                                ) {
                                                    Box(
                                                        modifier = Modifier.background(
                                                            if (isMine) Brush.linearGradient(listOf(DmSentStart, DmSentEnd))
                                                            else Brush.linearGradient(
                                                                listOf(
                                                                    MaterialTheme.colorScheme.surface,
                                                                    MaterialTheme.colorScheme.surface,
                                                                ),
                                                            ),
                                                        ),
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                                        ) {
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
                                                                    shape = RoundedCornerShape(10.dp),
                                                                    color = if (isMine) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                                                ) {
                                                                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                                                        Box(
                                                                            modifier = Modifier
                                                                                .width(3.dp)
                                                                                .height(28.dp)
                                                                                .clip(RoundedCornerShape(2.dp))
                                                                                .background(if (isMine) Color(0xFF7DD3FC) else DmHeaderMid),
                                                                        )
                                                                        Spacer(Modifier.width(6.dp))
                                                                        Column {
                                                                            Text(
                                                                                msg.replyToName ?: "رسالة",
                                                                                style = MaterialTheme.typography.labelSmall,
                                                                                fontWeight = FontWeight.Bold,
                                                                                color = if (isMine) Color(0xFFE0F2FE) else DmHeaderStart,
                                                                            )
                                                                            Text(
                                                                                msg.replyToText,
                                                                                style = MaterialTheme.typography.bodySmall,
                                                                                color = if (isMine) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                                                maxLines = 1,
                                                                                overflow = TextOverflow.Ellipsis,
                                                                            )
                                                                        }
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
                                                                    fontSize = if (msg.text.length <= 6 && !msg.text.any { it.isLetterOrDigit() }) 28.sp else 15.sp,
                                                                )
                                                                val embeddedInviteCode = remember(msg.text) {
                                                                    SocialConstants.findInviteCodeInText(msg.text)
                                                                }
                                                                if (!embeddedInviteCode.isNullOrBlank()) {
                                                                    Surface(
                                                                        onClick = { onOpenInviteCode(embeddedInviteCode) },
                                                                        shape = RoundedCornerShape(12.dp),
                                                                        color = if (isMine) Color.White.copy(alpha = 0.22f) else DmHeaderStart.copy(alpha = 0.14f),
                                                                        border = BorderStroke(
                                                                            1.dp,
                                                                            if (isMine) Color.White.copy(alpha = 0.65f) else DmHeaderStart.copy(alpha = 0.45f),
                                                                        ),
                                                                        modifier = Modifier
                                                                            .padding(top = 4.dp)
                                                                            .testTag("dm_invite_chip_$embeddedInviteCode"),
                                                                    ) {
                                                                        Row(
                                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                                            verticalAlignment = Alignment.CenterVertically,
                                                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                                        ) {
                                                                            Icon(
                                                                                Icons.Filled.Groups,
                                                                                contentDescription = null,
                                                                                tint = if (isMine) Color.White else DmHeaderStart,
                                                                                modifier = Modifier.size(16.dp),
                                                                            )
                                                                            Text(
                                                                                text = "انضمام للجروب / القناة ($embeddedInviteCode)",
                                                                                style = MaterialTheme.typography.labelMedium,
                                                                                fontWeight = FontWeight.Bold,
                                                                                color = if (isMine) Color.White else DmHeaderStart,
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                                modifier = Modifier.align(Alignment.End),
                                                            ) {
                                                                Text(
                                                                    text = formatDmTime(msg.createdAtMs) + if (msg.edited) " • معدّلة" else "",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    fontSize = 10.sp,
                                                                    color = if (isMine) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                                )
                                                                if (isMine) {
                                                                    ReadReceiptTicks(
                                                                        status = receiptStatus,
                                                                        onDarkBackground = true,
                                                                        size = 15.dp,
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            // Interactive Reactions Pills Strip
                                            if (msg.reactions.isNotEmpty()) {
                                                MessageReactionsStrip(
                                                    reactions = msg.reactions,
                                                    currentUserId = currentUserId,
                                                    isMineBubble = isMine,
                                                    onToggleReaction = { emoji -> onToggleReaction(msg.id, emoji) },
                                                    modifier = Modifier.padding(top = 3.dp, start = 4.dp, end = 4.dp),
                                                )
                                            }

                                            // Detailed receipt caption under the latest outgoing message
                                            if (isMine && msg.id == lastOutgoingId) {
                                                val statusText = when (receiptStatus) {
                                                    ReceiptStatus.SEEN -> "تمت المشاهدة • ${formatDmTime(chat.otherReadAtMs(currentUserId))}"
                                                    ReceiptStatus.DELIVERED -> "تم الاستلام"
                                                    ReceiptStatus.SENT -> "تم الإرسال"
                                                }
                                                Text(
                                                    text = statusText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 10.sp,
                                                    color = if (receiptStatus == ReceiptStatus.SEEN) Color(0xFF0284C7) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = if (receiptStatus == ReceiptStatus.SEEN) FontWeight.Bold else FontWeight.Normal,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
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

            // Reply bar
            AnimatedVisibility(visible = replyTarget != null) {
                replyTarget?.let { target ->
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(DmHeaderMid),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "رد على ${target.senderName.ifBlank { myName }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = DmHeaderStart,
                                )
                                Text(
                                    target.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { replyTarget = null }) {
                                Icon(Icons.Filled.Close, contentDescription = "إلغاء الرد")
                            }
                        }
                    }
                }
            }

            // Composer or Blocked / Privacy Lock Banner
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
            } else if (isPrivacyLocked) {
                Surface(
                    color = Color(0xFFD97706).copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth().testTag("dm_privacy_locked_banner"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(18.dp))
                            Text(
                                text = "حساب $otherName خاص — لا يستقبل رسائل إلا من الأصدقاء.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF92400E),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        when {
                            isIncomingPending -> Button(
                                onClick = { friendRequest?.id?.let { onRespondFriendRequest(it, true) } },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Text("قبول طلب الصداقة وفتح المحادثة", fontWeight = FontWeight.Bold)
                            }
                            isOutgoingPending -> Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    "تم إرسال طلب الصداقة — ستتمكن من المراسلة فور قبوله.",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                            else -> Button(
                                onClick = { onSendFriendRequest(otherUid, otherName, otherTrack) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dm_send_friend_request_button"),
                            ) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("إرسال طلب صداقة للمراسلة", fontWeight = FontWeight.Bold)
                            }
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
                            .padding(horizontal = 8.dp, vertical = 6.dp),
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
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            IconButton(
                                onClick = {
                                    if (drawerTab == 0) {
                                        drawerTab = null
                                    } else {
                                        keyboard?.hide()
                                        drawerTab = 0
                                    }
                                },
                                modifier = Modifier.testTag("dm_open_emoji_button"),
                            ) {
                                Icon(
                                    Icons.Filled.EmojiEmotions,
                                    contentDescription = "إيموجي (+5000)",
                                    tint = if (drawerTab == 0) DmHeaderStart else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (drawerTab == 1) {
                                        drawerTab = null
                                    } else {
                                        keyboard?.hide()
                                        drawerTab = 1
                                    }
                                },
                                modifier = Modifier.testTag("dm_open_stickers_button"),
                            ) {
                                Icon(
                                    Icons.Filled.GraphicEq,
                                    contentDescription = "ملصقات بصوت",
                                    tint = if (drawerTab == 1) Color(0xFF7C3AED) else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            OutlinedTextField(
                                value = draft,
                                onValueChange = { if (it.length <= 1200) draft = it },
                                placeholder = { Text("اكتب رسالة...", style = MaterialTheme.typography.bodyMedium) },
                                shape = RoundedCornerShape(26.dp),
                                maxLines = 4,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DmHeaderMid,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                                ),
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
                                color = Color.Transparent,
                                modifier = Modifier.size(48.dp).testTag("dm_send_button"),
                            ) {
                                Box(
                                    modifier = Modifier.background(
                                        if (canSendNow) Brush.linearGradient(listOf(DmSentStart, DmSentEnd))
                                        else Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.surfaceVariant,
                                                MaterialTheme.colorScheme.surfaceVariant,
                                            ),
                                        ),
                                    ),
                                    contentAlignment = Alignment.Center,
                                ) {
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

                // Animated Emoji (5000+) & Sound Stickers Drawer
                AnimatedVisibility(
                    visible = drawerTab != null,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    EmojiStickerPickerDrawer(
                        initialTab = drawerTab ?: 0,
                        autoSoundEnabled = autoSoundEnabled,
                        onEmojiSelected = { emoji ->
                            if (draft.length + emoji.length <= 1200) {
                                draft += emoji
                            }
                        },
                        onBackspace = { draft = dropLastGrapheme(draft) },
                        onStickerSelected = { sticker ->
                            if (autoSoundEnabled) {
                                StickerSoundPlayer.play(sticker.soundId, minCooldownMs = 80L)
                            }
                            onSendSticker(sticker, replyTarget)
                            replyTarget = null
                            drawerTab = null
                        },
                        onClose = { drawerTab = null },
                    )
                }
            }
        }

        // Message Action & Quick Reactions Sheet
        actionSheetMsg?.let { msg ->
            val isMine = msg.senderId == currentUserId
            val receiptStatus = when {
                !isMine -> null
                chat.isMessageSeenByOther(currentUserId, msg.createdAtMs) -> ReceiptStatus.SEEN
                chat.isMessageDeliveredToOther(currentUserId, msg.createdAtMs) -> ReceiptStatus.DELIVERED
                else -> ReceiptStatus.SENT
            }
            Dialog(onDismissRequest = { actionSheetMsg = null }) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 12.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Quick Reaction Strip + '+' Full 5000+ Emoji Button
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            items(EmojiCatalog.QUICK_REACTIONS, key = { it }) { emoji ->
                                val active = currentUserId in (msg.reactions[emoji].orEmpty())
                                Surface(
                                    onClick = {
                                        onToggleReaction(msg.id, emoji)
                                        actionSheetMsg = null
                                    },
                                    shape = CircleShape,
                                    color = if (active) Color(0xFF0284C7).copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.minimumInteractiveComponentSize().size(42.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(emoji, fontSize = 21.sp)
                                    }
                                }
                            }
                            item(key = "more_reactions") {
                                Surface(
                                    onClick = {
                                        reactionPickerMsg = msg
                                        actionSheetMsg = null
                                    },
                                    shape = CircleShape,
                                    color = DmHeaderMid.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, DmHeaderMid),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(42.dp)
                                        .testTag("dm_more_reactions_button"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.Add, contentDescription = "اختر من +5000 إيموجي", tint = DmHeaderStart)
                                    }
                                }
                            }
                        }

                        // Receipt info banner for outgoing messages
                        if (receiptStatus != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (receiptStatus == ReceiptStatus.SEEN) Color(0xFF0284C7).copy(alpha = 0.1f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    ReadReceiptTicks(status = receiptStatus, onDarkBackground = false, size = 18.dp)
                                    Text(
                                        text = when (receiptStatus) {
                                            ReceiptStatus.SEEN -> "تمت المشاهدة الساعة ${formatDmTime(chat.otherReadAtMs(currentUserId))}"
                                            ReceiptStatus.DELIVERED -> "تم الاستلام على جهاز $otherName"
                                            ReceiptStatus.SENT -> "تم الإرسال • ${formatDmTime(msg.createdAtMs)}"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (receiptStatus == ReceiptStatus.SEEN) Color(0xFF0284C7) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        if (!isOtherBlocked && !isPrivacyLocked) {
                            ActionSheetRow(Icons.AutoMirrored.Filled.Reply, "رد على الرسالة") {
                                replyTarget = msg
                                actionSheetMsg = null
                            }
                        }
                        if (msg.isSticker) {
                            ActionSheetRow(Icons.AutoMirrored.Filled.VolumeUp, "إعادة تشغيل صوت الملصق") {
                                stickerPlayNonces[msg.id] = (stickerPlayNonces[msg.id] ?: 0) + 1
                                StickerSoundPlayer.play(msg.stickerSoundId.orEmpty(), minCooldownMs = 80L)
                                actionSheetMsg = null
                            }
                        }
                        ActionSheetRow(Icons.Filled.ContentCopy, "نسخ النص") {
                            clipboard.setText(AnnotatedString(msg.text))
                            onNotify("تم نسخ الرسالة")
                            actionSheetMsg = null
                        }
                        ActionSheetRow(Icons.Filled.Share, "مشاركة") {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, msg.text)
                            }
                            context.startActivity(Intent.createChooser(intent, "مشاركة الرسالة"))
                            actionSheetMsg = null
                        }
                        if (isMine && !msg.isSticker) {
                            ActionSheetRow(Icons.Filled.Edit, "تعديل الرسالة") {
                                editingMessage = msg
                                actionSheetMsg = null
                            }
                        }
                        if (isMine || isAppAdmin) {
                            ActionSheetRow(
                                icon = Icons.Filled.DeleteOutline,
                                label = "حذف الرسالة",
                                tint = MaterialTheme.colorScheme.error,
                            ) {
                                pendingDeleteMsg = msg
                                actionSheetMsg = null
                            }
                        }
                    }
                }
            }
        }

        // Full 5,000+ Emoji Reaction Picker Dialog
        reactionPickerMsg?.let { target ->
            FullEmojiReactionDialog(
                onSelectEmoji = { emoji -> onToggleReaction(target.id, emoji) },
                onDismiss = { reactionPickerMsg = null },
            )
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

        pendingDeleteMsg?.let { target ->
            AlertDialog(
                onDismissRequest = { pendingDeleteMsg = null },
                title = { Text("حذف الرسالة؟", fontWeight = FontWeight.Bold) },
                text = { Text("سيتم حذف هذه الرسالة نهائياً من المحادثة.") },
                confirmButton = {
                    Button(
                        onClick = {
                            onDelete(target.id)
                            pendingDeleteMsg = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("dm_confirm_delete_message_button"),
                    ) { Text("حذف نهائياً") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteMsg = null }) { Text("إلغاء") }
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
private fun ActionSheetRow(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tint)
    }
}
