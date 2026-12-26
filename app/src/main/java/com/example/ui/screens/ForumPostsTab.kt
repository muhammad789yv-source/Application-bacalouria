package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.DisposableEffect
import com.example.data.AccountStatus
import com.example.data.BaccalaureateDefaults
import com.example.data.FileBlobRepository
import com.example.data.ForumPost
import com.example.data.ForumReply
import com.example.data.MediaAttachment
import com.example.data.UiState
import com.example.data.UserRole
import com.example.ui.components.AuthorAvatarCircle
import com.example.ui.components.ForumAttachmentControls
import com.example.ui.components.ForumAttachmentViewer
import com.example.ui.components.SubjectChipBadge
import com.example.ui.components.formatArabicRelativeTime
import com.example.utils.VoiceNotePlayer

private enum class PostSortOrder(val labelAr: String) {
    NEWEST("الأحدث"),
    TOP_VOTED("الأكثر تصويتاً"),
    MOST_REPLIES("الأكثر رداً"),
    UNSOLVED("بدون حل"),
}

@Composable
fun ForumPostsTab(
    postsState: UiState<List<ForumPost>>,
    repliesState: UiState<List<ForumReply>>,
    currentUserId: String,
    currentStatus: AccountStatus,
    isAdmin: Boolean,
    selectedPostId: String?,
    onSelectPost: (String?) -> Unit,
    onCreatePost: (subject: String, title: String, body: String, attachment: MediaAttachment?) -> Unit,
    onUpdatePost: (postId: String, subject: String, title: String, body: String) -> Unit = { _, _, _, _ -> },
    onToggleUpvote: (ForumPost) -> Unit,
    onToggleSolved: (ForumPost) -> Unit,
    onTogglePin: (ForumPost) -> Unit,
    onDeletePost: (String) -> Unit,
    onAddReply: (postId: String, text: String, attachment: MediaAttachment?) -> Unit,
    onDeleteReply: (postId: String, replyId: String) -> Unit,
    onReportPost: (ForumPost) -> Unit,
    onReportReply: (ForumReply) -> Unit,
    onAskAiAboutPost: (ForumPost) -> Unit = {},
    onRetryPosts: () -> Unit = {},
    onRetryReplies: () -> Unit = {},
    onNotify: (String) -> Unit = {},
    blobRepository: FileBlobRepository? = null,
    autoDownloadMedia: Boolean = true,
    onOpenSettings: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val audioPlayer = remember(context) { VoiceNotePlayer(context) }
    var playingAudioKey by remember { mutableStateOf<String?>(null) }
    var selectedSubject by remember { mutableStateOf("الكل") }
    var sortOrder by remember { mutableStateOf(PostSortOrder.NEWEST) }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingPost by remember { mutableStateOf<ForumPost?>(null) }
    var pendingDeletePost by remember { mutableStateOf<ForumPost?>(null) }
    var pendingDeleteReply by remember { mutableStateOf<Pair<String, ForumReply>?>(null) }

    DisposableEffect(Unit) {
        onDispose { audioPlayer.release() }
    }

    val posts = (postsState as? UiState.Success)?.data.orEmpty()
    val filteredPosts = remember(posts, selectedSubject, sortOrder, searchQuery) {
        val bySubject = when (selectedSubject) {
            "الكل" -> posts
            "منشوراتي" -> posts.filter { it.authorId == currentUserId }
            "مثبّت" -> posts.filter { it.pinned }
            "تم الحل" -> posts.filter { it.solved }
            "بمرفقات" -> posts.filter { it.attachment != null }
            else -> posts.filter { it.subject == selectedSubject }
        }
        val q = searchQuery.trim()
        val bySearch = if (q.isEmpty()) bySubject else bySubject.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.body.contains(q, ignoreCase = true) ||
                it.authorName.contains(q, ignoreCase = true) ||
                it.subject.contains(q, ignoreCase = true)
        }
        val bySort = when (sortOrder) {
            PostSortOrder.UNSOLVED -> bySearch.filter { !it.solved }
            PostSortOrder.TOP_VOTED -> bySearch.sortedWith(
                compareByDescending<ForumPost> { it.pinned }.thenByDescending { it.upvotedBy.size },
            )
            PostSortOrder.MOST_REPLIES -> bySearch.sortedWith(
                compareByDescending<ForumPost> { it.pinned }.thenByDescending { it.replyCount },
            )
            PostSortOrder.NEWEST -> bySearch
        }
        bySort
    }
    val activePost = remember(posts, selectedPostId) {
        posts.firstOrNull { it.id == selectedPostId }
    }
    val canPost = isAdmin || currentStatus == AccountStatus.ACTIVE

    val sharePost: (ForumPost) -> Unit = { post ->
        runCatching {
            val shareText = buildString {
                appendLine("[${post.subject}] ${post.title}")
                appendLine(post.body)
                appendLine()
                append("— من منتدى تطبيق متراكم البكالوريا")
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            val chooser = Intent.createChooser(intent, "مشاركة السؤال").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.onFailure {
            onNotify("تعذر فتح نافذة المشاركة.")
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("ابحث عن سؤال، مادة، أو طالب...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "مسح البحث")
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("forum_search_input"),
            )

            // Sort chips
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(PostSortOrder.entries) { order ->
                    FilterChip(
                        selected = sortOrder == order,
                        onClick = { sortOrder = order },
                        label = { Text(order.labelAr, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            // Subject Filters
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val filters = listOf("الكل", "بمرفقات", "منشوراتي", "مثبّت", "تم الحل") + BaccalaureateDefaults.subjects
                items(filters) { f ->
                    FilterChip(
                        selected = selectedSubject == f,
                        onClick = { selectedSubject = f },
                        label = { Text(f, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            if (posts.isNotEmpty()) {
                val solvedCount = posts.count { it.solved }
                val openCount = posts.size - solvedCount
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedSubject = "الكل"
                                sortOrder = PostSortOrder.NEWEST
                            },
                    ) {
                        ForumStatMiniPill("الأسئلة: ${posts.size}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary, Modifier.fillMaxWidth())
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedSubject = "تم الحل"
                                sortOrder = PostSortOrder.NEWEST
                            },
                    ) {
                        ForumStatMiniPill("محلولة: $solvedCount", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.secondary, Modifier.fillMaxWidth())
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedSubject = "الكل"
                                sortOrder = PostSortOrder.UNSOLVED
                            },
                    ) {
                        ForumStatMiniPill("مفتوحة: $openCount", MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f), MaterialTheme.colorScheme.tertiary, Modifier.fillMaxWidth())
                    }
                }
            }

            when (postsState) {
                UiState.Loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.5.dp)
                }

                is UiState.Error -> Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                ) {
                    Text(postsState.message, color = MaterialTheme.colorScheme.error)
                    Button(
                        onClick = onRetryPosts,
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("إعادة المحاولة")
                    }
                }

                is UiState.Success -> if (filteredPosts.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            modifier = Modifier.size(48.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (searchQuery.isNotBlank() || selectedSubject != "الكل" || sortOrder != PostSortOrder.NEWEST) {
                                "لا توجد أسئلة مطابقة لبحثك أو الفلاتر الحالية"
                            } else {
                                "لا توجد أسئلة في هذا التصنيف بعد"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (searchQuery.isNotBlank() || selectedSubject != "الكل" || sortOrder != PostSortOrder.NEWEST) {
                            Spacer(modifier = Modifier.height(10.dp))
                            TextButton(
                                onClick = {
                                    searchQuery = ""
                                    selectedSubject = "الكل"
                                    sortOrder = PostSortOrder.NEWEST
                                },
                            ) {
                                Text("مسح الفلاتر وعرض الكل", fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            text = "كن أول من يطرح سؤالاً أو يشارك ملخصاً مفيداً!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (selectedSubject != "الكل" || searchQuery.isNotBlank() || sortOrder != PostSortOrder.NEWEST) {
                            Spacer(modifier = Modifier.height(10.dp))
                            TextButton(
                                onClick = {
                                    selectedSubject = "الكل"
                                    searchQuery = ""
                                    sortOrder = PostSortOrder.NEWEST
                                },
                            ) {
                                Text("مسح الفلاتر والبحث")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(filteredPosts, key = { it.id }) { post ->
                            ForumPostCard(
                                post = post,
                                currentUserId = currentUserId,
                                isAdmin = isAdmin,
                                playingAudioKey = playingAudioKey,
                                audioPlayer = audioPlayer,
                                onPlayingAudioChanged = { playingAudioKey = it },
                                onOpen = { onSelectPost(post.id) },
                                onToggleUpvote = { onToggleUpvote(post) },
                                onTogglePin = { onTogglePin(post) },
                                onAskAi = { onAskAiAboutPost(post) },
                                onEdit = { editingPost = post },
                                onShare = { sharePost(post) },
                                onDelete = { pendingDeletePost = post },
                                onReport = { onReportPost(post) },
                                onNotify = onNotify,
                                blobRepository = blobRepository,
                                autoDownloadMedia = autoDownloadMedia,
                            )
                        }
                    }
                }
            }
        }

        if (canPost) {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("سؤال جديد") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("create_forum_post_fab"),
            )
        }
    }

    if (showCreateDialog) {
        CreateForumPostDialog(
            showAttachments = true,
            blobRepository = blobRepository,
            onOpenSettings = onOpenSettings,
            onNotify = onNotify,
            onDismiss = { showCreateDialog = false },
            onSubmit = { subj, title, body, attachment ->
                onCreatePost(subj, title, body, attachment)
                showCreateDialog = false
            },
        )
    }

    editingPost?.let { postToEdit ->
        CreateForumPostDialog(
            initialSubject = postToEdit.subject,
            initialTitle = postToEdit.title,
            initialBody = postToEdit.body,
            dialogTitle = "تعديل السؤال / المشاركة",
            confirmLabel = "حفظ التعديل",
            showAttachments = false,
            onNotify = onNotify,
            onDismiss = { editingPost = null },
            onSubmit = { subj, title, body, _ ->
                onUpdatePost(postToEdit.id, subj, title, body)
                editingPost = null
            },
        )
    }

    if (activePost != null) {
        ForumPostDetailDialog(
            post = activePost,
            repliesState = repliesState,
            currentUserId = currentUserId,
            canReply = canPost,
            isAdmin = isAdmin,
            playingAudioKey = playingAudioKey,
            audioPlayer = audioPlayer,
            onPlayingAudioChanged = { playingAudioKey = it },
            onDismiss = { onSelectPost(null) },
            onToggleUpvote = { onToggleUpvote(activePost) },
            onToggleSolved = { onToggleSolved(activePost) },
            onTogglePin = { onTogglePin(activePost) },
            onEditPost = { editingPost = activePost },
            onSharePost = { sharePost(activePost) },
            onDeletePost = { pendingDeletePost = activePost },
            onAddReply = { text, attachment -> onAddReply(activePost.id, text, attachment) },
            onDeleteReply = { reply -> pendingDeleteReply = activePost.id to reply },
            onReportPost = { onReportPost(activePost) },
            onReportReply = onReportReply,
            onAskAiAboutPost = {
                onSelectPost(null)
                onAskAiAboutPost(activePost)
            },
            onRetryReplies = onRetryReplies,
            onNotify = onNotify,
            blobRepository = blobRepository,
            autoDownloadMedia = autoDownloadMedia,
            onOpenSettings = onOpenSettings,
        )
    }

    pendingDeletePost?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeletePost = null },
            icon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("حذف المنشور نهائياً؟", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف «${target.title}» وجميع الردود المرتبطة به نهائياً.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePost(target.id)
                        pendingDeletePost = null
                    },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePost = null }) { Text("إلغاء") }
            },
        )
    }

    pendingDeleteReply?.let { (postId, reply) ->
        AlertDialog(
            onDismissRequest = { pendingDeleteReply = null },
            icon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("حذف الرد؟", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف رد «${reply.authorName}» نهائياً.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteReply(postId, reply.id)
                        pendingDeleteReply = null
                    },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteReply = null }) { Text("إلغاء") }
            },
        )
    }
}

@Composable
private fun ForumStatMiniPill(
    text: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier.padding(vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = text, style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ForumPostCard(
    post: ForumPost,
    currentUserId: String,
    isAdmin: Boolean,
    playingAudioKey: String?,
    audioPlayer: VoiceNotePlayer,
    onPlayingAudioChanged: (String?) -> Unit,
    onOpen: () -> Unit,
    onToggleUpvote: () -> Unit,
    onTogglePin: () -> Unit,
    onAskAi: () -> Unit = {},
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
    onNotify: (String) -> Unit,
    blobRepository: FileBlobRepository? = null,
    autoDownloadMedia: Boolean = true,
) {
    val isUpvoted = currentUserId in post.upvotedBy
    val isMine = post.authorId == currentUserId

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (post.pinned) {
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = if (post.pinned) {
            BorderStroke(1.2.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f))
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SubjectChipBadge(subject = post.subject)
                if (post.pinned) {
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.tertiaryContainer) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(Icons.Filled.PushPin, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.tertiary)
                            Text("مثبّت", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (post.solved) {
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.secondary)
                            Text("تم الحل", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Text(
                text = post.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = post.body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            post.attachment?.let { attachment ->
                ForumAttachmentViewer(
                    attachment = attachment,
                    itemKey = "post_${post.id}",
                    playingAudioKey = playingAudioKey,
                    audioPlayer = audioPlayer,
                    onPlayingAudioChanged = onPlayingAudioChanged,
                    onNotify = onNotify,
                    blobRepository = blobRepository,
                    autoDownloadMedia = autoDownloadMedia,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AuthorAvatarCircle(name = post.authorName, size = 28.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = post.authorName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        AuthorRoleBadge(role = post.authorRoleEnum)
                    }
                    Text(
                        text = "${post.authorTrack} • ${formatArabicRelativeTime(post.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                IconButton(onClick = onAskAi) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "اسأل المعلم الذكي",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onShare) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "مشاركة السؤال",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Spacer(modifier = Modifier.weight(1f))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isUpvoted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onToggleUpvote),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = if (isUpvoted) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                            contentDescription = "تأييد",
                            tint = if (isUpvoted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = post.upvotedBy.size.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = post.replyCount.coerceAtLeast(0L).toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                if (isAdmin) {
                    IconButton(onClick = onTogglePin) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "تثبيت المنشور",
                            tint = if (post.pinned) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (isMine || isAdmin) {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "تعديل المنشور",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "حذف المنشور",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    IconButton(onClick = onReport) {
                        Icon(
                            imageVector = Icons.Filled.Flag,
                            contentDescription = "إبلاغ",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateForumPostDialog(
    initialSubject: String = BaccalaureateDefaults.subjects.first(),
    initialTitle: String = "",
    initialBody: String = "",
    dialogTitle: String = "طرح سؤال أو مشاركة جديدة",
    confirmLabel: String = "نشر في المنتدى",
    showAttachments: Boolean = true,
    blobRepository: FileBlobRepository? = null,
    onOpenSettings: (() -> Unit)? = null,
    onNotify: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onSubmit: (subject: String, title: String, body: String, attachment: MediaAttachment?) -> Unit,
) {
    var subject by remember(initialSubject) { mutableStateOf(initialSubject) }
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var body by remember(initialBody) { mutableStateOf(initialBody) }
    var pendingAttachment by remember { mutableStateOf<MediaAttachment?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BaccalaureateDefaults.subjects) { subj ->
                        FilterChip(selected = subject == subj, onClick = { subject = subj }, label = { Text(subj) })
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("عنوان السؤال / الموضوع") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("forum_post_title_input"),
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { if (it.length <= 2000) body = it },
                    label = { Text("اكتب تفاصيل سؤالك أو النصيحة...") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("forum_post_body_input"),
                    shape = RoundedCornerShape(14.dp),
                )
                if (showAttachments) {
                    ForumAttachmentControls(
                        pendingAttachment = pendingAttachment,
                        onAttachmentReady = { pendingAttachment = it },
                        onNotify = onNotify,
                        blobRepository = blobRepository,
                        onOpenSettings = onOpenSettings,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(subject, title, body, pendingAttachment) },
                enabled = title.trim().length >= 3 && (body.trim().length >= 3 || pendingAttachment != null),
                modifier = Modifier.testTag("submit_forum_post_button"),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}

@Composable
private fun ForumPostDetailDialog(
    post: ForumPost,
    repliesState: UiState<List<ForumReply>>,
    currentUserId: String,
    canReply: Boolean,
    isAdmin: Boolean,
    playingAudioKey: String?,
    audioPlayer: VoiceNotePlayer,
    onPlayingAudioChanged: (String?) -> Unit,
    onDismiss: () -> Unit,
    onToggleUpvote: () -> Unit,
    onToggleSolved: () -> Unit,
    onTogglePin: () -> Unit,
    onEditPost: () -> Unit,
    onSharePost: () -> Unit,
    onDeletePost: () -> Unit,
    onAddReply: (String, MediaAttachment?) -> Unit,
    onDeleteReply: (ForumReply) -> Unit,
    onReportPost: () -> Unit,
    onReportReply: (ForumReply) -> Unit,
    onAskAiAboutPost: () -> Unit,
    onRetryReplies: () -> Unit = {},
    onNotify: (String) -> Unit,
    blobRepository: FileBlobRepository? = null,
    autoDownloadMedia: Boolean = true,
    onOpenSettings: (() -> Unit)? = null,
) {
    var replyText by remember { mutableStateOf("") }
    var replyAttachment by remember { mutableStateOf<MediaAttachment?>(null) }
    val replies = (repliesState as? UiState.Success)?.data.orEmpty()
    val isMine = post.authorId == currentUserId
    val isUpvoted = currentUserId in post.upvotedBy

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 28.dp)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background,
            shadowElevation = 10.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubjectChipBadge(subject = post.subject)
                        if (post.solved) {
                            Text("✓ تم الحل", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "إغلاق")
                    }
                }
                HorizontalDivider()

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(post.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(post.authorName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                AuthorRoleBadge(role = post.authorRoleEnum)
                                Text("• ${post.authorTrack}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(post.body, style = MaterialTheme.typography.bodyMedium)

                            post.attachment?.let { attachment ->
                                ForumAttachmentViewer(
                                    attachment = attachment,
                                    itemKey = "detail_post_${post.id}",
                                    playingAudioKey = playingAudioKey,
                                    audioPlayer = audioPlayer,
                                    onPlayingAudioChanged = onPlayingAudioChanged,
                                    onNotify = onNotify,
                                    blobRepository = blobRepository,
                                    autoDownloadMedia = autoDownloadMedia,
                                )
                            }

                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                item {
                                    FilterChip(
                                        selected = isUpvoted,
                                        onClick = onToggleUpvote,
                                        label = { Text("مفيد (${post.upvotedBy.size})") },
                                        leadingIcon = {
                                            Icon(
                                                if (isUpvoted) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                    )
                                }
                                if (isMine || isAdmin) {
                                    item {
                                        FilterChip(
                                            selected = post.solved,
                                            onClick = onToggleSolved,
                                            label = { Text(if (post.solved) "تم الحل" else "تحديد كمُجاب") },
                                            leadingIcon = {
                                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            },
                                        )
                                    }
                                }
                                if (isAdmin) {
                                    item {
                                        IconButton(onClick = onTogglePin) {
                                            Icon(
                                                Icons.Filled.PushPin,
                                                contentDescription = "تثبيت",
                                                tint = if (post.pinned) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                                item {
                                    IconButton(onClick = onAskAiAboutPost) {
                                        Icon(Icons.Filled.AutoAwesome, contentDescription = "اسأل المعلم الذكي", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                item {
                                    IconButton(onClick = onSharePost) {
                                        Icon(Icons.Filled.Share, contentDescription = "مشاركة السؤال", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (!isMine) {
                                    item {
                                        IconButton(onClick = onReportPost) {
                                            Icon(Icons.Filled.Flag, contentDescription = "إبلاغ عن المنشور", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                if (isMine || isAdmin) {
                                    item {
                                        IconButton(onClick = onEditPost) {
                                            Icon(Icons.Filled.Edit, contentDescription = "تعديل المنشور", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    item {
                                        IconButton(onClick = onDeletePost) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف المنشور", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                            HorizontalDivider()
                            Text(
                                text = "الردود (${replies.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    when (repliesState) {
                        UiState.Loading -> item {
                            Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                            }
                        }

                        is UiState.Error -> item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = repliesState.message,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onRetryReplies) {
                                    Text("إعادة")
                                }
                            }
                        }

                        is UiState.Success -> if (replies.isEmpty()) {
                            item {
                                Text(
                                    text = "لا توجد ردود حتى الآن — ساعد زميلك بأول إجابة!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            items(replies, key = { it.id }) { reply ->
                                val isStaffReply = reply.authorRoleEnum == UserRole.OWNER || reply.authorRoleEnum == UserRole.MODERATOR
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isStaffReply) {
                                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.25f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        width = if (isStaffReply) 1.3.dp else 1.dp,
                                        color = if (isStaffReply) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            AuthorAvatarCircle(name = reply.authorName, size = 24.dp)
                                            Text(reply.authorName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                            AuthorRoleBadge(role = reply.authorRoleEnum)
                                            Text(
                                                text = formatArabicRelativeTime(reply.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Spacer(modifier = Modifier.weight(1f))
                                            if (reply.authorId == currentUserId || isAdmin) {
                                                IconButton(onClick = { onDeleteReply(reply) }) {
                                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف الرد", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                                }
                                            } else {
                                                IconButton(onClick = { onReportReply(reply) }) {
                                                    Icon(Icons.Filled.Flag, contentDescription = "إبلاغ", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                        Text(reply.text, style = MaterialTheme.typography.bodySmall)
                                        reply.attachment?.let { attachment ->
                                            ForumAttachmentViewer(
                                                attachment = attachment,
                                                itemKey = "reply_${reply.id}",
                                                playingAudioKey = playingAudioKey,
                                                audioPlayer = audioPlayer,
                                                onPlayingAudioChanged = onPlayingAudioChanged,
                                                onNotify = onNotify,
                                                blobRepository = blobRepository,
                                                autoDownloadMedia = autoDownloadMedia,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (canReply) {
                    HorizontalDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ForumAttachmentControls(
                            pendingAttachment = replyAttachment,
                            onAttachmentReady = { replyAttachment = it },
                            onNotify = onNotify,
                            blobRepository = blobRepository,
                            onOpenSettings = onOpenSettings,
                        )
                        val canSendReply = replyText.isNotBlank() || replyAttachment != null
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = replyText,
                                onValueChange = { if (it.length <= 1200) replyText = it },
                                placeholder = { Text("اكتب إجابتك أو أرفق صورة/ملف/صوت...") },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(18.dp),
                                maxLines = 3,
                            )
                            Button(
                                onClick = {
                                    onAddReply(replyText, replyAttachment)
                                    replyText = ""
                                    replyAttachment = null
                                },
                                enabled = canSendReply,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال الرد", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
