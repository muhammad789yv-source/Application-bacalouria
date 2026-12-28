package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AnnouncementCategory
import com.example.data.AnnouncementComment
import com.example.data.AnnouncementPost
import com.example.data.FileBlobRepository
import com.example.data.MediaAttachment
import com.example.data.UiState
import com.example.data.UserRole
import com.example.ui.viewmodel.AnnouncementsViewModel
import com.example.utils.buildLinkAttachment
import com.example.utils.encodeFileUriToAttachment
import com.example.utils.encodeImageUriToAttachment
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnouncementsChannelScreen(
    viewModel: AnnouncementsViewModel,
    currentUserId: String,
    currentUserName: String,
    currentUserTrack: String,
    currentUserRole: UserRole,
    isAdmin: Boolean,
    blobRepository: FileBlobRepository?,
    onNotify: (String) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val commentsState by viewModel.commentsState.collectAsStateWithLifecycle()
    val selectedPostId by viewModel.selectedPostId.collectAsStateWithLifecycle()
    val isPublishing by viewModel.isPublishing.collectAsStateWithLifecycle()

    val posts = (postsState as? UiState.Success)?.data.orEmpty()
    val pinnedPost = remember(posts) { posts.firstOrNull { it.pinned } }

    // Mark announcements seen on open and when new posts arrive while screen is open
    LaunchedEffect(posts.size) {
        viewModel.markAllSeen(context)
    }

    // Composer state (Admin/Owner only)
    var draftText by remember { mutableStateOf("") }
    var draftCategory by remember { mutableStateOf(AnnouncementCategory.UPDATE) }
    var draftPin by remember { mutableStateOf(false) }
    var draftAttachment by remember { mutableStateOf<MediaAttachment?>(null) }
    var uploadProgress by remember { mutableStateOf<Float?>(null) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var editingPost by remember { mutableStateOf<AnnouncementPost?>(null) }
    var pendingDeletePost by remember { mutableStateOf<AnnouncementPost?>(null) }
    var zoomedImage by remember { mutableStateOf<Pair<Bitmap, String>?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        uploadProgress = 0.05f
        scope.launch {
            val res = encodeImageUriToAttachment(
                context = context,
                uri = uri,
                blobRepository = blobRepository,
                onProgress = { uploadProgress = it },
            )
            uploadProgress = null
            res.onSuccess {
                draftAttachment = it
                onNotify("تم تجهيز الصورة للنشر ✅")
            }.onFailure {
                onNotify(it.localizedMessage ?: "تعذر تجهيز الصورة.")
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        uploadProgress = 0.05f
        scope.launch {
            val res = encodeFileUriToAttachment(
                context = context,
                uri = uri,
                blobRepository = blobRepository,
                onProgress = { uploadProgress = it },
            )
            uploadProgress = null
            res.onSuccess {
                draftAttachment = it
                onNotify("تم تجهيز الملف للنشر ✅")
            }.onFailure {
                onNotify(it.localizedMessage ?: "تعذر تجهيز الملف.")
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Verified WhatsApp-Channels-style Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(ChannelEmeraldDark, ChannelEmerald, ChannelEmeraldLight),
                        ),
                    )
                    .padding(horizontal = 8.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("announcements_close_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "رجوع",
                            tint = Color.White,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.Campaign,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = "الإعلامات",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                Icons.Filled.Verified,
                                contentDescription = "قناة رسمية موثقة",
                                tint = ChannelVerifiedBlue,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(
                            text = if (isAdmin) {
                                "قناة رسمية • ${posts.size} منشور • الكل مشترك تلقائياً"
                            } else {
                                "القناة الرسمية الموثقة • مشترك تلقائياً"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.18f),
                    ) {
                        Text(
                            text = if (isAdmin) "المالك" else "موثقة",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            // Pinned Announcement Banner (like WhatsApp / Telegram Channels)
            AnimatedVisibility(visible = pinnedPost != null) {
                pinnedPost?.let { pinned ->
                    Surface(
                        onClick = {
                            val idx = posts.indexOfFirst { it.id == pinned.id }
                            if (idx >= 0) {
                                scope.launch { listState.animateScrollToItem(idx) }
                            }
                        },
                        color = ChannelPinAmber.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("announcements_pinned_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                Icons.Filled.PushPin,
                                contentDescription = null,
                                tint = ChannelPinAmber,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "رسالة مثبتة • ${pinned.categoryEnum.labelAr}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ChannelPinAmber,
                                )
                                Text(
                                    text = pinned.text.ifBlank { pinned.attachmentName.orEmpty().ifBlank { "مرفق" } },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = ChannelPinAmber.copy(alpha = 0.25f))
                }
            }

            // Posts feed
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (val state = postsState) {
                    is UiState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = ChannelEmerald)
                        }
                    }

                    is UiState.Error -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(state.message, textAlign = TextAlign.Center)
                            Button(onClick = { viewModel.retry(context) }) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("إعادة المحاولة")
                            }
                        }
                    }

                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            Column(
                                modifier = Modifier.align(Alignment.Center).padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(ChannelEmerald.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.Campaign,
                                        contentDescription = null,
                                        tint = ChannelEmerald,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                                Text(
                                    text = "أهلاً بك في قناة الإعلامات الموثقة",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = if (isAdmin) {
                                        "انشر أول إعلان أو تحديث الآن وسيصل لكل الطلاب تلقائياً مع التفاعل والتعليقات."
                                    } else {
                                        "لا توجد إعلانات حالياً. ستصلك هنا جميع التحديثات والأخبار المهمة فور نشرها."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(state.data, key = { it.id }) { post ->
                                    AnnouncementPostCard(
                                        post = post,
                                        currentUserId = currentUserId,
                                        isAdmin = isAdmin,
                                        blobRepository = blobRepository,
                                        onToggleReaction = { r -> viewModel.toggleReaction(post, r) },
                                        onOpenComments = { viewModel.openComments(post.id) },
                                        onTogglePin = { viewModel.togglePinned(post) },
                                        onEdit = { editingPost = post },
                                        onDelete = { pendingDeletePost = post },
                                        onZoomImage = { bmp, title -> zoomedImage = bmp to title },
                                        onNotify = onNotify,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom area: Rich Composer for Owner/Admin OR read-only verified broadcast bar for Students
            if (isAdmin) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        uploadProgress?.let { prog ->
                            LinearProgressIndicator(
                                progress = { prog.coerceIn(0f, 1f) },
                                color = ChannelEmerald,
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp)),
                            )
                        }

                        // Category selector chips
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(AnnouncementCategory.entries) { cat ->
                                FilterChip(
                                    selected = draftCategory == cat,
                                    onClick = { draftCategory = cat },
                                    label = { Text("${cat.emoji} ${cat.labelAr}", style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }

                        // Attached media preview chip
                        draftAttachment?.let { att ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ChannelEmerald.copy(alpha = 0.1f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = if (att.type == "IMAGE") Icons.Filled.Image else Icons.Filled.AttachFile,
                                        contentDescription = null,
                                        tint = ChannelEmerald,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = att.name.ifBlank { "مرفق جاهز للنشر" },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = { draftAttachment = null },
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "إزالة المرفق", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        // Quick media/pin toolbar + text input + Send button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            IconButton(
                                onClick = {
                                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                enabled = !isPublishing && uploadProgress == null,
                                modifier = Modifier.testTag("announcement_pick_image_button"),
                            ) {
                                Icon(Icons.Filled.Image, contentDescription = "رفع صورة", tint = ChannelEmerald)
                            }
                            IconButton(
                                onClick = { filePicker.launch(arrayOf("*/*")) },
                                enabled = !isPublishing && uploadProgress == null,
                                modifier = Modifier.testTag("announcement_pick_file_button"),
                            ) {
                                Icon(Icons.Filled.AttachFile, contentDescription = "إرفاق ملف", tint = ChannelEmerald)
                            }
                            IconButton(
                                onClick = { showLinkDialog = true },
                                enabled = !isPublishing && uploadProgress == null,
                                modifier = Modifier.testTag("announcement_add_link_button"),
                            ) {
                                Icon(Icons.Filled.Link, contentDescription = "إضافة رابط", tint = ChannelEmerald)
                            }
                            IconButton(
                                onClick = { draftPin = !draftPin },
                                enabled = !isPublishing,
                                modifier = Modifier.testTag("announcement_pin_toggle_button"),
                            ) {
                                Icon(
                                    Icons.Filled.PushPin,
                                    contentDescription = if (draftPin) "إلغاء تثبيت" else "تثبيت الرسالة",
                                    tint = if (draftPin) ChannelPinAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = draftText,
                                onValueChange = { if (it.length <= 3000) draftText = it },
                                placeholder = { Text("اكتب إعلاناً أو تحديثاً لجميع الطلاب...") },
                                maxLines = 4,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.weight(1f).testTag("announcement_composer_input"),
                            )
                            Surface(
                                onClick = {
                                    if (isPublishing || uploadProgress != null) return@Surface
                                    viewModel.publishPost(
                                        authorName = currentUserName,
                                        authorRole = currentUserRole,
                                        category = draftCategory,
                                        text = draftText,
                                        attachment = draftAttachment,
                                        pinned = draftPin,
                                    ) { ok ->
                                        if (ok) {
                                            draftText = ""
                                            draftAttachment = null
                                            draftPin = false
                                            scope.launch { listState.animateScrollToItem(0) }
                                        }
                                    }
                                },
                                enabled = (draftText.isNotBlank() || draftAttachment != null) && !isPublishing && uploadProgress == null,
                                shape = CircleShape,
                                color = if (draftText.isNotBlank() || draftAttachment != null) ChannelEmerald else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.size(50.dp).testTag("announcement_send_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isPublishing) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    } else {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Send,
                                            contentDescription = "نشر الإعلان",
                                            tint = if (draftText.isNotBlank() || draftAttachment != null) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Verified,
                            contentDescription = null,
                            tint = ChannelVerifiedBlue,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "قناة الإعلامات الرسمية — النشر للإدارة فقط، ويمكنك التفاعل والتعليق",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }

    // Comments Bottom Sheet
    if (!selectedPostId.isNullOrBlank()) {
        val activePost = posts.firstOrNull { it.id == selectedPostId }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var commentText by remember(selectedPostId) { mutableStateOf("") }
        var sendingComment by remember { mutableStateOf(false) }

        ModalBottomSheet(
            onDismissRequest = { viewModel.openComments(null) },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 280.dp, max = 560.dp)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "التعليقات${activePost?.commentCount?.let { if (it > 0) " ($it)" else "" }.orEmpty()}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    IconButton(onClick = { viewModel.openComments(null) }) {
                        Icon(Icons.Filled.Close, contentDescription = "إغلاق التعليقات")
                    }
                }

                HorizontalDivider()

                Box(modifier = Modifier.weight(1f, fill = true).fillMaxWidth()) {
                    when (val cs = commentsState) {
                        is UiState.Loading -> {
                            CircularProgressIndicator(
                                color = ChannelEmerald,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }

                        is UiState.Error -> {
                            Text(
                                text = cs.message,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }

                        is UiState.Success -> {
                            if (cs.data.isEmpty()) {
                                Text(
                                    text = "كن أول من يعلّق برأيه على هذا الإعلان!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.Center),
                                )
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(vertical = 4.dp),
                                ) {
                                    items(cs.data, key = { it.id }) { comment ->
                                        AnnouncementCommentRow(
                                            comment = comment,
                                            canDelete = isAdmin || comment.authorId == currentUserId,
                                            onDelete = { viewModel.deleteComment(comment.postId, comment.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { if (it.length <= 1000) commentText = it },
                        placeholder = { Text("اكتب تعليقك أو رأيك...") },
                        maxLines = 3,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).testTag("announcement_comment_input"),
                    )
                    Surface(
                        onClick = {
                            val pid = selectedPostId ?: return@Surface
                            if (commentText.isBlank() || sendingComment) return@Surface
                            sendingComment = true
                            viewModel.addComment(
                                postId = pid,
                                authorName = currentUserName,
                                authorTrack = currentUserTrack,
                                authorRole = currentUserRole,
                                text = commentText,
                            ) { ok ->
                                sendingComment = false
                                if (ok) commentText = ""
                            }
                        },
                        enabled = commentText.isNotBlank() && !sendingComment,
                        shape = CircleShape,
                        color = if (commentText.isNotBlank()) ChannelEmerald else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(48.dp).testTag("announcement_comment_send_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (sendingComment) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "إرسال التعليق",
                                    tint = if (commentText.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Add Link Dialog
    if (showLinkDialog) {
        var linkTitle by remember { mutableStateOf("") }
        var linkUrl by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            title = { Text("إرفاق رابط", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = linkTitle,
                        onValueChange = { linkTitle = it },
                        label = { Text("عنوان الرابط") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = linkUrl,
                        onValueChange = { linkUrl = it },
                        label = { Text("الرابط (https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        buildLinkAttachment(linkTitle, linkUrl)
                            .onSuccess {
                                draftAttachment = it
                                showLinkDialog = false
                            }
                            .onFailure { onNotify(it.localizedMessage ?: "الرابط غير صالح.") }
                    },
                ) { Text("إضافة") }
            },
            dismissButton = {
                TextButton(onClick = { showLinkDialog = false }) { Text("إلغاء") }
            },
        )
    }

    // Edit Post Dialog (Admin only)
    editingPost?.let { post ->
        var editedText by remember(post.id) { mutableStateOf(post.text) }
        var editedCat by remember(post.id) { mutableStateOf(post.categoryEnum) }
        AlertDialog(
            onDismissRequest = { editingPost = null },
            title = { Text("تعديل الإعلان", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AnnouncementCategory.entries) { cat ->
                            FilterChip(
                                selected = editedCat == cat,
                                onClick = { editedCat = cat },
                                label = { Text("${cat.emoji} ${cat.labelAr}", style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = editedText,
                        onValueChange = { if (it.length <= 3000) editedText = it },
                        label = { Text("نص المنشور") },
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updatePost(post.id, editedText, editedCat) { ok ->
                            if (ok) editingPost = null
                        }
                    },
                ) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { editingPost = null }) { Text("إلغاء") }
            },
        )
    }

    // Delete Post Confirmation
    pendingDeletePost?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeletePost = null },
            title = { Text("حذف المنشور؟", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف هذا الإعلان من القناة نهائياً.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deletePost(target.id)
                        pendingDeletePost = null
                    },
                ) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePost = null }) { Text("إلغاء") }
            },
        )
    }

    // Full-screen pinch/double-tap zoom viewer for announcement images
    zoomedImage?.let { (bmp, title) ->
        Dialog(
            onDismissRequest = { zoomedImage = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            var scale by remember { mutableFloatStateOf(1f) }
            var offset by remember { mutableStateOf(Offset.Zero) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.2f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.5f
                                }
                            },
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = newScale
                            offset = if (newScale > 1f) offset + pan else Offset.Zero
                        }
                    },
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                )
                IconButton(
                    onClick = { zoomedImage = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "إغلاق الصورة", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun AnnouncementCommentRow(
    comment: AnnouncementComment,
    canDelete: Boolean,
    onDelete: () -> Unit,
) {
    val isOfficial = comment.authorRole == "OWNER" || comment.authorRole == "MODERATOR"
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isOfficial) ChannelEmerald.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = if (isOfficial) BorderStroke(1.dp, ChannelEmerald.copy(alpha = 0.3f)) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = comment.authorName.ifBlank { "طالب" },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isOfficial) {
                        Icon(
                            Icons.Filled.Verified,
                            contentDescription = "إدارة القناة",
                            tint = ChannelVerifiedBlue,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = "• ${formatAnnouncementTime(comment.createdAt?.toDate())}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = comment.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (canDelete) {
                IconButton(
                    onClick = onDelete,
                ) {
                    Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = "حذف التعليق",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
