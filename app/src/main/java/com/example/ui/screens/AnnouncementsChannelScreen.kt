package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.ui.components.AquaAmbientBackdrop
import com.example.ui.components.AquaGlassCard
import com.example.ui.components.AquaGlassChip
import com.example.ui.components.AquaGlassColors
import com.example.ui.components.AquaVerifiedBadge
import com.example.ui.components.rememberAquaGlassColors
import com.example.ui.viewmodel.AnnouncementsViewModel
import com.example.utils.buildLinkAttachment
import com.example.utils.encodeFileUriToAttachment
import com.example.utils.encodeImageUriToAttachment
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AnnouncementFeedFilter(val key: String, val label: String) {
    ALL("ALL", "الكل"),
    PINNED("PINNED", "المثبتة"),
    UPDATE("UPDATE", "تحديثات"),
    IMPORTANT("IMPORTANT", "هامة"),
    CONTENT("CONTENT", "محتوى"),
    ALERT("ALERT", "تنبيهات"),
    GENERAL("GENERAL", "عام"),
}

private sealed interface AnnouncementFeedRow {
    data class DateDivider(val label: String) : AnnouncementFeedRow
    data class PostItem(val post: AnnouncementPost) : AnnouncementFeedRow
}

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

    val aqua = rememberAquaGlassColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val commentsState by viewModel.commentsState.collectAsStateWithLifecycle()
    val selectedPostId by viewModel.selectedPostId.collectAsStateWithLifecycle()
    val isPublishing by viewModel.isPublishing.collectAsStateWithLifecycle()

    val posts = (postsState as? UiState.Success)?.data.orEmpty()
    val pinnedPost = remember(posts) { posts.firstOrNull { it.pinned } }

    var activeFilter by remember { mutableStateOf(AnnouncementFeedFilter.ALL) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var highlightedPostId by remember { mutableStateOf<String?>(null) }

    val filteredPosts = remember(posts, activeFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        posts.filter { post ->
            val catOk = when (activeFilter) {
                AnnouncementFeedFilter.ALL -> true
                AnnouncementFeedFilter.PINNED -> post.pinned
                AnnouncementFeedFilter.UPDATE -> post.categoryEnum == AnnouncementCategory.UPDATE
                AnnouncementFeedFilter.IMPORTANT -> post.categoryEnum == AnnouncementCategory.IMPORTANT
                AnnouncementFeedFilter.CONTENT -> post.categoryEnum == AnnouncementCategory.CONTENT
                AnnouncementFeedFilter.ALERT -> post.categoryEnum == AnnouncementCategory.ALERT
                AnnouncementFeedFilter.GENERAL -> post.categoryEnum == AnnouncementCategory.GENERAL
            }
            val queryOk = q.isEmpty() ||
                post.text.lowercase().contains(q) ||
                post.attachmentName.orEmpty().lowercase().contains(q) ||
                post.categoryEnum.labelAr.lowercase().contains(q)
            catOk && queryOk
        }
    }

    val feedRows = remember(filteredPosts) {
        buildList<AnnouncementFeedRow> {
            var lastDateLabel: String? = null
            filteredPosts.forEach { post ->
                val dateLabel = formatAnnouncementDateBucket(post.createdAt?.toDate())
                if (dateLabel != lastDateLabel) {
                    add(AnnouncementFeedRow.DateDivider(dateLabel))
                    lastDateLabel = dateLabel
                }
                add(AnnouncementFeedRow.PostItem(post))
            }
        }
    }

    // Clear highlight glow gently after jumping to pinned post
    LaunchedEffect(highlightedPostId) {
        if (highlightedPostId != null) {
            delay(2000L)
            highlightedPostId = null
        }
    }

    // Mark announcements seen on open and when new posts arrive while screen is open
    LaunchedEffect(posts.size) {
        viewModel.markAllSeen(context)
    }

    // Admin Composer Sheet State
    var showComposerSheet by remember { mutableStateOf(false) }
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
        showComposerSheet = true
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
                onNotify("تم تجهيز الصورة للنشر")
            }.onFailure {
                onNotify(it.localizedMessage ?: "تعذر تجهيز الصورة.")
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        showComposerSheet = true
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
                onNotify("تم تجهيز الملف للنشر")
            }.onFailure {
                onNotify(it.localizedMessage ?: "تعذر تجهيز الملف.")
            }
        }
    }

    AquaAmbientBackdrop(
        colors = aqua,
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .align(Alignment.TopCenter),
            ) {
                // Floating Frosted Aquatic Channel Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AquaGlassCard(
                        colors = aqua,
                        strong = true,
                        shape = RoundedCornerShape(26.dp),
                        elevation = 10.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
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
                                        tint = aqua.inkPrimary,
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(aqua.accentOcean, aqua.accentAqua),
                                            ),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.Campaign,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp),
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
                                            color = aqua.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        AquaVerifiedBadge(size = 18.dp, tint = aqua.accentSky)
                                    }
                                    Text(
                                        text = "القناة الرسمية • ${posts.size} منشور • الكل مشترك تلقائياً",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = aqua.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        searchOpen = !searchOpen
                                        if (!searchOpen) searchQuery = ""
                                    },
                                    modifier = Modifier.testTag("announcements_search_toggle"),
                                ) {
                                    Icon(
                                        imageVector = if (searchOpen) Icons.Filled.Close else Icons.Filled.Search,
                                        contentDescription = if (searchOpen) "إغلاق البحث" else "بحث في الإعلانات",
                                        tint = aqua.accentOcean,
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = searchOpen,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut(),
                            ) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("ابحث في الإعلانات أو المرفقات...", color = aqua.inkMuted) },
                                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = aqua.accentOcean) },
                                    trailingIcon = {
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(Icons.Filled.Close, contentDescription = "مسح البحث", tint = aqua.inkMuted)
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(18.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = aqua.glassFillSubtle,
                                        unfocusedContainerColor = aqua.glassFillSubtle,
                                        focusedBorderColor = aqua.accentOcean.copy(alpha = 0.65f),
                                        unfocusedBorderColor = aqua.hairline,
                                        focusedTextColor = aqua.inkPrimary,
                                        unfocusedTextColor = aqua.inkPrimary,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp)
                                        .testTag("announcements_search_input"),
                                )
                            }
                        }
                    }

                    // Clean Translucent Category Filter Strip
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp),
                    ) {
                        items(AnnouncementFeedFilter.entries) { filter ->
                            val count = remember(posts, filter) {
                                when (filter) {
                                    AnnouncementFeedFilter.ALL -> posts.size
                                    AnnouncementFeedFilter.PINNED -> posts.count { it.pinned }
                                    AnnouncementFeedFilter.UPDATE -> posts.count { it.categoryEnum == AnnouncementCategory.UPDATE }
                                    AnnouncementFeedFilter.IMPORTANT -> posts.count { it.categoryEnum == AnnouncementCategory.IMPORTANT }
                                    AnnouncementFeedFilter.CONTENT -> posts.count { it.categoryEnum == AnnouncementCategory.CONTENT }
                                    AnnouncementFeedFilter.ALERT -> posts.count { it.categoryEnum == AnnouncementCategory.ALERT }
                                    AnnouncementFeedFilter.GENERAL -> posts.count { it.categoryEnum == AnnouncementCategory.GENERAL }
                                }
                            }
                            if (filter == AnnouncementFeedFilter.ALL || count > 0 || activeFilter == filter) {
                                val selected = activeFilter == filter
                                val chipAccent = when (filter) {
                                    AnnouncementFeedFilter.PINNED -> aqua.accentGold
                                    AnnouncementFeedFilter.IMPORTANT -> aqua.accentCoral
                                    AnnouncementFeedFilter.ALERT -> aqua.accentGold
                                    AnnouncementFeedFilter.CONTENT -> aqua.accentViolet
                                    AnnouncementFeedFilter.GENERAL -> aqua.accentAqua
                                    else -> aqua.accentOcean
                                }
                                AquaGlassChip(
                                    colors = aqua,
                                    selected = selected,
                                    accent = chipAccent,
                                    onClick = { activeFilter = filter },
                                    modifier = Modifier.testTag("announcements_filter_${filter.key}"),
                                ) {
                                    Text(
                                        text = if (count > 0 && filter != AnnouncementFeedFilter.ALL) {
                                            "${filter.label} ($count)"
                                        } else {
                                            filter.label
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (selected) chipAccent else aqua.inkSecondary,
                                    )
                                }
                            }
                        }
                    }

                    // Translucent Pinned Announcement Strip
                    AnimatedVisibility(visible = pinnedPost != null && activeFilter == AnnouncementFeedFilter.ALL) {
                        pinnedPost?.let { pinned ->
                            AquaGlassCard(
                                colors = aqua,
                                shape = RoundedCornerShape(18.dp),
                                tintColor = aqua.accentGold.copy(alpha = if (aqua.isDark) 0.16f else 0.11f),
                                rimColorOverride = aqua.accentGold.copy(alpha = 0.55f),
                                borderWidth = 1.dp,
                                elevation = 4.dp,
                                onClick = {
                                    val idx = feedRows.indexOfFirst {
                                        it is AnnouncementFeedRow.PostItem && it.post.id == pinned.id
                                    }
                                    highlightedPostId = pinned.id
                                    if (idx >= 0) {
                                        scope.launch { listState.animateScrollToItem(idx) }
                                    }
                                },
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
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(aqua.accentGold.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Filled.PushPin,
                                            contentDescription = null,
                                            tint = aqua.accentGold,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "مثبتة • ${pinned.categoryEnum.labelAr}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = aqua.accentGold,
                                        )
                                        Text(
                                            text = pinned.text.ifBlank { pinned.attachmentName.orEmpty().ifBlank { "مرفق" } },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = aqua.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = "انتقال",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = aqua.accentGold,
                                    )
                                }
                            }
                        }
                    }
                }

                // Channel Feed
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (val state = postsState) {
                        is UiState.Loading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = aqua.accentOcean)
                            }
                        }

                        is UiState.Error -> {
                            AquaGlassCard(
                                colors = aqua,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(state.message, textAlign = TextAlign.Center, color = aqua.inkPrimary)
                                    Button(
                                        onClick = { viewModel.retry(context) },
                                        colors = ButtonDefaults.buttonColors(containerColor = aqua.accentOcean),
                                        shape = RoundedCornerShape(14.dp),
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("إعادة المحاولة")
                                    }
                                }
                            }
                        }

                        is UiState.Success -> {
                            if (filteredPosts.isEmpty()) {
                                AquaGlassCard(
                                    colors = aqua,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(28.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 26.dp, vertical = 28.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(aqua.accentOcean.copy(alpha = 0.22f), aqua.accentAqua.copy(alpha = 0.16f)),
                                                    ),
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                Icons.Filled.Campaign,
                                                contentDescription = null,
                                                tint = aqua.accentOcean,
                                                modifier = Modifier.size(32.dp),
                                            )
                                        }
                                        Text(
                                            text = if (posts.isEmpty()) {
                                                "أهلاً بك في قناة الإعلامات"
                                            } else {
                                                "لا توجد منشورات مطابقة"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = aqua.inkPrimary,
                                            textAlign = TextAlign.Center,
                                        )
                                        Text(
                                            text = when {
                                                posts.isNotEmpty() -> "جرّب تغيير التصنيف أو مسح نص البحث لعرض جميع الإعلانات."
                                                isAdmin -> "انشر أول إعلان أو تحديث الآن وسيصل لكل الطلاب فوراً مع التفاعل والتعليقات."
                                                else -> "ستظهر هنا كل التحديثات الرسمية والأخبار المهمة فور نشرها."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = aqua.inkMuted,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            } else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 14.dp,
                                        end = 14.dp,
                                        top = 6.dp,
                                        bottom = 24.dp,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(
                                        items = feedRows,
                                        key = { row ->
                                            when (row) {
                                                is AnnouncementFeedRow.DateDivider -> "date_${row.label}"
                                                is AnnouncementFeedRow.PostItem -> row.post.id
                                            }
                                        },
                                    ) { row ->
                                        when (row) {
                                            is AnnouncementFeedRow.DateDivider -> {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 6.dp, bottom = 2.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = aqua.glassFillStrong,
                                                        border = BorderStroke(0.9.dp, aqua.glassRimStart.copy(alpha = 0.7f)),
                                                    ) {
                                                        Text(
                                                            text = row.label,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = aqua.inkSecondary,
                                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                                                        )
                                                    }
                                                }
                                            }

                                            is AnnouncementFeedRow.PostItem -> {
                                                AnnouncementPostCard(
                                                    post = row.post,
                                                    aqua = aqua,
                                                    currentUserId = currentUserId,
                                                    isAdmin = isAdmin,
                                                    highlighted = highlightedPostId == row.post.id,
                                                    blobRepository = blobRepository,
                                                    onToggleReaction = { r -> viewModel.toggleReaction(row.post, r) },
                                                    onOpenComments = { viewModel.openComments(row.post.id) },
                                                    onTogglePin = { viewModel.togglePinned(row.post) },
                                                    onEdit = { editingPost = row.post },
                                                    onDelete = { pendingDeletePost = row.post },
                                                    onZoomImage = { bmp, title -> zoomedImage = bmp to title },
                                                    onNotify = onNotify,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Floating Frosted Dock (Admin: compact expandable composer launcher; Student: clean verified notice)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    if (isAdmin) {
                        AquaGlassCard(
                            colors = aqua,
                            strong = true,
                            shape = RoundedCornerShape(26.dp),
                            elevation = 12.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    onClick = { showComposerSheet = true },
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(aqua.accentOcean, aqua.accentAqua),
                                            ),
                                        )
                                        .testTag("announcement_open_composer_button"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        Icon(
                                            Icons.Filled.Edit,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            text = if (draftText.isNotBlank() || draftAttachment != null) {
                                                "متابعة المسودة"
                                            } else {
                                                "نشر إعلان جديد"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    enabled = !isPublishing && uploadProgress == null,
                                    modifier = Modifier.testTag("announcement_pick_image_button"),
                                ) {
                                    Icon(Icons.Filled.Image, contentDescription = "رفع صورة", tint = aqua.accentOcean)
                                }
                                IconButton(
                                    onClick = { filePicker.launch(arrayOf("*/*")) },
                                    enabled = !isPublishing && uploadProgress == null,
                                    modifier = Modifier.testTag("announcement_pick_file_button"),
                                ) {
                                    Icon(Icons.Filled.AttachFile, contentDescription = "إرفاق ملف", tint = aqua.accentAqua)
                                }
                                IconButton(
                                    onClick = {
                                        showComposerSheet = true
                                        showLinkDialog = true
                                    },
                                    enabled = !isPublishing && uploadProgress == null,
                                    modifier = Modifier.testTag("announcement_add_link_button"),
                                ) {
                                    Icon(Icons.Filled.Link, contentDescription = "إضافة رابط", tint = aqua.accentDeep)
                                }
                            }
                        }
                    } else {
                        AquaGlassCard(
                            colors = aqua,
                            shape = RoundedCornerShape(999.dp),
                            elevation = 4.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AquaVerifiedBadge(size = 15.dp, tint = aqua.accentSky)
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = "قناة رسمية موثقة — النشر للإدارة فقط، تفاعل وعلّق برأيك",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = aqua.inkSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Admin Broadcast Composer Bottom Sheet
    if (isAdmin && showComposerSheet) {
        val composerSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showComposerSheet = false },
            sheetState = composerSheetState,
            containerColor = if (aqua.isDark) Color(0xFF0A2436) else Color(0xFFF3FAFE),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "نشر في الإعلامات",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = aqua.inkPrimary,
                        )
                        AquaVerifiedBadge(size = 16.dp, tint = aqua.accentSky)
                    }
                    IconButton(onClick = { showComposerSheet = false }) {
                        Icon(Icons.Filled.Close, contentDescription = "إغلاق المحرر", tint = aqua.inkMuted)
                    }
                }

                uploadProgress?.let { prog ->
                    LinearProgressIndicator(
                        progress = { prog.coerceIn(0f, 1f) },
                        color = aqua.accentOcean,
                        trackColor = aqua.accentOcean.copy(alpha = 0.16f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp)),
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AnnouncementCategory.entries) { cat ->
                        val catAccent = categoryAccent(cat, aqua)
                        AquaGlassChip(
                            colors = aqua,
                            selected = draftCategory == cat,
                            accent = catAccent,
                            onClick = { draftCategory = cat },
                        ) {
                            Text(
                                text = cat.labelAr,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (draftCategory == cat) FontWeight.Bold else FontWeight.Medium,
                                color = if (draftCategory == cat) catAccent else aqua.inkSecondary,
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = draftText,
                    onValueChange = { if (it.length <= 3000) draftText = it },
                    placeholder = { Text("اكتب إعلاناً أو تحديثاً لجميع الطلاب...", color = aqua.inkMuted) },
                    minLines = 3,
                    maxLines = 7,
                    supportingText = {
                        Text(
                            text = "${draftText.length} / 3000",
                            color = aqua.inkMuted,
                        )
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = aqua.glassFillStrong,
                        unfocusedContainerColor = aqua.glassFill,
                        focusedBorderColor = aqua.accentOcean,
                        unfocusedBorderColor = aqua.hairline,
                        focusedTextColor = aqua.inkPrimary,
                        unfocusedTextColor = aqua.inkPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("announcement_composer_input"),
                )

                draftAttachment?.let { att ->
                    AquaGlassCard(
                        colors = aqua,
                        shape = RoundedCornerShape(16.dp),
                        elevation = 0.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (att.type == "IMAGE") Icons.Filled.Image else Icons.Filled.AttachFile,
                                contentDescription = null,
                                tint = aqua.accentOcean,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = att.name.ifBlank { "مرفق جاهز للنشر" },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = aqua.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { draftAttachment = null }) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "إزالة المرفق",
                                    tint = aqua.inkMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                // Media + Pin row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            enabled = !isPublishing && uploadProgress == null,
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = "رفع صورة", tint = aqua.accentOcean)
                        }
                        IconButton(
                            onClick = { filePicker.launch(arrayOf("*/*")) },
                            enabled = !isPublishing && uploadProgress == null,
                        ) {
                            Icon(Icons.Filled.AttachFile, contentDescription = "إرفاق ملف", tint = aqua.accentAqua)
                        }
                        IconButton(
                            onClick = { showLinkDialog = true },
                            enabled = !isPublishing && uploadProgress == null,
                        ) {
                            Icon(Icons.Filled.Link, contentDescription = "إضافة رابط", tint = aqua.accentDeep)
                        }
                    }

                    AquaGlassChip(
                        colors = aqua,
                        selected = draftPin,
                        accent = aqua.accentGold,
                        onClick = { draftPin = !draftPin },
                        modifier = Modifier.testTag("announcement_pin_toggle_button"),
                    ) {
                        Icon(
                            Icons.Filled.PushPin,
                            contentDescription = null,
                            tint = if (draftPin) aqua.accentGold else aqua.inkMuted,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (draftPin) "مثبتة أعلى القناة" else "تثبيت الرسالة",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (draftPin) aqua.accentGold else aqua.inkSecondary,
                        )
                    }
                }

                val canPublish = (draftText.isNotBlank() || draftAttachment != null) && !isPublishing && uploadProgress == null
                Surface(
                    onClick = {
                        if (!canPublish) return@Surface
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
                                showComposerSheet = false
                                activeFilter = AnnouncementFeedFilter.ALL
                                scope.launch { listState.animateScrollToItem(0) }
                            }
                        }
                    },
                    enabled = canPublish,
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (canPublish) {
                                Brush.horizontalGradient(listOf(aqua.accentOcean, aqua.accentAqua))
                            } else {
                                Brush.horizontalGradient(
                                    listOf(aqua.inkMuted.copy(alpha = 0.25f), aqua.inkMuted.copy(alpha = 0.25f)),
                                )
                            },
                        )
                        .testTag("announcement_send_button"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isPublishing) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                tint = if (canPublish) Color.White else aqua.inkMuted,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "نشر للجميع الآن",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (canPublish) Color.White else aqua.inkMuted,
                            )
                        }
                    }
                }
            }
        }
    }

    // Comments Frosted Glass Bottom Sheet
    if (!selectedPostId.isNullOrBlank()) {
        val activePost = posts.firstOrNull { it.id == selectedPostId }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var commentText by remember(selectedPostId) { mutableStateOf("") }
        var sendingComment by remember { mutableStateOf(false) }

        ModalBottomSheet(
            onDismissRequest = { viewModel.openComments(null) },
            sheetState = sheetState,
            containerColor = if (aqua.isDark) Color(0xFF0A2436) else Color(0xFFF3FAFE),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 280.dp, max = 560.dp)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 18.dp),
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
                        color = aqua.inkPrimary,
                    )
                    IconButton(onClick = { viewModel.openComments(null) }) {
                        Icon(Icons.Filled.Close, contentDescription = "إغلاق التعليقات", tint = aqua.inkMuted)
                    }
                }

                HorizontalDivider(color = aqua.hairline)

                Box(modifier = Modifier.weight(1f, fill = true).fillMaxWidth()) {
                    when (val cs = commentsState) {
                        is UiState.Loading -> {
                            CircularProgressIndicator(
                                color = aqua.accentOcean,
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
                                    text = "كن أول من يشارك رأيه على هذا الإعلان",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = aqua.inkMuted,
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
                                            aqua = aqua,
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
                        placeholder = { Text("اكتب تعليقك أو رأيك...", color = aqua.inkMuted) },
                        maxLines = 3,
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = aqua.glassFillStrong,
                            unfocusedContainerColor = aqua.glassFill,
                            focusedBorderColor = aqua.accentOcean,
                            unfocusedBorderColor = aqua.hairline,
                            focusedTextColor = aqua.inkPrimary,
                            unfocusedTextColor = aqua.inkPrimary,
                        ),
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
                        color = if (commentText.isNotBlank()) aqua.accentOcean else aqua.glassFillSubtle,
                        modifier = Modifier.size(50.dp).testTag("announcement_comment_send_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (sendingComment) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "إرسال التعليق",
                                    tint = if (commentText.isNotBlank()) Color.White else aqua.inkMuted,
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
                                label = { Text(cat.labelAr, style = MaterialTheme.typography.labelSmall) },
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
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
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
                    .background(Color.Black.copy(alpha = 0.94f))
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
    aqua: AquaGlassColors,
    canDelete: Boolean,
    onDelete: () -> Unit,
) {
    val isOfficial = comment.authorRole == "OWNER" || comment.authorRole == "MODERATOR"
    AquaGlassCard(
        colors = aqua,
        shape = RoundedCornerShape(18.dp),
        tintColor = if (isOfficial) aqua.accentOcean.copy(alpha = if (aqua.isDark) 0.20f else 0.10f) else aqua.glassFill,
        rimColorOverride = if (isOfficial) aqua.accentSky.copy(alpha = 0.55f) else null,
        elevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = comment.authorName.ifBlank { "طالب" },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = aqua.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isOfficial) {
                        AquaVerifiedBadge(size = 13.dp, tint = aqua.accentSky)
                    }
                    Text(
                        text = "• ${formatAnnouncementTime(comment.createdAt?.toDate())}",
                        style = MaterialTheme.typography.labelSmall,
                        color = aqua.inkMuted,
                    )
                }
                Text(
                    text = comment.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = aqua.inkSecondary,
                )
            }
            if (canDelete) {
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = "حذف التعليق",
                        tint = aqua.inkMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
