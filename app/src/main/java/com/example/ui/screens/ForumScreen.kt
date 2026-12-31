package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AccountStatus
import com.example.data.FileBlobRepository
import com.example.data.ForumPost
import com.example.data.ForumReply
import com.example.data.GroupChatMessage
import com.example.data.LiveAppConfig
import com.example.data.MediaAttachment
import com.example.data.PublicResource
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.SubjectChipBadge
import com.example.ui.theme.HeroAccentGlow
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart

private data class PendingReport(
    val targetType: String,
    val targetId: String,
    val parentPostId: String?,
    val targetAuthorId: String,
    val targetAuthorName: String,
    val targetSnippet: String,
)

@Composable
fun ForumScreen(
    profile: UserProfile?,
    liveConfig: LiveAppConfig,
    activeRoomId: String,
    messagesState: UiState<List<GroupChatMessage>>,
    postsState: UiState<List<ForumPost>>,
    repliesState: UiState<List<ForumReply>>,
    resourcesState: UiState<List<PublicResource>>,
    selectedPostId: String?,
    currentUserId: String,
    isAdmin: Boolean,
    onSelectRoom: (String) -> Unit,
    onSelectPost: (String?) -> Unit,
    onSendMessage: (roomId: String, text: String, replyTo: GroupChatMessage?, attachment: MediaAttachment?) -> Unit,
    onToggleChatLike: (GroupChatMessage) -> Unit,
    onToggleChatPin: (GroupChatMessage) -> Unit,
    onDeleteChatMessage: (String) -> Unit,
    onDeleteChatMessagesBatch: (List<GroupChatMessage>) -> Unit = {},
    onCreatePost: (subject: String, title: String, body: String, attachment: MediaAttachment?) -> Unit,
    onUpdatePost: (postId: String, subject: String, title: String, body: String) -> Unit = { _, _, _, _ -> },
    onTogglePostUpvote: (ForumPost) -> Unit,
    onTogglePostSolved: (ForumPost) -> Unit,
    onTogglePostPinned: (ForumPost) -> Unit,
    onDeletePost: (String) -> Unit,
    onAddReply: (postId: String, text: String, attachment: MediaAttachment?) -> Unit,
    onDeleteReply: (postId: String, replyId: String) -> Unit,
    onSubmitReport: (targetType: String, targetId: String, parentPostId: String?, authorId: String, authorName: String, snippet: String, reason: String) -> Unit,
    onModerateAuthor: (authorId: String, status: AccountStatus) -> Unit,
    onOpenCompetitions: () -> Unit = {},
    onAskAiAboutPost: (ForumPost) -> Unit = {},
    onRetryChat: () -> Unit = {},
    onRetryPosts: () -> Unit = {},
    onRetryReplies: () -> Unit = {},
    onNotify: (String) -> Unit,
    blobRepository: FileBlobRepository? = null,
    autoDownloadMedia: Boolean = true,
    onOpenSettings: (() -> Unit)? = null,
    onOpenAnnouncements: () -> Unit = {},
    unreadAnnouncementsCount: Int = 0,
    socialContent: (@Composable () -> Unit)? = null,
    pendingFriendRequestsCount: Int = 0,
    openSocialInitially: Boolean = false,
    onStartDirectChat: ((uid: String, name: String, track: String) -> Unit)? = null,
    onAddFriend: ((uid: String, name: String, track: String) -> Unit)? = null,
) {
    val hasSocial = socialContent != null
    var selectedTab by remember(hasSocial) {
        mutableIntStateOf(if (hasSocial && openSocialInitially) 0 else 1)
    }
    LaunchedEffect(openSocialInitially, hasSocial) {
        if (hasSocial && openSocialInitially) {
            selectedTab = 0
        }
    }
    var pendingReport by remember { mutableStateOf<PendingReport?>(null) }

    val currentStatus = profile?.accountStatusEnum ?: AccountStatus.ACTIVE
    val resources = (resourcesState as? UiState.Success)?.data.orEmpty()
    val pinnedPosts = (postsState as? UiState.Success)?.data.orEmpty().filter { it.pinned }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
        ) {
            // Gradient Header matching Royal Indigo redesign
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(HeroGradientStart, HeroGradientMid, HeroGradientEnd),
                        ),
                    )
                    .drawBehind {
                        drawCircle(
                            color = HeroAccentGlow.copy(alpha = 0.2f),
                            radius = size.width * 0.35f,
                            center = Offset(size.width * 0.1f, size.height * 0.2f),
                        )
                    }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.Groups, contentDescription = null, tint = Color.White)
                            Text(
                                text = "منتدى الطلاب والمحادثة",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (isAdmin) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.2f),
                            ) {
                                Text(
                                    text = "وضع الإدارة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = liveConfig.forumWelcomeMessage.ifBlank { "تعاون مع زملائك في البكالوريا وحلّوا الأسئلة معاً" },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f),
                    )
                }
            }

            // Compact entry strip to the verified Announcements broadcast channel
            Surface(
                onClick = onOpenAnnouncements,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.30f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Campaign,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "قناة الإعلامات الرسمية",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Icon(
                        imageVector = Icons.Filled.Verified,
                        contentDescription = "موثقة",
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    if (unreadAnnouncementsCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFFEF4444),
                        ) {
                            Text(
                                text = "${unreadAnnouncementsCount.coerceAtMost(99)} جديد",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    } else {
                        Text(
                            text = "فتح",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (!liveConfig.forumEnabled && !isAdmin) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(52.dp),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "المنتدى متوقف مؤقتاً",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "تم إيقاف المنتدى والمحادثة الجماعية مؤقتاً من لوحة تحكم المالك.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                return@Column
            }

            // Modern Pill Segmented Tab Bar
            val totalPostsCount = (postsState as? UiState.Success)?.data?.size ?: 0
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val tabItems = buildList {
                        if (hasSocial) {
                            add(
                                Triple(
                                    0,
                                    if (pendingFriendRequestsCount > 0) "القنوات ($pendingFriendRequestsCount)" else "القنوات",
                                    Icons.Filled.Chat,
                                ),
                            )
                        }
                        add(Triple(1, "الغرف", Icons.Filled.Forum))
                        add(Triple(2, if (totalPostsCount > 0) "الأسئلة ($totalPostsCount)" else "الأسئلة", Icons.Filled.QuestionAnswer))
                        add(Triple(3, "المثبّت", Icons.Filled.PushPin))
                    }
                    tabItems.forEach { (idx, label, icon) ->
                        val active = selectedTab == idx
                        Surface(
                            onClick = { selectedTab = idx },
                            shape = RoundedCornerShape(16.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = onOpenCompetitions,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = "المسابقات",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (selectedTab) {
                    0 -> socialContent?.invoke()

                    1 -> ForumGroupChatTab(
                        activeRoomId = activeRoomId,
                        messagesState = messagesState,
                        currentUserId = currentUserId,
                        currentStatus = currentStatus,
                        isAdmin = isAdmin,
                        chatLocked = liveConfig.chatLocked,
                        onSelectRoom = onSelectRoom,
                        onSendMessage = { text, replyTo, attachment -> onSendMessage(activeRoomId, text, replyTo, attachment) },
                        onToggleLike = onToggleChatLike,
                        onTogglePin = onToggleChatPin,
                        onDeleteMessage = onDeleteChatMessage,
                        onDeleteMessagesBatch = onDeleteChatMessagesBatch,
                        onReportMessage = { msg ->
                            pendingReport = PendingReport(
                                targetType = "MESSAGE",
                                targetId = msg.id,
                                parentPostId = null,
                                targetAuthorId = msg.authorId,
                                targetAuthorName = msg.authorName,
                                targetSnippet = msg.text.take(200),
                            )
                        },
                        onModerateAuthor = onModerateAuthor,
                        onRetry = onRetryChat,
                        onNotify = onNotify,
                        blobRepository = blobRepository,
                        autoDownloadMedia = autoDownloadMedia,
                        onOpenSettings = onOpenSettings,
                        onStartDirectChat = onStartDirectChat?.let { start ->
                            { uid, name, track ->
                                start(uid, name, track)
                                if (hasSocial) selectedTab = 0
                            }
                        },
                        onAddFriend = onAddFriend,
                    )

                    2 -> ForumPostsTab(
                        postsState = postsState,
                        repliesState = repliesState,
                        currentUserId = currentUserId,
                        currentStatus = currentStatus,
                        isAdmin = isAdmin,
                        selectedPostId = selectedPostId,
                        onSelectPost = onSelectPost,
                        onCreatePost = onCreatePost,
                        onUpdatePost = onUpdatePost,
                        onToggleUpvote = onTogglePostUpvote,
                        onToggleSolved = onTogglePostSolved,
                        onTogglePin = onTogglePostPinned,
                        onDeletePost = onDeletePost,
                        onAddReply = onAddReply,
                        onDeleteReply = onDeleteReply,
                        onReportPost = { post ->
                            pendingReport = PendingReport(
                                targetType = "POST",
                                targetId = post.id,
                                parentPostId = null,
                                targetAuthorId = post.authorId,
                                targetAuthorName = post.authorName,
                                targetSnippet = post.title.take(200),
                            )
                        },
                        onReportReply = { reply ->
                            pendingReport = PendingReport(
                                targetType = "REPLY",
                                targetId = reply.id,
                                parentPostId = reply.postId,
                                targetAuthorId = reply.authorId,
                                targetAuthorName = reply.authorName,
                                targetSnippet = reply.text.take(200),
                            )
                        },
                        onAskAiAboutPost = onAskAiAboutPost,
                        onRetryPosts = onRetryPosts,
                        onRetryReplies = onRetryReplies,
                        onNotify = onNotify,
                        blobRepository = blobRepository,
                        autoDownloadMedia = autoDownloadMedia,
                        onOpenSettings = onOpenSettings,
                    )

                    else -> ForumHighlightsTab(
                        liveConfig = liveConfig,
                        pinnedPosts = pinnedPosts,
                        resources = resources,
                        onOpenPost = { postId ->
                            onSelectPost(postId)
                            selectedTab = 2
                        },
                    )
                }
            }
        }
    }

    pendingReport?.let { target ->
        ReportReasonDialog(
            target = target,
            onDismiss = { pendingReport = null },
            onSubmit = { reason ->
                onSubmitReport(
                    target.targetType,
                    target.targetId,
                    target.parentPostId,
                    target.targetAuthorId,
                    target.targetAuthorName,
                    target.targetSnippet,
                    reason,
                )
                pendingReport = null
            },
        )
    }
}

@Composable
private fun ForumHighlightsTab(
    liveConfig: LiveAppConfig,
    pinnedPosts: List<ForumPost>,
    resources: List<PublicResource>,
    onOpenPost: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Filled.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = liveConfig.bannerTitle.ifBlank { "بث المالك المباشر" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = liveConfig.bannerMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }

        if (pinnedPosts.isNotEmpty()) {
            item {
                Text("منشورات مثبّتة من الإدارة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(pinnedPosts, key = { it.id }) { post ->
                Card(
                    onClick = { onOpenPost(post.id) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SubjectChipBadge(subject = post.subject)
                        Text(post.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(post.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    }
                }
            }
        }

        item {
            Text("نصائح وملخصات المالك السحابية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (resources.isEmpty()) {
            item {
                Text(
                    text = "لا توجد ملخصات منشورة حالياً. ستظهر هنا فور نشرها من لوحة التحكم.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(resources, key = { it.id }) { res ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SubjectChipBadge(subject = res.subject)
                        Text(res.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(res.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportReasonDialog(
    target: PendingReport,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("الإبلاغ عن محتوى مخالف", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "الكاتب: ${target.targetAuthorName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 300) reason = it },
                    label = { Text("سبب الإبلاغ") },
                    placeholder = { Text("مثال: محتوى غير لائق أو سبام") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(reason) },
                enabled = reason.trim().length >= 3,
            ) {
                Text("إرسال البلاغ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}
