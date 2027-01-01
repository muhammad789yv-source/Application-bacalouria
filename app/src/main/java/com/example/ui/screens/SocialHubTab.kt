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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import com.example.data.FileBlobRepository
import com.example.data.FriendCodeRecord
import com.example.data.FriendRequest
import com.example.data.MediaAttachment
import com.example.data.SocialConstants
import com.example.data.SocialSpace
import com.example.data.SpaceInvite
import com.example.data.SpaceMessage
import com.example.data.UiState
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.example.data.PremiumThemePreset
import com.example.data.SpamBotAppeal
import com.example.data.UserBlock
import com.example.data.UserRole
import com.example.data.UsernameRecord
import com.example.data.VerificationPlanOption
import com.example.data.VerificationRequest
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.ui.draw.shadow
import com.example.ui.components.AuthorAvatarCircle
import com.example.ui.components.GlowingActionCircle
import com.example.ui.components.GlowingFilterChip
import com.example.ui.components.PremiumAnimatedGradientBox
import com.example.ui.components.PremiumNameRow
import com.example.ui.components.PremiumStylePickerDialog
import com.example.ui.components.VerificationPaymentDialog
import com.example.ui.components.VerifiedStarBadge
import com.example.ui.components.formatArabicRelativeTime
import com.example.ui.components.glowAura
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart

private val WhatsAppEmerald = Color(0xFF00A896)
private val WhatsAppTeal = Color(0xFF0D9488)
private val ChannelViolet = Color(0xFF5B4CFF)

@Composable
fun SocialHubTab(
    currentUserId: String,
    myName: String,
    myTrack: String,
    myRole: UserRole,
    isAdmin: Boolean,
    blobRepository: FileBlobRepository?,
    autoDownloadMedia: Boolean = true,
    onOpenSettings: (() -> Unit)? = null,
    onOpenGlobalSpamBot: () -> Unit = {},
    myDirectory: DirectoryUser?,
    directoryState: UiState<List<DirectoryUser>>,
    blockedUsersState: UiState<List<UserBlock>>,
    friendRequestsState: UiState<List<FriendRequest>>,
    directChatsState: UiState<List<DirectChat>>,
    mySpacesState: UiState<List<SocialSpace>>,
    publicChannelsState: UiState<List<SocialSpace>>,
    allSpacesAdminState: UiState<List<SocialSpace>>,
    activeDirectChat: DirectChat?,
    activeDirectMessagesState: UiState<List<DirectMessage>>,
    activeSpaceId: String?,
    activeSpaceMessagesState: UiState<List<SpaceMessage>>,
    inviteLookupState: UiState<SpaceInvite>?,
    friendLookupState: UiState<FriendCodeRecord>?,
    usernameLookupState: UiState<UsernameRecord>?,
    initialJoinCode: String? = null,
    onConsumeInitialJoinCode: () -> Unit = {},
    onClaimUsername: (String) -> Unit,
    onSavePrivacy: (allowSearch: Boolean, allowDm: Boolean, bio: String) -> Unit,
    onLookupUsername: (String) -> Unit,
    onClearUsernameLookup: () -> Unit,
    onBlockUser: (uid: String, name: String, username: String, track: String) -> Unit,
    onUnblockUser: (uid: String, name: String) -> Unit,
    onReport: (targetType: String, targetId: String, parentSpaceId: String?, authorId: String, authorName: String, snippet: String, reason: String) -> Unit,
    onOpenDirectChat: (DirectChat?) -> Unit,
    onStartDirectChat: (otherUid: String, otherName: String, otherTrack: String) -> Unit,
    onSendDirectMessage: (chat: DirectChat, text: String, replyTo: DirectMessage?, attachment: MediaAttachment?) -> Unit,
    onSendDirectSticker: (chat: DirectChat, sticker: com.example.utils.SoundSticker, replyTo: DirectMessage?) -> Unit = { _, _, _ -> },
    onToggleDirectReaction: (chatId: String, msgId: String, emoji: String) -> Unit = { _, _, _ -> },
    onMarkDirectChatDelivered: (chatId: String, deliveredAtMs: Long) -> Unit = { _, _ -> },
    onMarkDirectChatRead: (chatId: String, readAtMs: Long) -> Unit = { _, _ -> },
    onEditDirectMessage: (chatId: String, msgId: String, newText: String) -> Unit,
    onDeleteDirectMessage: (chatId: String, msgId: String) -> Unit,
    onOpenSpace: (String?) -> Unit,
    onCreateSpace: (kind: String, name: String, desc: String, subject: String, username: String, publicSpace: Boolean, onlyAdminsPost: Boolean, slowModeSeconds: Long) -> Unit,
    onLookupInvite: (String) -> Unit,
    onClearInviteLookup: () -> Unit,
    onJoinByInvite: (String) -> Unit,
    onJoinPublicSpace: (SocialSpace) -> Unit,
    onLeaveSpace: (SocialSpace) -> Unit,
    onUpdateSpaceSettings: (SocialSpace, name: String, desc: String, username: String, onlyAdminsPost: Boolean, inviteEnabled: Boolean, publicSpace: Boolean, slowModeSeconds: Long) -> Unit,
    onPromoteSpaceAdmin: (SocialSpace, uid: String, name: String) -> Unit,
    onDemoteSpaceAdmin: (SocialSpace, uid: String, name: String) -> Unit,
    onKickSpaceMember: (SocialSpace, uid: String, name: String) -> Unit,
    onBanSpaceMember: (SocialSpace, uid: String, name: String) -> Unit,
    onUnbanSpaceMember: (SocialSpace, uid: String) -> Unit,
    onMuteSpaceMember: (SocialSpace, uid: String, name: String) -> Unit = { _, _, _ -> },
    onUnmuteSpaceMember: (SocialSpace, uid: String, name: String) -> Unit = { _, _, _ -> },
    onLockAccountGlobally: ((uid: String, name: String, lock: Boolean) -> Unit)? = null,
    onToggleSpaceSuspended: (spaceId: String, suspended: Boolean) -> Unit,
    onRegenerateInvite: (SocialSpace) -> Unit,
    onDeleteSpace: (SocialSpace) -> Unit,
    onSendSpaceMessage: (SocialSpace, text: String, replyTo: SpaceMessage?, attachment: MediaAttachment?) -> Unit,
    onCreatePoll: (SocialSpace, question: String, options: List<String>) -> Unit,
    onVotePoll: (spaceId: String, msgId: String, optionIndex: Int) -> Unit,
    onToggleReaction: (spaceId: String, SpaceMessage, emoji: String) -> Unit,
    onToggleSpaceLike: (spaceId: String, SpaceMessage) -> Unit,
    onToggleSpacePin: (spaceId: String, SpaceMessage) -> Unit,
    onEditSpaceMessage: (spaceId: String, msgId: String, newText: String) -> Unit,
    onDeleteSpaceMessage: (spaceId: String, msgId: String) -> Unit,
    onMarkMessageViewed: (spaceId: String, msgId: String) -> Unit,
    onLookupFriendCode: (String) -> Unit,
    onClearFriendLookup: () -> Unit,
    onSendFriendRequest: (toUid: String, toName: String, toTrack: String) -> Unit,
    onRespondFriendRequest: (requestId: String, accept: Boolean) -> Unit,
    onRemoveFriendship: (requestId: String) -> Unit,
    onRetryAll: () -> Unit,
    onNotify: (String) -> Unit,
    myVerificationRequestsState: UiState<List<VerificationRequest>> = UiState.Success(emptyList()),
    allVerificationRequestsState: UiState<List<VerificationRequest>> = UiState.Success(emptyList()),
    activeSpaceAppealsState: UiState<List<SpamBotAppeal>> = UiState.Success(emptyList()),
    paymentInstructions: String = SocialConstants.DEFAULT_PAYMENT_INFO,
    onSavePremiumStyle: (themeKey: String, statusEmoji: String) -> Unit = { _, _ -> },
    onSubmitVerification: (
        targetType: String,
        targetId: String,
        targetName: String,
        plan: VerificationPlanOption,
        paymentMethod: String,
        transferReference: String,
        receiptBase64: String?,
        notes: String,
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onResolveVerification: (request: VerificationRequest, approve: Boolean) -> Unit = { _, _ -> },
    onGrantManualVerification: (targetType: String, targetId: String, durationDays: Int, planLabel: String, emoji: String) -> Unit = { _, _, _, _, _ -> },
    onRevokeVerification: (targetType: String, targetId: String, suspendSpace: Boolean) -> Unit = { _, _, _ -> },
    onEnforceExpiredSpaces: (List<SocialSpace>) -> Unit = {},
    onToggleSpamBot: (spaceId: String, enabled: Boolean) -> Unit = { _, _ -> },
    onSendBotMessage: (SocialSpace, String) -> Unit = { _, _ -> },
    onSubmitSpamBotAppeal: (SocialSpace, appealType: String, reason: String) -> Unit = { _, _, _ -> },
    onResolveSpamBotAppeal: (SpamBotAppeal, SocialSpace?, approve: Boolean) -> Unit = { _, _, _ -> },
    onRestoreAllBanned: (SocialSpace, List<SpamBotAppeal>) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var subFilter by remember { mutableIntStateOf(0) } // 0=الكل, 1=خاصة, 2=جروبات, 3=قنوات, 4=الأصدقاء, 5=إدارة الكل (admin)
    var showCreateDialog by remember { mutableStateOf(false) }
    var createInitialKind by remember { mutableStateOf(SocialConstants.KIND_GROUP) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var joinInput by remember { mutableStateOf("") }
    var showAddFriendDialog by remember { mutableStateOf(false) }
    var showUsernamePrivacyDialog by remember { mutableStateOf(false) }
    var showPremiumStyleDialog by remember { mutableStateOf(false) }
    var showVerificationDialog by remember { mutableStateOf(false) }
    var verifyInitialSpace by remember { mutableStateOf<SocialSpace?>(null) }
    var showAdminVerifyQueue by remember { mutableStateOf(true) }
    var friendCodeInput by remember { mutableStateOf("") }
    var usernameSearchInput by remember { mutableStateOf("") }
    var directorySearch by remember { mutableStateOf("") }
    var hubSearchQuery by remember { mutableStateOf("") }
    var adminSearchQuery by remember { mutableStateOf("") }
    var pendingDeleteSpace by remember { mutableStateOf<SocialSpace?>(null) }
    var selectedFriendProfileTarget by remember { mutableStateOf<MemberProfileTarget?>(null) }
    var reportingProfileMember by remember { mutableStateOf<MemberProfileTarget?>(null) }

    LaunchedEffect(initialJoinCode) {
        if (!initialJoinCode.isNullOrBlank()) {
            joinInput = initialJoinCode
            showJoinDialog = true
            onLookupInvite(initialJoinCode)
            onConsumeInitialJoinCode()
        }
    }

    val requests = (friendRequestsState as? UiState.Success)?.data.orEmpty()
    val blockedUsers = (blockedUsersState as? UiState.Success)?.data.orEmpty()
    val blockedUidSet = remember(blockedUsers) { blockedUsers.map { it.blockedUserId }.toSet() }
    val incomingPending = remember(requests, currentUserId, blockedUidSet) {
        requests.filter { it.isPending && it.toUserId == currentUserId && it.fromUserId !in blockedUidSet }
    }
    val outgoingPending = remember(requests, currentUserId) {
        requests.filter { it.isPending && it.fromUserId == currentUserId }
    }
    val acceptedFriends = remember(requests, currentUserId, blockedUidSet) {
        requests.filter { it.isAccepted && it.otherUserId(currentUserId) !in blockedUidSet }
    }
    val friendUidSet = remember(acceptedFriends, currentUserId) {
        acceptedFriends.map { it.otherUserId(currentUserId) }.toSet()
    }
    val pendingUidSet = remember(requests, currentUserId) {
        requests.filter { it.isPending }.map { it.otherUserId(currentUserId) }.toSet()
    }

    val directChats = (directChatsState as? UiState.Success)?.data.orEmpty()
    // Automatically acknowledge delivery for incoming direct messages so senders see double gray ticks ✓✓
    LaunchedEffect(directChats) {
        directChats.forEach { chat ->
            val lastSender = chat.lastMessageSenderId
            val lastTimeMs = chat.lastMessageAt?.toDate()?.time ?: 0L
            val myDelivered = chat.lastDeliveredBy[currentUserId] ?: 0L
            if (lastSender.isNotBlank() && lastSender != currentUserId && lastTimeMs > myDelivered) {
                onMarkDirectChatDelivered(chat.id, maxOf(lastTimeMs, System.currentTimeMillis()))
            }
        }
    }
    val mySpaces = (mySpacesState as? UiState.Success)?.data.orEmpty()
    val myGroups = remember(mySpaces) { mySpaces.filter { it.isGroup } }
    val myChannels = remember(mySpaces) { mySpaces.filter { it.isChannel } }
    val publicSpaces = (publicChannelsState as? UiState.Success)?.data.orEmpty()
    val allAdminSpaces = (allSpacesAdminState as? UiState.Success)?.data.orEmpty()
    val discoverSpaces = remember(publicSpaces, mySpaces) {
        val joinedIds = mySpaces.map { it.id }.toSet()
        publicSpaces.filter { it.id !in joinedIds }
    }
    val directoryUsers = (directoryState as? UiState.Success)?.data.orEmpty()
    val directoryByUid = remember(directoryUsers) { directoryUsers.associateBy { it.userId } }
    val requestsByOtherUid = remember(requests, currentUserId) {
        requests.associateBy { it.otherUserId(currentUserId) }
    }
    val suggestedFriends = remember(directoryUsers, currentUserId, friendUidSet, pendingUidSet, blockedUidSet, myTrack) {
        directoryUsers
            .asSequence()
            .filter {
                it.userId.isNotBlank() &&
                    it.userId != currentUserId &&
                    it.allowSearchByUsername &&
                    it.userId !in friendUidSet &&
                    it.userId !in pendingUidSet &&
                    it.userId !in blockedUidSet
            }
            .sortedWith(
                compareByDescending<DirectoryUser> { it.studentTrack.equals(myTrack, ignoreCase = true) }
                    .thenByDescending { it.isVerifiedActive() }
                    .thenByDescending { it.allowDirectMessages }
                    .thenBy { it.displayName },
            )
            .take(15)
            .toList()
    }

    val myFriendCode = myDirectory?.friendCode?.ifBlank {
        SocialConstants.generateFriendCode(currentUserId)
    } ?: SocialConstants.generateFriendCode(currentUserId)
    val myUsername = myDirectory?.username.orEmpty()

    val activeSpace = remember(activeSpaceId, mySpaces, publicSpaces, allAdminSpaces) {
        if (activeSpaceId.isNullOrBlank()) null
        else mySpaces.firstOrNull { it.id == activeSpaceId }
            ?: publicSpaces.firstOrNull { it.id == activeSpaceId }
            ?: allAdminSpaces.firstOrNull { it.id == activeSpaceId }
    }
    val ownedSpaces = remember(mySpaces, currentUserId) { mySpaces.filter { it.isOwner(currentUserId) } }
    val allVerificationRequests = (allVerificationRequestsState as? UiState.Success)?.data.orEmpty()
    val pendingVerificationCount = remember(allVerificationRequests) {
        allVerificationRequests.count { it.status == SocialConstants.VERIFY_PENDING }
    }
    val activeSpaceAppeals = (activeSpaceAppealsState as? UiState.Success)?.data.orEmpty()
    val isMeOwner = myRole == UserRole.OWNER
    val isMeVerified = isMeOwner || (myDirectory?.isVerifiedActive() == true)
    val myTheme = myDirectory?.effectiveTheme ?: PremiumThemePreset.ROYAL_GOLD
    val myEmoji = myDirectory?.effectiveStatusEmoji.orEmpty().ifBlank { if (isMeOwner) "👑" else if (isMeVerified) "⭐" else "" }

    val normalizedHubQuery = hubSearchQuery.trim()
    val visibleDirectChats = remember(directChats, normalizedHubQuery, currentUserId) {
        if (normalizedHubQuery.isEmpty()) directChats
        else directChats.filter {
            it.otherName(currentUserId).contains(normalizedHubQuery, ignoreCase = true) ||
                it.lastMessageText.contains(normalizedHubQuery, ignoreCase = true) ||
                it.otherTrack(currentUserId).contains(normalizedHubQuery, ignoreCase = true)
        }
    }
    val spacesToShow = remember(subFilter, mySpaces, myGroups, myChannels, normalizedHubQuery) {
        val base = when (subFilter) {
            0 -> mySpaces
            2 -> myGroups
            3 -> myChannels
            else -> emptyList()
        }
        if (normalizedHubQuery.isEmpty()) base
        else base.filter {
            it.name.contains(normalizedHubQuery, ignoreCase = true) ||
                it.username.contains(normalizedHubQuery, ignoreCase = true) ||
                it.description.contains(normalizedHubQuery, ignoreCase = true) ||
                it.lastMessageText.contains(normalizedHubQuery, ignoreCase = true)
        }
    }
    val filteredDiscover = remember(discoverSpaces, subFilter, normalizedHubQuery) {
        val base = when (subFilter) {
            2 -> discoverSpaces.filter { it.isGroup }
            3 -> discoverSpaces.filter { it.isChannel }
            else -> discoverSpaces
        }
        if (normalizedHubQuery.isEmpty()) base
        else base.filter {
            it.name.contains(normalizedHubQuery, ignoreCase = true) ||
                it.username.contains(normalizedHubQuery, ignoreCase = true) ||
                it.subject.contains(normalizedHubQuery, ignoreCase = true)
        }
    }

    LaunchedEffect(mySpaces, publicSpaces, allAdminSpaces) {
        val uniqueSpaces = (mySpaces + publicSpaces + allAdminSpaces).distinctBy { it.id }
        val expiredNeedingFlag = uniqueSpaces.filter {
            it.isSubscriptionExpired() && (!it.suspended || !it.expiredSubscription || it.verified)
        }
        if (expiredNeedingFlag.isNotEmpty()) {
            onEnforceExpiredSpaces(expiredNeedingFlag)
        }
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
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Aurora Telegram-style Quick Action & Live Search Header
            item(key = "social_quick_actions") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Transparent,
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(HeroGradientStart, HeroGradientMid, HeroGradientEnd),
                                ),
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = "القنوات والجروبات",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = "${directChats.size} محادثة • ${myGroups.size} جروب • ${myChannels.size} قناة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                GlowingActionCircle(
                                    icon = Icons.Filled.GroupAdd,
                                    contentDescription = "إنشاء جروب أو قناة",
                                    accent = Color(0xFF4DF0D4),
                                    onClick = {
                                        createInitialKind = SocialConstants.KIND_GROUP
                                        showCreateDialog = true
                                    },
                                    modifier = Modifier.testTag("social_create_space_btn"),
                                )
                                GlowingActionCircle(
                                    icon = Icons.Filled.Link,
                                    contentDescription = "انضمام برابط",
                                    accent = Color(0xFFA29BFE),
                                    onClick = {
                                        onClearInviteLookup()
                                        showJoinDialog = true
                                    },
                                    modifier = Modifier.testTag("social_join_invite_btn"),
                                )
                                GlowingActionCircle(
                                    icon = Icons.Filled.PersonAdd,
                                    contentDescription = "إضافة صديق أو بحث باليوزرنيم",
                                    accent = Color(0xFF38BDF8),
                                    onClick = {
                                        onClearFriendLookup()
                                        onClearUsernameLookup()
                                        showAddFriendDialog = true
                                    },
                                    modifier = Modifier.testTag("social_add_friend_btn"),
                                )
                            }
                        }

                        // Inline live search bar
                        OutlinedTextField(
                            value = hubSearchQuery,
                            onValueChange = { hubSearchQuery = it },
                            placeholder = {
                                Text(
                                    "ابحث في المحادثات، الجروبات، أو @القنوات...",
                                    color = Color.White.copy(alpha = 0.78f),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.9f)) },
                            trailingIcon = if (hubSearchQuery.isNotBlank()) {
                                {
                                    IconButton(onClick = { hubSearchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "مسح البحث", tint = Color.White)
                                    }
                                }
                            } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color.White.copy(alpha = 0.55f),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                                focusedContainerColor = Color.White.copy(alpha = 0.16f),
                                unfocusedContainerColor = Color.White.copy(alpha = 0.13f),
                                cursorColor = Color.White,
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("social_hub_search_input"),
                        )
                    }
                }
            }

            // Pinned Global Private Chat with «بوت سبام 🤖» for EVERYONE
            item(key = "pinned_global_spambot_chat") {
                Surface(
                    onClick = onOpenGlobalSpamBot,
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.4.dp, Color(0xFF0284C7).copy(alpha = 0.48f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(8.dp, RoundedCornerShape(22.dp), ambientColor = Color(0xFF0284C7).copy(alpha = 0.35f), spotColor = Color(0xFF5B4CFF).copy(alpha = 0.3f))
                        .testTag("open_global_spambot_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .glowAura(Color(0xFF0284C7), alpha = 0.45f, radiusMultiplier = 0.72f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFF0284C7), Color(0xFF5B4CFF)))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.SmartToy, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = "بوت سبام 🤖",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Icon(Icons.Filled.Verified, contentDescription = "موثّق", tint = Color(0xFFF59E0B), modifier = Modifier.size(16.dp))
                                Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF0284C7).copy(alpha = 0.14f)) {
                                    Text(
                                        text = "مثبّت",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF0284C7),
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                text = "محادثة خاصة للجميع • فحص سبام، استرجاع الحسابات والبلاغات",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF10B981)),
                        )
                    }
                }
            }

            // My Telegram Premium / @username & Friend Code Security Card
            item(key = "my_identity_card") {
                val idCardContent: @Composable () -> Unit = {
                    val onCardText = if (isMeVerified) Color.White else MaterialTheme.colorScheme.onSurface
                    val onCardSubtle = if (isMeVerified) Color.White.copy(alpha = 0.86f) else WhatsAppEmerald
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(if (isMeVerified) Color.White.copy(alpha = 0.22f) else WhatsAppEmerald.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isMeVerified) {
                                    VerifiedStarBadge(isOwner = isMeOwner, size = 22.dp, statusEmoji = "")
                                } else {
                                    Icon(Icons.Filled.QrCode2, contentDescription = null, tint = WhatsAppEmerald, modifier = Modifier.size(20.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                PremiumNameRow(
                                    name = if (myUsername.isNotBlank()) "@$myUsername" else myName,
                                    isOwner = isMeOwner,
                                    isVerified = isMeVerified,
                                    statusEmoji = myEmoji,
                                    textColor = onCardText,
                                    badgeSize = 15.dp,
                                )
                                Text(
                                    text = "كود: $myFriendCode • محظورين: ${blockedUsers.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onCardSubtle,
                                )
                            }
                            IconButton(
                                onClick = { showUsernamePrivacyDialog = true },
                                modifier = Modifier.testTag("open_username_privacy_btn"),
                            ) {
                                Icon(Icons.Filled.Security, contentDescription = "اليوزرنيم والأمان والحظر", tint = if (isMeVerified) Color.White else ChannelViolet, modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(if (myUsername.isNotBlank()) "@$myUsername" else myFriendCode))
                                    onNotify("تم النسخ!")
                                },
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ المعرّف", tint = if (isMeVerified) Color.White else WhatsAppEmerald, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { shareText(SocialConstants.friendShareText(myName, myFriendCode, myUsername), "مشاركة حسابك") },
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = "مشاركة حسابك", tint = if (isMeVerified) Color.White else WhatsAppEmerald, modifier = Modifier.size(18.dp))
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                onClick = { showPremiumStyleDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isMeVerified) Color.White.copy(alpha = 0.2f) else ChannelViolet.copy(alpha = 0.12f),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = if (isMeVerified) Color(0xFFFDE047) else ChannelViolet, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("مظهر بريميوم", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = if (isMeVerified) Color.White else ChannelViolet)
                                }
                            }
                            Surface(
                                onClick = {
                                    verifyInitialSpace = null
                                    showVerificationDialog = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isMeVerified) Color(0xFF0284C7).copy(alpha = 0.85f) else Color(0xFF0284C7).copy(alpha = 0.12f),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Verified, contentDescription = null, tint = if (isMeVerified) Color.White else Color(0xFF0284C7), modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("التوثيق والدفع", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = if (isMeVerified) Color.White else Color(0xFF0284C7))
                                }
                            }
                        }
                    }
                }
                if (isMeVerified) {
                    PremiumAnimatedGradientBox(
                        theme = myTheme,
                        cornerRadius = 18.dp,
                        modifier = Modifier.fillMaxWidth(),
                        content = idCardContent,
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = WhatsAppEmerald.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, WhatsAppEmerald.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth(),
                        content = idCardContent,
                    )
                }
            }

            // Glowing animated folder tabs
            item(key = "social_sub_filters") {
                val filters = buildList {
                    add(Triple(0, "الكل", directChats.size + mySpaces.size))
                    add(Triple(1, "خاصة", directChats.size))
                    add(Triple(2, "جروبات", myGroups.size))
                    add(Triple(3, "قنوات", myChannels.size))
                    add(Triple(4, "الأصدقاء", acceptedFriends.size + incomingPending.size))
                    if (isAdmin) add(Triple(5, "إدارة", allAdminSpaces.size))
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filters) { (idx, title, count) ->
                        val chipAccent = when (idx) {
                            1 -> Color(0xFF0284C7)
                            2 -> WhatsAppEmerald
                            3 -> ChannelViolet
                            4 -> Color(0xFFEC4899)
                            5 -> Color(0xFFF59E0B)
                            else -> MaterialTheme.colorScheme.primary
                        }
                        val chipIcon = when (idx) {
                            1 -> Icons.Filled.Forum
                            2 -> Icons.Filled.Groups
                            3 -> Icons.Filled.Campaign
                            4 -> Icons.Filled.PersonAdd
                            5 -> Icons.Filled.Shield
                            else -> null
                        }
                        GlowingFilterChip(
                            label = title,
                            selected = subFilter == idx,
                            accent = chipAccent,
                            icon = chipIcon,
                            count = count,
                            onClick = { subFilter = idx },
                            modifier = Modifier.testTag("social_filter_$idx"),
                        )
                    }
                }
            }

            // App Owner / Admin Super Management Tab
            if (subFilter == 5 && isAdmin) {
                item(key = "admin_verify_queue_card") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF0EA5E9).copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.Payments, contentDescription = null, tint = Color(0xFF0284C7))
                                    Text(
                                        text = "طلبات التوثيق والدفع ($pendingVerificationCount معلّق)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                                TextButton(onClick = { showAdminVerifyQueue = !showAdminVerifyQueue }) {
                                    Text(if (showAdminVerifyQueue) "إخفاء" else "عرض")
                                }
                            }
                            if (showAdminVerifyQueue) {
                                if (allVerificationRequests.isEmpty()) {
                                    Text("لا توجد طلبات توثيق أو دفع حالياً.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    allVerificationRequests.take(15).forEach { req ->
                                        val receiptBmp by produceState<android.graphics.Bitmap?>(initialValue = null, key1 = req.receiptBase64) {
                                            value = if (req.receiptBase64.isNullOrBlank()) null
                                            else withContext(Dispatchers.IO) { decodeReceiptBitmap(req.receiptBase64) }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                                    Text(
                                                        text = (if (req.targetType == SocialConstants.TARGET_SPACE) "قناة/جروب: " else "حساب: ") + req.targetName,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    Text(
                                                        text = when (req.status) {
                                                            SocialConstants.VERIFY_APPROVED -> "مقبول ✅"
                                                            SocialConstants.VERIFY_REJECTED -> "مرفوض"
                                                            else -> "معلّق"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = when (req.status) {
                                                            SocialConstants.VERIFY_APPROVED -> Color(0xFF059669)
                                                            SocialConstants.VERIFY_REJECTED -> MaterialTheme.colorScheme.error
                                                            else -> Color(0xFFD97706)
                                                        },
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                }
                                                Text(
                                                    text = "${req.planLabel} • ${req.amountEgp} ج.م • ${req.paymentMethod}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                )
                                                Text(
                                                    text = "مرجع التحويل: ${req.transferReference} • الطالب: ${req.requesterName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                if (req.notes.isNotBlank()) {
                                                    Text("ملاحظة: ${req.notes}", style = MaterialTheme.typography.labelSmall)
                                                }
                                                receiptBmp?.let { bmp ->
                                                    Image(
                                                        bitmap = bmp.asImageBitmap(),
                                                        contentDescription = "صورة إيصال التحويل",
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(10.dp)),
                                                    )
                                                }
                                                if (req.status == SocialConstants.VERIFY_PENDING) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        Button(
                                                            onClick = { onResolveVerification(req, true) },
                                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                                                            modifier = Modifier.weight(1f).height(48.dp),
                                                        ) {
                                                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            Spacer(Modifier.width(4.dp))
                                                            Text("قبول وتفعيل")
                                                        }
                                                        OutlinedButton(
                                                            onClick = { onResolveVerification(req, false) },
                                                            modifier = Modifier.weight(1f).height(48.dp),
                                                        ) { Text("رفض", color = MaterialTheme.colorScheme.error) }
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

                item(key = "admin_spaces_header") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text(
                                    text = "إدارة المالك — كل القنوات والجروبات (${allAdminSpaces.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                            Text(
                                text = "بصفتك المالك/المشرف يمكنك فتح، توثيق، إيقاف، أو حذف أي قناة أو جروب على التطبيق نهائياً.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            OutlinedTextField(
                                value = adminSearchQuery,
                                onValueChange = { adminSearchQuery = it },
                                placeholder = { Text("ابحث بالاسم أو @المعرّف أو المالك...") },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                val filteredAdmin = allAdminSpaces.filter {
                    val q = adminSearchQuery.trim()
                    q.isEmpty() || it.name.contains(q, true) || it.username.contains(q, true) || it.ownerName.contains(q, true)
                }
                if (filteredAdmin.isEmpty()) {
                    item(key = "admin_spaces_empty") {
                        Text("لا توجد قنوات أو جروبات مطابقة.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(16.dp))
                    }
                } else {
                    items(filteredAdmin, key = { "adm_${it.id}" }) { space ->
                        val isExpired = space.isSubscriptionExpired()
                        val accent = if (space.suspended || isExpired) MaterialTheme.colorScheme.error else if (space.isChannel) ChannelViolet else WhatsAppTeal
                        Surface(
                            onClick = { onOpenSpace(space.id) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(if (space.isChannel) Icons.Filled.Campaign else Icons.Filled.Groups, contentDescription = null, tint = accent)
                                    Column(modifier = Modifier.weight(1f)) {
                                        PremiumNameRow(
                                            name = space.name + when {
                                                isExpired -> " (منتهي)"
                                                space.suspended -> " (موقوف)"
                                                else -> ""
                                            },
                                            isVerified = space.isVerifiedActive(),
                                            statusEmoji = if (space.isVerifiedActive()) space.verifiedEmoji else "",
                                            badgeSize = 15.dp,
                                        )
                                        Text(
                                            text = buildString {
                                                append("المالك: ${space.ownerName} • ${space.memberCount} عضو")
                                                if (space.isVerifiedActive() && space.remainingVerificationDays() > 0) {
                                                    append(" • متبقي ${space.remainingVerificationDays()}ي")
                                                }
                                                if (space.username.isNotBlank()) append(" • @${space.username}")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = {
                                        if (space.isVerifiedActive()) {
                                            onRevokeVerification(SocialConstants.TARGET_SPACE, space.id, false)
                                        } else {
                                            onGrantManualVerification(SocialConstants.TARGET_SPACE, space.id, 30, "توثيق مالك — شهر", "✅")
                                        }
                                    }) {
                                        Icon(
                                            imageVector = Icons.Filled.Verified,
                                            contentDescription = if (space.isVerifiedActive()) "إلغاء التوثيق" else "توثيق 30 يوم",
                                            tint = if (space.isVerifiedActive()) Color(0xFF0284C7) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { onToggleSpaceSuspended(space.id, !space.suspended) }) {
                                        Icon(
                                            imageVector = if (space.suspended) Icons.Filled.PlayCircle else Icons.Filled.PauseCircle,
                                            contentDescription = if (space.suspended) "إعادة تفعيل" else "إيقاف مؤقت",
                                            tint = if (space.suspended) WhatsAppEmerald else Color(0xFFB45309),
                                        )
                                    }
                                    IconButton(onClick = { pendingDeleteSpace = space }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف نهائي", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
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

            // Direct chats (filtered live by hubSearchQuery)
            if (subFilter == 0 || subFilter == 1) {
                if (visibleDirectChats.isNotEmpty()) {
                    item(key = "dm_header") {
                        Text(
                            text = "المحادثات الخاصة (${visibleDirectChats.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                    items(visibleDirectChats, key = { "dm_${it.id}" }) { chat ->
                        DirectChatRowCard(
                            chat = chat,
                            myUid = currentUserId,
                            isBlocked = chat.otherUserId(currentUserId) in blockedUidSet,
                            onClick = { onOpenDirectChat(chat) },
                        )
                    }
                } else if (subFilter == 1) {
                    item(key = "dm_empty") {
                        SocialEmptyCard(
                            icon = Icons.Filled.Forum,
                            title = "لا توجد محادثات خاصة بعد",
                            subtitle = "أضف صديقاً باليوزرنيم @ أو بكود الصداقة وابدأ المراسلة بالصور والملفات والصوت.",
                            actionLabel = "إضافة صديق",
                            onAction = { showAddFriendDialog = true },
                        )
                    }
                }
            }

            // Groups & Channels joined by user (filtered live by hubSearchQuery)
            if (subFilter in listOf(0, 2, 3)) {
                if (spacesToShow.isNotEmpty()) {
                    item(key = "spaces_header") {
                        Text(
                            text = when (subFilter) {
                                2 -> "جروباتي (${spacesToShow.size})"
                                3 -> "قنواتي (${spacesToShow.size})"
                                else -> "الجروبات والقنوات (${spacesToShow.size})"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.secondary,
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
                                    SocialConstants.inviteShareText(space.name, space.kind, space.inviteCode, space.username),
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
                            subtitle = if (subFilter == 3) "أنشئ قناة بنظام تلجرام مع ملفات وصور وصوت وتصويتات ومعرّف @خاص." else "أنشئ جروب مذاكرة مع أصحابك بوضع بطيء ومشرفين وحظر ورابط دعوة.",
                            actionLabel = if (subFilter == 3) "إنشاء قناة" else "إنشاء جروب",
                            onAction = {
                                createInitialKind = if (subFilter == 3) SocialConstants.KIND_CHANNEL else SocialConstants.KIND_GROUP
                                showCreateDialog = true
                            },
                        )
                    }
                }
            }

            // Discover public channels & groups (filtered live)
            if (subFilter in listOf(0, 2, 3) && discoverSpaces.isNotEmpty()) {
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
                    items(filteredDiscover.take(20), key = { "disc_${it.id}" }) { space ->
                        SocialSpaceRowCard(
                            space = space,
                            isMember = false,
                            onOpen = { onOpenSpace(space.id) },
                            onShareInvite = {
                                shareText(
                                    SocialConstants.inviteShareText(space.name, space.kind, space.inviteCode, space.username),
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
                if (acceptedFriends.isEmpty() && incomingPending.isEmpty() && outgoingPending.isEmpty() && suggestedFriends.isEmpty()) {
                    item(key = "friends_empty") {
                        SocialEmptyCard(
                            icon = Icons.Filled.PersonAdd,
                            title = "قائمة أصدقائك فارغة",
                            subtitle = "شارك اليوزرنيم @ أو كود الصداقة وأضف زملاءك للمراسلة الخاصة بأمان.",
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
                        val dir = directoryByUid[otherUid]
                        val otherName = dir?.displayName?.ifBlank { req.otherName(currentUserId) } ?: req.otherName(currentUserId)
                        val otherTrack = dir?.studentTrack?.ifBlank { req.otherTrack(currentUserId) } ?: req.otherTrack(currentUserId)
                        val otherHandle = dir?.username.orEmpty()
                        val isPrivate = dir?.allowDirectMessages == false
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedFriendProfileTarget = MemberProfileTarget(
                                        userId = otherUid,
                                        displayName = otherName,
                                        studentTrack = otherTrack,
                                        username = otherHandle,
                                        isVerified = dir?.isVerifiedActive() == true,
                                        isOwnerAccount = dir?.isOwnerAccount == true,
                                        statusEmoji = dir?.effectiveStatusEmoji.orEmpty(),
                                        premiumTheme = dir?.premiumTheme.orEmpty(),
                                    )
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AuthorAvatarCircle(name = otherName, size = 44.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    PremiumNameRow(
                                        name = otherName,
                                        isOwner = dir?.isOwnerAccount == true,
                                        isVerified = dir?.isVerifiedActive() == true,
                                        statusEmoji = dir?.effectiveStatusEmoji.orEmpty(),
                                        textColor = MaterialTheme.colorScheme.onSurface,
                                        badgeSize = 15.dp,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = if (otherHandle.isNotBlank()) "@$otherHandle • ${otherTrack.ifBlank { "بكالوريا" }}" else otherTrack.ifBlank { "طالب بكالوريا" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (isPrivate) {
                                            Icon(Icons.Filled.Lock, contentDescription = "حساب خاص", tint = Color(0xFFD97706), modifier = Modifier.size(12.dp))
                                        }
                                    }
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
                                IconButton(onClick = { onBlockUser(otherUid, otherName, otherHandle, otherTrack) }) {
                                    Icon(Icons.Filled.Block, contentDescription = "حظر", tint = Color(0xFFB45309), modifier = Modifier.size(20.dp))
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
                if (suggestedFriends.isNotEmpty()) {
                    item(key = "friend_suggestions_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "مقترحات الأصدقاء (${suggestedFriends.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = ChannelViolet,
                                modifier = Modifier.testTag("friend_suggestions_header"),
                            )
                            TextButton(onClick = { showAddFriendDialog = true }) {
                                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("بحث")
                            }
                        }
                    }
                    items(suggestedFriends, key = { "sug_${it.userId}" }) { user ->
                        val isPrivate = !user.allowDirectMessages
                        val sameTrack = user.studentTrack.equals(myTrack, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (sameTrack) ChannelViolet.copy(alpha = 0.3f) else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("suggested_friend_card_${user.userId}")
                                .clickable {
                                    selectedFriendProfileTarget = MemberProfileTarget(
                                        userId = user.userId,
                                        displayName = user.displayName,
                                        studentTrack = user.studentTrack,
                                        username = user.username,
                                        isVerified = user.isVerifiedActive(),
                                        isOwnerAccount = user.isOwnerAccount,
                                        statusEmoji = user.effectiveStatusEmoji,
                                        premiumTheme = user.premiumTheme,
                                    )
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AuthorAvatarCircle(name = user.displayName, size = 44.dp)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    PremiumNameRow(
                                        name = user.displayName,
                                        isOwner = user.isOwnerAccount,
                                        isVerified = user.isVerifiedActive(),
                                        statusEmoji = user.effectiveStatusEmoji,
                                        textColor = MaterialTheme.colorScheme.onSurface,
                                        badgeSize = 15.dp,
                                    )
                                    Text(
                                        text = buildString {
                                            if (user.username.isNotBlank()) append("@${user.username} • ")
                                            append(user.studentTrack.ifBlank { "طالب بكالوريا" })
                                            if (sameTrack) append(" • نفس شعبتك")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (isPrivate) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(12.dp))
                                            Text(
                                                "حساب خاص • الأصدقاء فقط",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFD97706),
                                            )
                                        }
                                    }
                                }
                                Button(
                                    onClick = { onSendFriendRequest(user.userId, user.displayName, user.studentTrack) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ChannelViolet),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("إضافة", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            if (subFilter == 0 && directChats.isEmpty() && mySpaces.isEmpty() && discoverSpaces.isEmpty() && directChatsState is UiState.Success && mySpacesState is UiState.Success) {
                item(key = "social_welcome_empty") {
                    SocialEmptyCard(
                        icon = Icons.Filled.Groups,
                        title = "ابدأ قنواتك وجروباتك بنظام تلجرام",
                        subtitle = "أنشئ قناة بنشر ملفات وصور وصوت وتصويتات، أو جروب بوضع بطيء ومشرفين وحظر ورابط دعوة!",
                        actionLabel = "إنشاء جروب أو قناة",
                        onAction = { showCreateDialog = true },
                    )
                }
            }
        }
    }

    // Confirm delete space (for Owner super-tab)
    pendingDeleteSpace?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSpace = null },
            title = { Text("حذف نهائي؟", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف «${target.name}» ورابط الدعوة والمعرّف الخاص به نهائياً.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSpace(target)
                        pendingDeleteSpace = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("حذف نهائياً") }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteSpace = null }) { Text("إلغاء") } },
        )
    }

    // Full-screen Direct Chat Overlay
    if (activeDirectChat != null) {
        val otherUid = activeDirectChat.otherUserId(currentUserId)
        DirectChatOverlay(
            chat = activeDirectChat,
            currentUserId = currentUserId,
            myName = myName,
            isAppAdmin = isAdmin,
            isOtherBlocked = otherUid in blockedUidSet,
            messagesState = activeDirectMessagesState,
            blobRepository = blobRepository,
            autoDownloadMedia = autoDownloadMedia,
            onOpenSettings = onOpenSettings,
            onBack = { onOpenDirectChat(null) },
            onSend = { text, reply, att -> onSendDirectMessage(activeDirectChat, text, reply, att) },
            onSendSticker = { sticker, reply -> onSendDirectSticker(activeDirectChat, sticker, reply) },
            onToggleReaction = { msgId, emoji -> onToggleDirectReaction(activeDirectChat.id, msgId, emoji) },
            onMarkRead = { readAtMs -> onMarkDirectChatRead(activeDirectChat.id, readAtMs) },
            onEdit = { msgId, newText -> onEditDirectMessage(activeDirectChat.id, msgId, newText) },
            onDelete = { msgId -> onDeleteDirectMessage(activeDirectChat.id, msgId) },
            onBlockToggle = { block, uid, name, track ->
                if (block) onBlockUser(uid, name, "", track) else onUnblockUser(uid, name)
            },
            onReportUser = { uid, name, reason ->
                onReport("USER", uid, null, uid, name, "بلاغ من محادثة خاصة", reason)
            },
            onNotify = onNotify,
            otherDirectoryUser = directoryByUid[otherUid],
            friendRequest = requestsByOtherUid[otherUid],
            onSendFriendRequest = onSendFriendRequest,
            onRespondFriendRequest = onRespondFriendRequest,
            onOpenInviteCode = { code ->
                onOpenDirectChat(null)
                joinInput = code
                showJoinDialog = true
                onLookupInvite(code)
            },
        )
    }

    // Full-screen Group / Channel Overlay
    if (activeSpace != null) {
        SocialSpaceChatOverlay(
            space = activeSpace,
            currentUserId = currentUserId,
            isAppAdmin = isAdmin,
            messagesState = activeSpaceMessagesState,
            blobRepository = blobRepository,
            autoDownloadMedia = autoDownloadMedia,
            onOpenSettings = onOpenSettings,
            onBack = { onOpenSpace(null) },
            onSend = { text, reply, att -> onSendSpaceMessage(activeSpace, text, reply, att) },
            onCreatePoll = { q, opts -> onCreatePoll(activeSpace, q, opts) },
            onVotePoll = { msgId, idx -> onVotePoll(activeSpace.id, msgId, idx) },
            onToggleReaction = { msg, emoji -> onToggleReaction(activeSpace.id, msg, emoji) },
            onToggleLike = { msg -> onToggleSpaceLike(activeSpace.id, msg) },
            onTogglePin = { msg -> onToggleSpacePin(activeSpace.id, msg) },
            onEditMessage = { msgId, newText -> onEditSpaceMessage(activeSpace.id, msgId, newText) },
            onDeleteMessage = { msgId -> onDeleteSpaceMessage(activeSpace.id, msgId) },
            onMarkViewed = { msgId -> onMarkMessageViewed(activeSpace.id, msgId) },
            onJoin = { onJoinPublicSpace(activeSpace) },
            onLeave = { onLeaveSpace(activeSpace) },
            onUpdateSettings = { name, desc, uname, adminsOnly, inviteEnabled, publicSpace, slow ->
                onUpdateSpaceSettings(activeSpace, name, desc, uname, adminsOnly, inviteEnabled, publicSpace, slow)
            },
            onPromoteAdmin = { uid, name -> onPromoteSpaceAdmin(activeSpace, uid, name) },
            onDemoteAdmin = { uid, name -> onDemoteSpaceAdmin(activeSpace, uid, name) },
            onKickMember = { uid, name -> onKickSpaceMember(activeSpace, uid, name) },
            onBanMember = { uid, name -> onBanSpaceMember(activeSpace, uid, name) },
            onUnbanMember = { uid -> onUnbanSpaceMember(activeSpace, uid) },
            onToggleSuspended = { suspended -> onToggleSpaceSuspended(activeSpace.id, suspended) },
            onRegenerateInvite = { onRegenerateInvite(activeSpace) },
            onDeleteSpace = { onDeleteSpace(activeSpace) },
            onAddFriendOrMessage = { targetUid, targetName, targetTrack ->
                onOpenSpace(null)
                onStartDirectChat(targetUid, targetName, targetTrack)
            },
            onBlockUser = { targetUid, targetName, targetTrack ->
                onBlockUser(targetUid, targetName, "", targetTrack)
            },
            onReport = onReport,
            onShareInvite = {
                shareText(
                    SocialConstants.inviteShareText(activeSpace.name, activeSpace.kind, activeSpace.inviteCode, activeSpace.username),
                    "مشاركة رابط الدعوة",
                )
            },
            onNotify = onNotify,
            appeals = activeSpaceAppeals,
            onToggleSpamBot = { enabled -> onToggleSpamBot(activeSpace.id, enabled) },
            onSendBotMessage = { botText -> onSendBotMessage(activeSpace, botText) },
            onSubmitSpamBotAppeal = { appealType, reason -> onSubmitSpamBotAppeal(activeSpace, appealType, reason) },
            onResolveSpamBotAppeal = { appeal, approve -> onResolveSpamBotAppeal(appeal, activeSpace, approve) },
            onRestoreAllBanned = { onRestoreAllBanned(activeSpace, activeSpaceAppeals) },
            onRequestVerification = {
                verifyInitialSpace = activeSpace
                showVerificationDialog = true
            },
            directoryUsers = directoryUsers,
            friendRequests = requests,
            blockedUidSet = blockedUidSet,
            onSendFriendRequest = onSendFriendRequest,
            onRespondFriendRequest = onRespondFriendRequest,
            onRemoveFriendship = onRemoveFriendship,
            onUnblockUser = onUnblockUser,
            onMuteMember = { uid, name -> onMuteSpaceMember(activeSpace, uid, name) },
            onUnmuteMember = { uid, name -> onUnmuteSpaceMember(activeSpace, uid, name) },
            onLockAccountGlobally = onLockAccountGlobally,
            onOpenInviteCode = { code ->
                onOpenSpace(null)
                joinInput = code
                showJoinDialog = true
                onLookupInvite(code)
            },
            onOpenGlobalSpamBot = {
                onOpenSpace(null)
                onOpenGlobalSpamBot()
            },
        )
    }

    selectedFriendProfileTarget?.let { member ->
        SocialMemberProfileDialog(
            target = member,
            directoryUser = directoryByUid[member.userId],
            friendRequest = requestsByOtherUid[member.userId],
            currentUserId = currentUserId,
            isAppAdmin = isAdmin,
            isBlocked = member.userId in blockedUidSet,
            onDismiss = { selectedFriendProfileTarget = null },
            onStartDirectChat = {
                val dir = directoryByUid[member.userId]
                onStartDirectChat(
                    member.userId,
                    dir?.displayName?.ifBlank { member.displayName } ?: member.displayName,
                    dir?.studentTrack?.ifBlank { member.studentTrack } ?: member.studentTrack,
                )
            },
            onSendFriendRequest = {
                val dir = directoryByUid[member.userId]
                onSendFriendRequest(
                    member.userId,
                    dir?.displayName?.ifBlank { member.displayName } ?: member.displayName,
                    dir?.studentTrack?.ifBlank { member.studentTrack } ?: member.studentTrack,
                )
            },
            onRespondFriendRequest = onRespondFriendRequest,
            onRemoveFriendship = onRemoveFriendship,
            onToggleBlock = { block ->
                val dir = directoryByUid[member.userId]
                val name = dir?.displayName?.ifBlank { member.displayName } ?: member.displayName
                val track = dir?.studentTrack?.ifBlank { member.studentTrack } ?: member.studentTrack
                if (block) onBlockUser(member.userId, name, dir?.username.orEmpty(), track) else onUnblockUser(member.userId, name)
            },
            onReport = { reportingProfileMember = member },
            onLockAccountGlobally = onLockAccountGlobally?.let { cb ->
                { lock ->
                    val dir = directoryByUid[member.userId]
                    val name = dir?.displayName?.ifBlank { member.displayName } ?: member.displayName
                    cb(member.userId, name, lock)
                }
            },
        )
    }

    reportingProfileMember?.let { member ->
        SocialReportDialog(
            title = "إبلاغ عن ${member.displayName}",
            onDismiss = { reportingProfileMember = null },
            onSubmit = { reason ->
                onReport("USER", member.userId, null, member.userId, member.displayName, "بلاغ من صفحة الأصدقاء", reason)
                reportingProfileMember = null
            },
        )
    }

    if (showPremiumStyleDialog) {
        PremiumStylePickerDialog(
            currentThemeKey = myTheme.key,
            currentEmoji = myEmoji,
            canCustomize = isMeVerified,
            onDismiss = { showPremiumStyleDialog = false },
            onSave = { themeKey, emoji ->
                onSavePremiumStyle(themeKey, emoji)
                showPremiumStyleDialog = false
            },
            onOpenVerification = {
                verifyInitialSpace = null
                showVerificationDialog = true
            },
        )
    }

    if (showVerificationDialog) {
        VerificationPaymentDialog(
            currentUserId = currentUserId,
            myName = myName,
            ownedSpaces = ownedSpaces,
            initialTargetSpace = verifyInitialSpace,
            paymentInstructions = paymentInstructions,
            onDismiss = { showVerificationDialog = false },
            onSubmit = { targetType, targetId, targetName, plan, method, ref, receipt, notes ->
                onSubmitVerification(targetType, targetId, targetName, plan, method, ref, receipt, notes)
                showVerificationDialog = false
            },
        )
    }

    // Dialog: Username, Privacy & Blocked Users
    if (showUsernamePrivacyDialog) {
        UsernameAndPrivacyDialog(
            myDirectory = myDirectory,
            blockedUsers = blockedUsers,
            onDismiss = { showUsernamePrivacyDialog = false },
            onClaimUsername = onClaimUsername,
            onSavePrivacy = { allowSearch, allowDm, bio ->
                onSavePrivacy(allowSearch, allowDm, bio)
                showUsernamePrivacyDialog = false
            },
            onUnblock = onUnblockUser,
        )
    }

    // Dialog: Create Group / Channel
    if (showCreateDialog) {
        CreateSpaceDialog(
            initialKind = createInitialKind,
            onDismiss = { showCreateDialog = false },
            onCreate = { kind, name, desc, subj, uname, pub, adminsOnly, slow ->
                onCreateSpace(kind, name, desc, subj, uname, pub, adminsOnly, slow)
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
                                    if (inv.username.isNotBlank()) {
                                        Text("@${inv.username}", style = MaterialTheme.typography.labelSmall, color = ChannelViolet)
                                    }
                                    if (inv.description.isNotBlank()) {
                                        Text(inv.description, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                    }
                                    Text("${inv.memberCount} عضو", style = MaterialTheme.typography.labelSmall, color = WhatsAppEmerald)
                                }
                            }
                        }
                        is UiState.Error -> Text(lookup.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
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
                ) { Text("انضمام الآن", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showJoinDialog = false
                    onClearInviteLookup()
                }) { Text("إلغاء") }
            },
        )
    }

    // Dialog: Add Friend / Global Search by @username, Code, or Directory
    if (showAddFriendDialog) {
        val filteredDir = remember(directoryUsers, directorySearch, blockedUidSet) {
            val q = directorySearch.trim()
            directoryUsers
                .filter { it.allowSearchByUsername && it.userId !in blockedUidSet }
                .filter {
                    q.isEmpty() ||
                        it.displayName.contains(q, ignoreCase = true) ||
                        it.username.contains(q, ignoreCase = true) ||
                        it.friendCode.contains(q, ignoreCase = true) ||
                        it.studentTrack.contains(q, ignoreCase = true)
                }
                .take(20)
        }
        AlertDialog(
            onDismissRequest = {
                showAddFriendDialog = false
                onClearFriendLookup()
                onClearUsernameLookup()
            },
            title = { Text("بحث عالمي وإضافة صديق", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Search by @username (Users OR Channels/Groups!)
                    OutlinedTextField(
                        value = usernameSearchInput,
                        onValueChange = { usernameSearchInput = SocialConstants.normalizeUsername(it) },
                        label = { Text("ابحث باليوزرنيم (طالب أو قناة)") },
                        prefix = { Text("@") },
                        leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("username_search_input"),
                    )
                    Button(
                        onClick = { onLookupUsername(usernameSearchInput) },
                        enabled = SocialConstants.isValidUsername(usernameSearchInput) && usernameLookupState !is UiState.Loading,
                        colors = ButtonDefaults.buttonColors(containerColor = ChannelViolet),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) { Text("بحث بـ @username") }
                    when (val lookup = usernameLookupState) {
                        is UiState.Success -> {
                            val rec = lookup.data
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ChannelViolet.copy(alpha = 0.1f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    AuthorAvatarCircle(name = rec.displayName, size = 34.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rec.displayName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "@${rec.handle} • " + if (rec.targetType == SocialConstants.TARGET_SPACE) (if (rec.kind == SocialConstants.KIND_CHANNEL) "قناة" else "جروب") else rec.studentTrack,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                    TextButton(onClick = {
                                        showAddFriendDialog = false
                                        onClearUsernameLookup()
                                        if (rec.targetType == SocialConstants.TARGET_SPACE && rec.spaceId.isNotBlank()) {
                                            onOpenSpace(rec.spaceId)
                                        } else {
                                            onSendFriendRequest(rec.userId, rec.displayName, rec.studentTrack)
                                        }
                                    }) {
                                        Text(if (rec.targetType == SocialConstants.TARGET_SPACE) "فتح" else "إضافة", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        is UiState.Error -> Text(lookup.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        else -> Unit
                    }

                    // Search by Friend Code
                    OutlinedTextField(
                        value = friendCodeInput,
                        onValueChange = { friendCodeInput = it.uppercase() },
                        label = { Text("أو كود الصداقة") },
                        placeholder = { Text("مثال: BAC-4K9M2Q") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("friend_code_input"),
                    )
                    OutlinedButton(
                        onClick = { onLookupFriendCode(friendCodeInput) },
                        enabled = friendCodeInput.trim().length >= 5 && friendLookupState !is UiState.Loading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) { Text("بحث بالكود") }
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
                                    TextButton(onClick = {
                                        onSendFriendRequest(found.userId, found.displayName, found.studentTrack)
                                        friendCodeInput = ""
                                    }) { Text("إضافة", fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                        is UiState.Error -> Text(lookup.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        else -> Unit
                    }

                    // Directory Search
                    OutlinedTextField(
                        value = directorySearch,
                        onValueChange = { directorySearch = it },
                        label = { Text("تصفية دليل الطلاب بالاسم") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    filteredDir.take(8).forEach { user ->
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
                                    Text(
                                        text = if (user.username.isNotBlank()) "@${user.username} • ${user.studentTrack}" else "${user.studentTrack} • ${user.friendCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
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
            },
            confirmButton = {
                TextButton(onClick = {
                    showAddFriendDialog = false
                    onClearFriendLookup()
                    onClearUsernameLookup()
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
            modifier = Modifier.padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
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
    isBlocked: Boolean,
    onClick: () -> Unit,
) {
    val name = chat.otherName(myUid)
    val track = chat.otherTrack(myUid)
    val preview = if (isBlocked) "مستخدم محظور" else chat.lastMessageText.ifBlank { "اضغط لبدء المحادثة الخاصة…" }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (isBlocked) MaterialTheme.colorScheme.error.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
        ),
        modifier = Modifier.fillMaxWidth().testTag("dm_row_${chat.id}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            if (isBlocked) listOf(MaterialTheme.colorScheme.error.copy(alpha = 0.5f), MaterialTheme.colorScheme.error.copy(alpha = 0.25f))
                            else listOf(ChannelViolet.copy(alpha = 0.7f), WhatsAppEmerald.copy(alpha = 0.7f)),
                        ),
                    )
                    .padding(2.dp),
                contentAlignment = Alignment.Center,
            ) {
                AuthorAvatarCircle(name = name, size = 48.dp)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = chat.lastMessageAt?.let { formatArabicRelativeTime(it) }.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isBlocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                val lastTimeMs = chat.lastMessageAt?.toDate()?.time ?: 0L
                val isLastMine = chat.lastMessageSenderId == myUid && chat.lastMessageText.isNotBlank()
                val myLastRead = chat.lastReadBy[myUid] ?: 0L
                val isUnread = !isBlocked && chat.lastMessageSenderId.isNotBlank() && chat.lastMessageSenderId != myUid && lastTimeMs > myLastRead
                val receiptStatus = when {
                    !isLastMine -> null
                    chat.isMessageSeenByOther(myUid, lastTimeMs) -> com.example.ui.components.ReceiptStatus.SEEN
                    chat.isMessageDeliveredToOther(myUid, lastTimeMs) -> com.example.ui.components.ReceiptStatus.DELIVERED
                    else -> com.example.ui.components.ReceiptStatus.SENT
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (receiptStatus != null) {
                        com.example.ui.components.ReadReceiptTicks(
                            status = receiptStatus,
                            onDarkBackground = false,
                            size = 15.dp,
                        )
                    }
                    Text(
                        text = preview,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Normal,
                        color = when {
                            isBlocked -> MaterialTheme.colorScheme.error
                            isUnread -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isUnread) {
                        Surface(
                            shape = CircleShape,
                            color = WhatsAppEmerald,
                            modifier = Modifier.size(10.dp),
                        ) {}
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = WhatsAppEmerald.copy(alpha = 0.12f),
                    ) {
                        Text(
                            text = if (track.isNotBlank()) "خاص • $track" else "محادثة خاصة",
                            style = MaterialTheme.typography.labelSmall,
                            color = WhatsAppEmerald,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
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
    val isExpired = space.isSubscriptionExpired()
    val isVerified = space.isVerifiedActive()
    val accent = when {
        space.suspended || isExpired -> MaterialTheme.colorScheme.error
        space.isChannel -> ChannelViolet
        else -> WhatsAppEmerald
    }
    val avatarGradient = when {
        space.suspended || isExpired -> listOf(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.error.copy(alpha = 0.7f))
        space.isChannel -> listOf(Color(0xFF4F46E5), Color(0xFF8B5CF6))
        else -> listOf(Color(0xFF00A896), Color(0xFF06B6D4))
    }
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (isVerified) 4.dp else 2.dp,
        border = BorderStroke(
            width = if (isVerified) 1.5.dp else 1.dp,
            color = if (isVerified) Color(0xFF0284C7).copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
        ),
        modifier = Modifier.fillMaxWidth().testTag("space_row_${space.id}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(avatarGradient)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (space.isChannel) Icons.Filled.Campaign else Icons.Filled.Groups,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(25.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PremiumNameRow(
                        name = space.name,
                        isVerified = isVerified,
                        statusEmoji = if (isVerified) space.verifiedEmoji else "",
                        badgeSize = 15.dp,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Surface(shape = RoundedCornerShape(8.dp), color = accent.copy(alpha = 0.13f)) {
                        Text(
                            text = when {
                                isExpired -> "منتهي"
                                space.suspended -> "موقوف"
                                space.isChannel -> "قناة"
                                else -> "جروب"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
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
                    text = buildString {
                        append("${space.memberCount} عضو")
                        if (isVerified && space.remainingVerificationDays() > 0) {
                            append(" • موثّق (${space.remainingVerificationDays()}ي)")
                        }
                        if (space.username.isNotBlank()) append(" • @${space.username}")
                        else append(" • ${space.inviteCode}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (isMember) {
                Surface(
                    onClick = onShareInvite,
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.11f),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Share, contentDescription = "مشاركة رابط الدعوة", tint = accent, modifier = Modifier.size(19.dp))
                    }
                }
            } else {
                Button(
                    onClick = onJoin,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(48.dp),
                ) { Text("انضم", fontWeight = FontWeight.Bold) }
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
    onCreate: (kind: String, name: String, desc: String, subject: String, username: String, publicSpace: Boolean, onlyAdminsPost: Boolean, slowModeSeconds: Long) -> Unit,
) {
    var kind by remember { mutableStateOf(initialKind) }
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf(BaccalaureateDefaults.subjects.firstOrNull() ?: "عام") }
    var publicSpace by remember { mutableStateOf(initialKind == SocialConstants.KIND_CHANNEL) }
    var onlyAdminsPost by remember { mutableStateOf(initialKind == SocialConstants.KIND_CHANNEL) }
    var slowModeSec by remember { mutableLongStateOf(0L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (kind == SocialConstants.KIND_CHANNEL) "إنشاء قناة (نظام تلجرام)" else "إنشاء جروب (نظام تلجرام)", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = kind == SocialConstants.KIND_GROUP,
                        onClick = { kind = SocialConstants.KIND_GROUP; onlyAdminsPost = false },
                        label = { Text("جروب") },
                        leadingIcon = { Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                    FilterChip(
                        selected = kind == SocialConstants.KIND_CHANNEL,
                        onClick = { kind = SocialConstants.KIND_CHANNEL; onlyAdminsPost = true; publicSpace = true },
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
                    value = username,
                    onValueChange = { username = SocialConstants.normalizeUsername(it) },
                    label = { Text("معرّف عام (@username) اختياري") },
                    prefix = { Text("@") },
                    supportingText = { Text("4–24 حرف إنجليزي/أرقام/_") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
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
                        FilterChip(selected = subject == subj, onClick = { subject = subj }, label = { Text(subj) })
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("ظاهرة للجميع في الاستكشاف والبحث", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = publicSpace, onCheckedChange = { publicSpace = it })
                }
                if (kind == SocialConstants.KIND_GROUP) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("الإرسال للمشرفين فقط", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = onlyAdminsPost, onCheckedChange = { onlyAdminsPost = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(16.dp), tint = WhatsAppEmerald)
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
                } else {
                    Text(
                        text = "القناة تدعم رفع الصور، ملفات PDF، الصوت، التصويتات، عداد المشاهدات، ورابط دعوة قابل للإلغاء.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(kind, name, desc, subject, username, publicSpace, onlyAdminsPost, slowModeSec) },
                enabled = name.trim().length >= 2 && (username.isBlank() || SocialConstants.isValidUsername(username)),
                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppEmerald),
                modifier = Modifier.testTag("create_space_confirm_btn"),
            ) { Text("إنشاء وتوليد الرابط", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

private fun decodeReceiptBitmap(base64: String?): android.graphics.Bitmap? {
    if (base64.isNullOrBlank()) return null
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}
