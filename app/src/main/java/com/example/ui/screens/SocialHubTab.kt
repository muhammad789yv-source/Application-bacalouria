package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BaccalaureateDefaults
import com.example.data.DirectChat
import com.example.data.DirectMessage
import com.example.data.DirectoryUser
import com.example.data.FriendCodeRecord
import com.example.data.FriendRequest
import com.example.data.SocialConstants
import com.example.data.SocialSpace
import com.example.data.SpaceInvite
import com.example.data.SpaceMessage
import com.example.data.UiState
import com.example.data.UserRole
import com.example.ui.components.AuthorAvatarCircle
import com.example.ui.components.formatArabicRelativeTime

private val WhatsAppEmerald = Color(0xFF0F766E)
private val WhatsAppTeal = Color(0xFF0D9488)
private val ChannelViolet = Color(0xFF6366F1)

@Composable
fun SocialHubTab(
    currentUserId: String,
    myName: String,
    myTrack: String,
    myRole: UserRole,
    isAdmin: Boolean,
    myDirectory: DirectoryUser?,
    directoryState: UiState<List<DirectoryUser>>,
    friendRequestsState: UiState<List<FriendRequest>>,
    directChatsState: UiState<List<DirectChat>>,
    mySpacesState: UiState<List<SocialSpace>>,
    publicChannelsState: UiState<List<SocialSpace>>,
    activeDirectChat: DirectChat?,
    activeDirectMessagesState: UiState<List<DirectMessage>>,
    activeSpaceId: String?,
    activeSpaceMessagesState: UiState<List<SpaceMessage>>,
    inviteLookupState: UiState<SpaceInvite>?,
    friendLookupState: UiState<FriendCodeRecord>?,
    initialJoinCode: String? = null,
    onConsumeInitialJoinCode: () -> Unit = {},
    onOpenDirectChat: (DirectChat?) -> Unit,
    onStartDirectChat: (otherUid: String, otherName: String, otherTrack: String) -> Unit,
    onSendDirectMessage: (chat: DirectChat, text: String, replyTo: DirectMessage?) -> Unit,
    onDeleteDirectMessage: (chatId: String, msgId: String) -> Unit,
    onOpenSpace: (String?) -> Unit,
    onCreateSpace: (kind: String, name: String, desc: String, subject: String, publicSpace: Boolean, onlyAdminsPost: Boolean) -> Unit,
    onLookupInvite: (String) -> Unit,
    onClearInviteLookup: () -> Unit,
    onJoinByInvite: (String) -> Unit,
    onJoinPublicSpace: (SocialSpace) -> Unit,
    onLeaveSpace: (SocialSpace) -> Unit,
    onUpdateSpaceSettings: (SocialSpace, name: String, desc: String, onlyAdminsPost: Boolean, inviteEnabled: Boolean, publicSpace: Boolean) -> Unit,
    onRegenerateInvite: (SocialSpace) -> Unit,
    onDeleteSpace: (SocialSpace) -> Unit,
    onSendSpaceMessage: (SocialSpace, text: String, replyTo: SpaceMessage?) -> Unit,
    onToggleSpaceLike: (spaceId: String, SpaceMessage) -> Unit,
    onToggleSpacePin: (spaceId: String, SpaceMessage) -> Unit,
    onDeleteSpaceMessage: (spaceId: String, msgId: String) -> Unit,
    onLookupFriendCode: (String) -> Unit,
    onClearFriendLookup: () -> Unit,
    onSendFriendRequest: (toUid: String, toName: String, toTrack: String) -> Unit,
    onRespondFriendRequest: (requestId: String, accept: Boolean) -> Unit,
    onRemoveFriendship: (requestId: String) -> Unit,
    onRetryAll: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var subFilter by remember { mutableIntStateOf(0) } // 0=الكل, 1=خاصة, 2=جروبات, 3=قنوات, 4=الأصدقاء
    var showCreateDialog by remember { mutableStateOf(false) }
    var createInitialKind by remember { mutableStateOf(SocialConstants.KIND_GROUP) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var joinInput by remember { mutableStateOf("") }
    var showAddFriendDialog by remember { mutableStateOf(false) }
    var friendCodeInput by remember { mutableStateOf("") }
    var directorySearch by remember { mutableStateOf("") }

    LaunchedEffect(initialJoinCode) {
        if (!initialJoinCode.isNullOrBlank()) {
            joinInput = initialJoinCode
            showJoinDialog = true
            onLookupInvite(initialJoinCode)
            onConsumeInitialJoinCode()
        }
    }

    val requests = (friendRequestsState as? UiState.Success)?.data.orEmpty()
    val incomingPending = remember(requests, currentUserId) {
        requests.filter { it.isPending && it.toUserId == currentUserId }
    }
    val outgoingPending = remember(requests, currentUserId) {
        requests.filter { it.isPending && it.fromUserId == currentUserId }
    }
    val acceptedFriends = remember(requests) { requests.filter { it.isAccepted } }
    val friendUidSet = remember(acceptedFriends, currentUserId) {
        acceptedFriends.map { it.otherUserId(currentUserId) }.toSet()
    }
    val pendingUidSet = remember(requests, currentUserId) {
        requests.filter { it.isPending }.map { it.otherUserId(currentUserId) }.toSet()
    }

    val directChats = (directChatsState as? UiState.Success)?.data.orEmpty()
    val mySpaces = (mySpacesState as? UiState.Success)?.data.orEmpty()
    val myGroups = remember(mySpaces) { mySpaces.filter { it.isGroup } }
    val myChannels = remember(mySpaces) { mySpaces.filter { it.isChannel } }
    val publicSpaces = (publicChannelsState as? UiState.Success)?.data.orEmpty()
    val discoverSpaces = remember(publicSpaces, mySpaces) {
        val joinedIds = mySpaces.map { it.id }.toSet()
        publicSpaces.filter { it.id !in joinedIds }
    }
    val directoryUsers = (directoryState as? UiState.Success)?.data.orEmpty()

    val myFriendCode = myDirectory?.friendCode?.ifBlank {
        SocialConstants.generateFriendCode(currentUserId)
    } ?: SocialConstants.generateFriendCode(currentUserId)

    val activeSpace = remember(activeSpaceId, mySpaces, publicSpaces) {
        if (activeSpaceId.isNullOrBlank()) null
        else mySpaces.firstOrNull { it.id == activeSpaceId } ?: publicSpaces.firstOrNull { it.id == activeSpaceId }
    }

    fun shareText(text: String, chooserTitle: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        }.onFailure {
            onNotify("تعذر فتح نافذة المشاركة.")
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // WhatsApp-style quick actions bar
            item(key = "social_quick_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SocialQuickActionPill(
                        label = "جروب / قناة",
                        icon = Icons.Filled.GroupAdd,
                        color = WhatsAppEmerald,
                        modifier = Modifier.weight(1f).testTag("social_create_space_btn"),
                        onClick = {
                            createInitialKind = SocialConstants.KIND_GROUP
                            showCreateDialog = true
                        },
                    )
                    SocialQuickActionPill(
                        label = "انضمام برابط",
                        icon = Icons.Filled.Link,
                        color = ChannelViolet,
                        modifier = Modifier.weight(1f).testTag("social_join_invite_btn"),
                        onClick = {
                            onClearInviteLookup()
                            showJoinDialog = true
                        },
                    )
                    SocialQuickActionPill(
                        label = "إضافة صديق",
                        icon = Icons.Filled.PersonAdd,
                        color = Color(0xFF0284C7),
                        modifier = Modifier.weight(1f).testTag("social_add_friend_btn"),
                        onClick = {
                            onClearFriendLookup()
                            showAddFriendDialog = true
                        },
                    )
                }
            }

            // My Friend Code card (compact, shareable)
            item(key = "my_friend_code_card") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = WhatsAppEmerald.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, WhatsAppEmerald.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(WhatsAppEmerald.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.QrCode2, contentDescription = null, tint = WhatsAppEmerald, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "كود صداقتك الخاص",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = myFriendCode,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = WhatsAppEmerald,
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(myFriendCode))
                                onNotify("تم نسخ كود الصداقة: $myFriendCode")
                            },
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ كود الصداقة", tint = WhatsAppEmerald, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { shareText(SocialConstants.friendShareText(myName, myFriendCode), "مشاركة كود الصداقة") },
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "مشاركة كود الصداقة", tint = WhatsAppEmerald, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Sub-filter chips
            item(key = "social_sub_filters") {
                val filters = listOf(
                    Triple(0, "الكل", directChats.size + mySpaces.size),
                    Triple(1, "خاصة", directChats.size),
                    Triple(2, "جروبات", myGroups.size),
                    Triple(3, "قنوات", myChannels.size),
                    Triple(4, "الأصدقاء", acceptedFriends.size + incomingPending.size),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filters) { (idx, title, count) ->
                        FilterChip(
                            selected = subFilter == idx,
                            onClick = { subFilter = idx },
                            label = {
                                Text(
                                    text = if (count > 0) "$title ($count)" else title,
                                    fontWeight = if (subFilter == idx) FontWeight.Bold else FontWeight.Medium,
                                )
                            },
                            modifier = Modifier.testTag("social_filter_$idx"),
                        )
                    }
                }
            }

            // Pending incoming friend requests alert
            if (incomingPending.isNotEmpty() && (subFilter == 0 || subFilter == 4)) {
                item(key = "incoming_requests_header") {
                    Text(
                        text = "طلبات صداقة واردة (${incomingPending.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = WhatsAppEmerald,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                items(incomingPending, key = { "req_${it.id}" }) { req ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, WhatsAppEmerald.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AuthorAvatarCircle(name = req.fromName, size = 42.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(req.fromName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(req.fromTrack.ifBlank { "طالب بكالوريا" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(
                                onClick = { onRespondFriendRequest(req.id, true) },
                                shape = CircleShape,
                                color = WhatsAppEmerald,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Check, contentDescription = "قبول", tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                            Surface(
                                onClick = { onRespondFriendRequest(req.id, false) },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Close, contentDescription = "رفض", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Loading / error helper
            if (directChatsState is UiState.Error || mySpacesState is UiState.Error) {
                item(key = "social_error_banner") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = (mySpacesState as? UiState.Error)?.message
                                    ?: (directChatsState as? UiState.Error)?.message
                                    ?: "تعذر تحميل المحادثات.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onRetryAll) { Text("إعادة") }
                        }
                    }
                }
            }

            // Direct chats
            if (subFilter == 0 || subFilter == 1) {
                if (directChats.isNotEmpty()) {
                    item(key = "dm_header") {
                        Text(
                            text = "المحادثات الخاصة",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                    items(directChats, key = { "dm_${it.id}" }) { chat ->
                        DirectChatRowCard(
                            chat = chat,
                            myUid = currentUserId,
                            onClick = { onOpenDirectChat(chat) },
                        )
                    }
                } else if (subFilter == 1) {
                    item(key = "dm_empty") {
                        SocialEmptyCard(
                            icon = Icons.Filled.Forum,
                            title = "لا توجد محادثات خاصة بعد",
                            subtitle = "أضف صديقاً بكود الصداقة أو من قائمة الأصدقاء وابدأ المراسلة الخاصة فوراً.",
                            actionLabel = "إضافة صديق",
                            onAction = { showAddFriendDialog = true },
                        )
                    }
                }
            }

            // Groups & Channels joined by user
            val spacesToShow = when (subFilter) {
                0 -> mySpaces
                2 -> myGroups
                3 -> myChannels
                else -> emptyList()
            }
            if (subFilter in listOf(0, 2, 3)) {
                if (spacesToShow.isNotEmpty()) {
                    item(key = "spaces_header") {
                        Text(
                            text = when (subFilter) {
                                2 -> "جروباتي"
                                3 -> "قنواتي"
                                else -> "الجروبات والقنوات"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                    items(spacesToShow, key = { "space_${it.id}" }) { space ->
                        SocialSpaceRowCard(
                            space = space,
                            isMember = true,
                            onOpen = { onOpenSpace(space.id) },
                            onShareInvite = {
                                shareText(
                                    SocialConstants.inviteShareText(space.name, space.kind, space.inviteCode),
                                    "مشاركة رابط الدعوة",
                                )
                            },
                            onJoin = {},
                        )
                    }
                } else if (subFilter == 2 || subFilter == 3) {
                    item(key = "spaces_empty") {
                        SocialEmptyCard(
                            icon = if (subFilter == 3) Icons.Filled.Campaign else Icons.Filled.Groups,
                            title = if (subFilter == 3) "لم تنضم لأي قناة بعد" else "لا توجد جروبات بعد",
                            subtitle = if (subFilter == 3) "أنشئ قناتك لنشر الملخصات والأخبار أو انضم عبر رابط دعوة." else "أنشئ جروب مذاكرة مع أصحابك وشارك رابط الدعوة معهم زي الواتس.",
                            actionLabel = if (subFilter == 3) "إنشاء قناة" else "إنشاء جروب",
                            onAction = {
                                createInitialKind = if (subFilter == 3) SocialConstants.KIND_CHANNEL else SocialConstants.KIND_GROUP
                                showCreateDialog = true
                            },
                        )
                    }
                }
            }

            // Discover public channels & groups
            if (subFilter in listOf(0, 2, 3) && discoverSpaces.isNotEmpty()) {
                val filteredDiscover = when (subFilter) {
                    2 -> discoverSpaces.filter { it.isGroup }
                    3 -> discoverSpaces.filter { it.isChannel }
                    else -> discoverSpaces
                }
                if (filteredDiscover.isNotEmpty()) {
                    item(key = "discover_header") {
                        Text(
                            text = "اكتشف قنوات وجروبات عامة",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = ChannelViolet,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                    items(filteredDiscover.take(15), key = { "disc_${it.id}" }) { space ->
                        SocialSpaceRowCard(
                            space = space,
                            isMember = false,
                            onOpen = { onOpenSpace(space.id) },
                            onShareInvite = {
                                shareText(
                                    SocialConstants.inviteShareText(space.name, space.kind, space.inviteCode),
                                    "مشاركة رابط الدعوة",
                                )
                            },
                            onJoin = { onJoinPublicSpace(space) },
                        )
                    }
                }
            }

            // Friends tab
            if (subFilter == 4) {
                if (acceptedFriends.isEmpty() && incomingPending.isEmpty() && outgoingPending.isEmpty()) {
                    item(key = "friends_empty") {
                        SocialEmptyCard(
                            icon = Icons.Filled.PersonAdd,
                            title = "قائمة أصدقائك فارغة",
                            subtitle = "شارك كود صداقتك أو ابحث عن زملائك لإضافتهم وبدء المحادثات الخاصة.",
                            actionLabel = "إضافة صديق",
                            onAction = { showAddFriendDialog = true },
                        )
                    }
                }
                if (acceptedFriends.isNotEmpty()) {
                    item(key = "friends_list_header") {
                        Text(
                            text = "أصدقائي (${acceptedFriends.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                    items(acceptedFriends, key = { "friend_${it.id}" }) { req ->
                        val otherUid = req.otherUserId(currentUserId)
                        val otherName = req.otherName(currentUserId)
                        val otherTrack = req.otherTrack(currentUserId)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AuthorAvatarCircle(name = otherName, size = 44.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(otherName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(otherTrack.ifBlank { "طالب بكالوريا" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Button(
                                    onClick = { onStartDirectChat(otherUid, otherName, otherTrack) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppEmerald),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Icon(Icons.Filled.Forum, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("راسل", fontWeight = FontWeight.Bold)
                                }
                                IconButton(onClick = { onRemoveFriendship(req.id) }) {
                                    Icon(Icons.Filled.PersonRemove, contentDescription = "إزالة الصديق", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
                if (outgoingPending.isNotEmpty()) {
                    item(key = "outgoing_requests_header") {
                        Text(
                            text = "طلبات مرسلة بانتظار القبول (${outgoingPending.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                    items(outgoingPending, key = { "out_${it.id}" }) { req ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AuthorAvatarCircle(name = req.toName, size = 36.dp)
                                Text(req.toName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                TextButton(onClick = { onRemoveFriendship(req.id) }) {
                                    Text("إلغاء", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            // Friendly welcome card when completely empty
            if (subFilter == 0 && directChats.isEmpty() && mySpaces.isEmpty() && discoverSpaces.isEmpty() && directChatsState is UiState.Success && mySpacesState is UiState.Success) {
                item(key = "social_welcome_empty") {
                    SocialEmptyCard(
                        icon = Icons.Filled.Groups,
                        title = "ابدأ مجتمعك الدراسي الخاص",
                        subtitle = "أنشئ جروب لمجموعتك برابط دعوة، أو قناة لنشر الملخصات، أو أضف أصدقاءك للمراسلة الخاصة!",
                        actionLabel = "إنشاء جروب أو قناة",
                        onAction = { showCreateDialog = true },
                    )
                }
            }
        }
    }

    // Full-screen Direct Chat Overlay
    if (activeDirectChat != null) {
        DirectChatOverlay(
            chat = activeDirectChat,
            currentUserId = currentUserId,
            myName = myName,
            messagesState = activeDirectMessagesState,
            onBack = { onOpenDirectChat(null) },
            onSend = { text, reply -> onSendDirectMessage(activeDirectChat, text, reply) },
            onDelete = { msgId -> onDeleteDirectMessage(activeDirectChat.id, msgId) },
            onNotify = onNotify,
        )
    }

    // Full-screen Group / Channel Overlay
    if (activeSpace != null) {
        SocialSpaceChatOverlay(
            space = activeSpace,
            currentUserId = currentUserId,
            isAppAdmin = isAdmin,
            messagesState = activeSpaceMessagesState,
            onBack = { onOpenSpace(null) },
            onSend = { text, reply -> onSendSpaceMessage(activeSpace, text, reply) },
            onToggleLike = { msg -> onToggleSpaceLike(activeSpace.id, msg) },
            onTogglePin = { msg -> onToggleSpacePin(activeSpace.id, msg) },
            onDeleteMessage = { msgId -> onDeleteSpaceMessage(activeSpace.id, msgId) },
            onJoin = { onJoinPublicSpace(activeSpace) },
            onLeave = { onLeaveSpace(activeSpace) },
            onUpdateSettings = { name, desc, adminsOnly, inviteEnabled, publicSpace ->
                onUpdateSpaceSettings(activeSpace, name, desc, adminsOnly, inviteEnabled, publicSpace)
            },
            onRegenerateInvite = { onRegenerateInvite(activeSpace) },
            onDeleteSpace = { onDeleteSpace(activeSpace) },
            onAddFriendOrMessage = { targetUid, targetName, targetTrack ->
                onOpenSpace(null)
                onStartDirectChat(targetUid, targetName, targetTrack)
            },
            onShareInvite = {
                shareText(
                    SocialConstants.inviteShareText(activeSpace.name, activeSpace.kind, activeSpace.inviteCode),
                    "مشاركة رابط الدعوة",
                )
            },
            onNotify = onNotify,
        )
    }

    // Dialog: Create Group / Channel
    if (showCreateDialog) {
        CreateSpaceDialog(
            initialKind = createInitialKind,
            onDismiss = { showCreateDialog = false },
            onCreate = { kind, name, desc, subj, pub, adminsOnly ->
                onCreateSpace(kind, name, desc, subj, pub, adminsOnly)
                showCreateDialog = false
            },
        )
    }

    // Dialog: Join via Invite Link / Code
    if (showJoinDialog) {
        AlertDialog(
            onDismissRequest = {
                showJoinDialog = false
                onClearInviteLookup()
            },
            title = { Text("الانضمام برابط أو كود دعوة", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "الصق رابط الجروب أو القناة (baccalaureate://join/...) أو الكود المكون من 8 أحرف.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = joinInput,
                        onValueChange = { joinInput = it },
                        label = { Text("الرابط أو الكود") },
                        placeholder = { Text("مثال: G7K2M9PX") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("join_invite_input"),
                    )
                    Button(
                        onClick = { onLookupInvite(joinInput) },
                        enabled = joinInput.trim().length >= 5 && inviteLookupState !is UiState.Loading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        if (inviteLookupState is UiState.Loading) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("فحص الرابط")
                        }
                    }
                    when (val lookup = inviteLookupState) {
                        is UiState.Success -> {
                            val inv = lookup.data
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = WhatsAppEmerald.copy(alpha = 0.1f),
                                border = BorderStroke(1.dp, WhatsAppEmerald.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = if (inv.kind == SocialConstants.KIND_CHANNEL) "📢 قناة: ${inv.name}" else "👥 جروب: ${inv.name}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    if (inv.description.isNotBlank()) {
                                        Text(inv.description, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                    }
                                    Text("${inv.memberCount} عضو", style = MaterialTheme.typography.labelSmall, color = WhatsAppEmerald)
                                }
                            }
                        }
                        is UiState.Error -> {
                            Text(lookup.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        else -> Unit
                    }
                }
            },
            confirmButton = {
                val invite = (inviteLookupState as? UiState.Success)?.data
                Button(
                    onClick = {
                        onJoinByInvite(invite?.inviteCode ?: joinInput)
                        showJoinDialog = false
                        joinInput = ""
                    },
                    enabled = invite != null || joinInput.trim().length >= 5,
                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppEmerald),
                ) {
                    Text("انضمام الآن", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showJoinDialog = false
                        onClearInviteLookup()
                    },
                ) { Text("إلغاء") }
            },
        )
    }

    // Dialog: Add Friend by Code or Directory Search
    if (showAddFriendDialog) {
        val filteredDir = remember(directoryUsers, directorySearch) {
            val q = directorySearch.trim()
            if (q.isEmpty()) directoryUsers.take(15)
            else directoryUsers.filter {
                it.displayName.contains(q, ignoreCase = true) ||
                    it.friendCode.contains(q, ignoreCase = true) ||
                    it.studentTrack.contains(q, ignoreCase = true)
            }.take(20)
        }
        AlertDialog(
            onDismissRequest = {
                showAddFriendDialog = false
                onClearFriendLookup()
            },
            title = { Text("إضافة صديق", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = friendCodeInput,
                        onValueChange = { friendCodeInput = it.uppercase() },
                        label = { Text("كود الصداقة") },
                        placeholder = { Text("مثال: BAC-4K9M2Q") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("friend_code_input"),
                    )
                    Button(
                        onClick = { onLookupFriendCode(friendCodeInput) },
                        enabled = friendCodeInput.trim().length >= 5 && friendLookupState !is UiState.Loading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("بحث بالكود")
                    }
                    when (val lookup = friendLookupState) {
                        is UiState.Success -> {
                            val found = lookup.data
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = WhatsAppEmerald.copy(alpha = 0.1f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    AuthorAvatarCircle(name = found.displayName, size = 34.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(found.displayName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text(found.studentTrack, style = MaterialTheme.typography.labelSmall)
                                    }
                                    TextButton(
                                        onClick = {
                                            onSendFriendRequest(found.userId, found.displayName, found.studentTrack)
                                            friendCodeInput = ""
                                        },
                                    ) {
                                        Text("إضافة", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        is UiState.Error -> Text(lookup.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        else -> Unit
                    }

                    OutlinedTextField(
                        value = directorySearch,
                        onValueChange = { directorySearch = it },
                        label = { Text("أو ابحث في دليل الطلاب بالاسم") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (filteredDir.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().height(160.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(filteredDir, key = { it.userId }) { user ->
                                val alreadyFriend = user.userId in friendUidSet
                                val alreadyPending = user.userId in pendingUidSet
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        AuthorAvatarCircle(name = user.displayName, size = 32.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(user.displayName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${user.studentTrack} • ${user.friendCode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                        }
                                        when {
                                            alreadyFriend -> TextButton(onClick = {
                                                showAddFriendDialog = false
                                                onStartDirectChat(user.userId, user.displayName, user.studentTrack)
                                            }) { Text("راسل") }
                                            alreadyPending -> Text("معلّق", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            else -> TextButton(onClick = {
                                                onSendFriendRequest(user.userId, user.displayName, user.studentTrack)
                                            }) { Text("إضافة", fontWeight = FontWeight.Bold) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showAddFriendDialog = false
                    onClearFriendLookup()
                }) { Text("إغلاق") }
            },
        )
    }
}

@Composable
private fun SocialQuickActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.30f)),
        modifier = modifier.height(50.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DirectChatRowCard(
    chat: DirectChat,
    myUid: String,
    onClick: () -> Unit,
) {
    val name = chat.otherName(myUid)
    val track = chat.otherTrack(myUid)
    val preview = chat.lastMessageText.ifBlank { "اضغط لبدء المحادثة الخاصة…" }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("dm_row_${chat.id}"),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AuthorAvatarCircle(name = name, size = 48.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(
                        text = chat.lastMessageAt?.let { formatArabicRelativeTime(it) }.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "محادثة خاصة • $track",
                    style = MaterialTheme.typography.labelSmall,
                    color = WhatsAppEmerald,
                )
            }
        }
    }
}

@Composable
private fun SocialSpaceRowCard(
    space: SocialSpace,
    isMember: Boolean,
    onOpen: () -> Unit,
    onShareInvite: () -> Unit,
    onJoin: () -> Unit,
) {
    val accent = if (space.isChannel) ChannelViolet else WhatsAppTeal
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("space_row_${space.id}"),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.7f)))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (space.isChannel) Icons.Filled.Campaign else Icons.Filled.Groups,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(space.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Surface(shape = RoundedCornerShape(6.dp), color = accent.copy(alpha = 0.14f)) {
                        Text(
                            text = if (space.isChannel) "قناة" else "جروب",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = if (space.lastMessageText.isNotBlank()) {
                        "${space.lastMessageSenderName}: ${space.lastMessageText}"
                    } else {
                        space.description.ifBlank { "${space.memberCount} عضو • ${space.subject}" }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${space.memberCount} عضو • كود: ${space.inviteCode}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                )
            }
            if (isMember) {
                IconButton(onClick = onShareInvite) {
                    Icon(Icons.Filled.Share, contentDescription = "مشاركة رابط الدعوة", tint = accent, modifier = Modifier.size(20.dp))
                }
            } else {
                Button(
                    onClick = onJoin,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("انضم", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SocialEmptyCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = WhatsAppEmerald, modifier = Modifier.size(36.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppEmerald),
                modifier = Modifier.height(48.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(actionLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun CreateSpaceDialog(
    initialKind: String,
    onDismiss: () -> Unit,
    onCreate: (kind: String, name: String, desc: String, subject: String, publicSpace: Boolean, onlyAdminsPost: Boolean) -> Unit,
) {
    var kind by remember { mutableStateOf(initialKind) }
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf(BaccalaureateDefaults.subjects.firstOrNull() ?: "عام") }
    var publicSpace by remember { mutableStateOf(initialKind == SocialConstants.KIND_CHANNEL) }
    var onlyAdminsPost by remember { mutableStateOf(initialKind == SocialConstants.KIND_CHANNEL) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (kind == SocialConstants.KIND_CHANNEL) "إنشاء قناة جديدة" else "إنشاء جروب جديد",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = kind == SocialConstants.KIND_GROUP,
                        onClick = {
                            kind = SocialConstants.KIND_GROUP
                            onlyAdminsPost = false
                        },
                        label = { Text("جروب") },
                        leadingIcon = { Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                    FilterChip(
                        selected = kind == SocialConstants.KIND_CHANNEL,
                        onClick = {
                            kind = SocialConstants.KIND_CHANNEL
                            onlyAdminsPost = true
                            publicSpace = true
                        },
                        label = { Text("قناة") },
                        leadingIcon = { Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 80) name = it },
                    label = { Text(if (kind == SocialConstants.KIND_CHANNEL) "اسم القناة" else "اسم الجروب") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("create_space_name_input"),
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { if (it.length <= 300) desc = it },
                    label = { Text("وصف مختصر") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("عام") + BaccalaureateDefaults.subjects) { subj ->
                        FilterChip(
                            selected = subject == subj,
                            onClick = { subject = subj },
                            label = { Text(subj) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("ظاهرة للجميع في الاستكشاف", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = publicSpace, onCheckedChange = { publicSpace = it })
                }
                if (kind == SocialConstants.KIND_GROUP) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("الإرسال للمشرفين فقط", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = onlyAdminsPost, onCheckedChange = { onlyAdminsPost = it })
                    }
                } else {
                    Text(
                        text = "في القنوات ينشر المشرف فقط، ويستطيع المتابعون القراءة والتفاعل ومشاركة الرابط.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(kind, name, desc, subject, publicSpace, onlyAdminsPost) },
                enabled = name.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppEmerald),
                modifier = Modifier.testTag("create_space_confirm_btn"),
            ) {
                Text("إنشاء وتوليد الرابط", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}
