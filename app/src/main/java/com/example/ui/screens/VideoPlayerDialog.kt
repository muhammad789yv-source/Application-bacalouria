package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.FileBlobRepository
import com.example.data.StudyVideo
import com.example.data.YouTubeUrlHelper
import com.example.utils.SafeUrl
import kotlinx.coroutines.launch
import java.io.File

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun shareStudyVideo(
    context: Context,
    video: StudyVideo,
    cachedFile: File? = null,
): Result<Unit> = runCatching {
    val caption = buildString {
        append("فيديو تعليمي: ${video.title}\n")
        append("المادة: ${video.subject} • ${video.grade} • ${video.term}\n")
        if (video.description.isNotBlank()) {
            append("${video.description.trim().take(240)}\n")
        }
        val safeUrl = when {
            video.sourceType == "YOUTUBE" -> {
                val ytId = video.youtubeId?.takeIf { it.isNotBlank() }
                    ?: YouTubeUrlHelper.extractVideoId(video.videoUrl)
                if (ytId != null) YouTubeUrlHelper.watchUrl(ytId) else video.videoUrl
            }
            else -> video.videoUrl
        }.takeIf { SafeUrl.isSafeHttpUrl(it) }

        if (!safeUrl.isNullOrBlank()) {
            append("الرابط: $safeUrl\n")
        } else {
            append("متاح للمشاهدة داخل تطبيق متراكم البكالوريا.\n")
        }
        append("\nتطبيق متراكم البكالوريا")
    }

    val intent = if (cachedFile != null && cachedFile.exists() && cachedFile.length() > 0L) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cachedFile)
        Intent(Intent.ACTION_SEND).apply {
            type = "video/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, video.title)
            putExtra(Intent.EXTRA_TEXT, caption)
            clipData = ClipData.newRawUri(video.title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, video.title)
            putExtra(Intent.EXTRA_TEXT, caption)
        }
    }
    val chooser = Intent.createChooser(intent, "مشاركة الفيديو").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
}

@Composable
fun VideoPlayerDialog(
    video: StudyVideo,
    isLiked: Boolean,
    blobRepository: FileBlobRepository,
    onToggleLike: () -> Unit,
    onRecordView: () -> Unit,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val currentView = LocalView.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()

    var isFullscreen by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var resolvedLocalFile by remember(video.id) { mutableStateOf<File?>(null) }
    var isLoadingBlob by remember(video.id) { mutableStateOf(video.sourceType == "UPLOADED") }
    var blobProgress by remember(video.id) { mutableStateOf<Float?>(null) }
    var loadError by remember(video.id) { mutableStateOf<String?>(null) }
    var reloadNonce by remember(video.id) { mutableStateOf(0) }

    val speedOptions = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }
    val youtubeId = remember(video.youtubeId, video.videoUrl) {
        video.youtubeId?.takeIf { it.isNotBlank() }
            ?: YouTubeUrlHelper.extractVideoId(video.videoUrl)
    }

    // Count view once per dialog open
    LaunchedEffect(video.id) {
        onRecordView()
    }

    // Keep screen awake while video dialog is open
    DisposableEffect(currentView) {
        val prevKeep = currentView.keepScreenOn
        currentView.keepScreenOn = true
        onDispose {
            currentView.keepScreenOn = prevKeep
        }
    }

    // Manage orientation safely for fullscreen toggle
    DisposableEffect(isFullscreen, activity) {
        val previousOrientation = activity?.requestedOrientation
        if (isFullscreen) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            if (previousOrientation != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    // Download uploaded video blob to cache when needed
    LaunchedEffect(video.id, video.sourceType, video.videoBlobId, reloadNonce) {
        if (video.sourceType == "UPLOADED") {
            val blobId = video.videoBlobId
            if (blobId.isNullOrBlank()) {
                isLoadingBlob = false
                loadError = "بيانات ملف الفيديو غير متوفرة."
                return@LaunchedEffect
            }
            isLoadingBlob = true
            loadError = null
            blobProgress = 0f
            val res = blobRepository.downloadBlobToCache(
                context = context,
                blobId = blobId,
                fileNameHint = "${video.id}.mp4",
                onProgress = { done, total ->
                    if (total > 0) blobProgress = done.toFloat() / total.toFloat()
                },
            )
            res.onSuccess { file ->
                resolvedLocalFile = file
                isLoadingBlob = false
                blobProgress = null
            }.onFailure { err ->
                loadError = err.localizedMessage ?: "تعذر تحميل ملف الفيديو."
                isLoadingBlob = false
                blobProgress = null
            }
        } else {
            isLoadingBlob = false
            blobProgress = null
            loadError = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = !isFullscreen,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = if (isFullscreen) Color.Black else MaterialTheme.colorScheme.background,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header (hidden in fullscreen)
                if (!isFullscreen) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("video_player_close_button"),
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "إغلاق المشغل")
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = video.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${video.subject} • ${video.term}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = {
                                    shareStudyVideo(context, video, resolvedLocalFile).onFailure {
                                        onNotify("تعذر فتح نافذة المشاركة.")
                                    }
                                },
                                modifier = Modifier.testTag("video_player_share_button"),
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = "مشاركة الفيديو")
                            }
                            IconButton(
                                onClick = { isFullscreen = !isFullscreen },
                                modifier = Modifier.testTag("video_player_fullscreen_button"),
                            ) {
                                Icon(
                                    imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                    contentDescription = if (isFullscreen) "خروج من ملء الشاشة" else "ملء الشاشة",
                                )
                            }
                        }
                    }
                }

                // Player Stage
                Box(
                    modifier = if (isFullscreen) {
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(Color.Black)
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        video.sourceType == "YOUTUBE" -> {
                            if (youtubeId.isNullOrBlank()) {
                                PlayerErrorOverlay(
                                    message = "رابط يوتيوب غير صالح.",
                                    onRetry = null,
                                )
                            } else {
                                SandboxedYouTubePlayer(
                                    youtubeId = youtubeId,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }

                        isLoadingBlob -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(24.dp),
                            ) {
                                CircularProgressIndicator(color = Color.White)
                                Text(
                                    text = if (blobProgress != null) {
                                        "جاري تجهيز الفيديو... ${(blobProgress!! * 100).toInt()}%"
                                    } else {
                                        "جاري تحميل الفيديو..."
                                    },
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                blobProgress?.let { prog ->
                                    LinearProgressIndicator(
                                        progress = { prog.coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth(0.7f)
                                            .height(6.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = Color.White.copy(alpha = 0.2f),
                                    )
                                }
                            }
                        }

                        loadError != null -> {
                            PlayerErrorOverlay(
                                message = loadError ?: "تعذر تشغيل الفيديو.",
                                onRetry = { reloadNonce++ },
                            )
                        }

                        else -> {
                            val mediaUri = remember(video.sourceType, video.videoUrl, resolvedLocalFile) {
                                if (video.sourceType == "UPLOADED") {
                                    resolvedLocalFile?.let { Uri.fromFile(it) }
                                } else {
                                    SafeUrl.parseSafeHttpUri(video.videoUrl)
                                }
                            }
                            if (mediaUri == null) {
                                PlayerErrorOverlay(
                                    message = "رابط الفيديو غير صالح أو غير آمن.",
                                    onRetry = null,
                                )
                            } else {
                                ExoVideoPlayerStage(
                                    mediaUri = mediaUri,
                                    playbackSpeed = playbackSpeed,
                                    isFullscreen = isFullscreen,
                                    onToggleFullscreen = { isFullscreen = !isFullscreen },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }

                    if (isFullscreen) {
                        Surface(
                            onClick = { isFullscreen = false },
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.6f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .testTag("video_exit_fullscreen_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FullscreenExit,
                                contentDescription = "خروج من ملء الشاشة",
                                tint = Color.White,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }

                // Controls & Info below video (hidden in fullscreen)
                if (!isFullscreen) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Speed control strip for ExoPlayer (Direct & Uploaded videos)
                        if (video.sourceType != "YOUTUBE") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.Speed,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "سرعة التشغيل",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(horizontal = 2.dp),
                                    ) {
                                        items(speedOptions) { speed ->
                                            val label = if (speed == 1.0f) "1x" else "${speed}x"
                                            FilterChip(
                                                selected = playbackSpeed == speed,
                                                onClick = { playbackSpeed = speed },
                                                label = { Text(label) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                ),
                                                modifier = Modifier.testTag("video_speed_${label}"),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Metadata & Title Card
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = video.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    VideoMetaBadge(
                                        text = when (video.sourceType) {
                                            "YOUTUBE" -> "يوتيوب"
                                            "UPLOADED" -> "مرفوع"
                                            else -> "رابط مباشر"
                                        },
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    VideoMetaBadge(
                                        text = video.grade,
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                    if (video.durationLabel.isNotBlank()) {
                                        VideoMetaBadge(
                                            text = video.durationLabel,
                                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.Visibility,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "${video.viewsCount} مشاهدة",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = "بواسطة: ${video.createdByName.ifBlank { "طالب" }}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!video.fileSizeLabel.isNullOrBlank()) {
                                        Text(
                                            text = video.fileSizeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                if (video.description.isNotBlank()) {
                                    Text(
                                        text = video.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = onToggleLike,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("video_player_like_button"),
                                    ) {
                                        Icon(
                                            imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                            contentDescription = null,
                                            tint = if (isLiked) Color(0xFFE11D48) else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("أعجبني (${video.likedBy.size})")
                                    }
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                shareStudyVideo(context, video, resolvedLocalFile).onFailure {
                                                    onNotify("تعذر فتح نافذة المشاركة.")
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("video_player_share_cta"),
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("مشاركة")
                                    }
                                }

                                if (video.sourceType == "YOUTUBE" && !youtubeId.isNullOrBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            SafeUrl.openExternalUrl(context, YouTubeUrlHelper.watchUrl(youtubeId))
                                                .onFailure {
                                                    onNotify("تعذر فتح تطبيق يوتيوب.")
                                                }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("video_open_youtube_external"),
                                    ) {
                                        Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("فتح في يوتيوب")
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

@Composable
private fun ExoVideoPlayerStage(
    mediaUri: Uri,
    playbackSpeed: Float,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var playerError by remember(mediaUri) { mutableStateOf<String?>(null) }

    val exoPlayer = remember(mediaUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(mediaUri))
            playWhenReady = true
            prepare()
        }
    }

    LaunchedEffect(exoPlayer, playbackSpeed) {
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                playerError = "تعذر تشغيل الفيديو (${error.errorCodeName}). تأكد من الاتصال أو صيغة الملف."
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    Box(modifier = modifier) {
        if (playerError != null) {
            PlayerErrorOverlay(
                message = playerError ?: "خطأ في تشغيل الفيديو.",
                onRetry = {
                    playerError = null
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                },
            )
        } else {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = true
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                    }
                },
                update = { view ->
                    if (view.player != exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            // Quick ±10s skip pills overlaid along the top edge
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Replay10,
                        contentDescription = "تراجع 10 ثوانٍ",
                        tint = Color.White,
                        modifier = Modifier.padding(8.dp).size(20.dp),
                    )
                }
                Surface(
                    onClick = {
                        val target = exoPlayer.currentPosition + 10_000L
                        val dur = exoPlayer.duration
                        exoPlayer.seekTo(if (dur > 0L) target.coerceAtMost(dur) else target)
                    },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Forward10,
                        contentDescription = "تقديم 10 ثوانٍ",
                        tint = Color.White,
                        modifier = Modifier.padding(8.dp).size(20.dp),
                    )
                }
            }

            if (!isFullscreen) {
                Surface(
                    onClick = onToggleFullscreen,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Fullscreen,
                        contentDescription = "ملء الشاشة",
                        tint = Color.White,
                        modifier = Modifier.padding(8.dp).size(20.dp),
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SandboxedYouTubePlayer(
    youtubeId: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var customView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val embedUrl = remember(youtubeId) { YouTubeUrlHelper.embedUrl(youtubeId) }

    val webView = remember(context, youtubeId) {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                allowFileAccess = false
                allowContentAccess = false
                @Suppress("DEPRECATION")
                allowFileAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                allowUniversalAccessFromFileURLs = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                useWideViewPort = true
                loadWithOverviewMode = true
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val uri = request?.url ?: return true
                    if (uri.scheme?.lowercase() != "https") return true
                    if (YouTubeUrlHelper.isAllowedEmbedHost(uri.host)) return false
                    // Redirect external non-embed links safely outside the sandbox
                    SafeUrl.openExternalUrl(context, uri.toString(), requireHttps = true)
                    return true
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    customView = view
                    customViewCallback = callback
                }

                override fun onHideCustomView() {
                    customViewCallback?.onCustomViewHidden()
                    customView = null
                    customViewCallback = null
                }
            }
            loadUrl(embedUrl)
        }
    }

    DisposableEffect(webView) {
        onDispose {
            customViewCallback?.onCustomViewHidden()
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxSize(),
        )
        customView?.let { fsView ->
            AndroidView(
                factory = { fsView },
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            )
        }
    }
}

@Composable
private fun PlayerErrorOverlay(
    message: String,
    onRetry: (() -> Unit)?,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(24.dp),
    ) {
        Icon(
            Icons.Filled.PlayArrow,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.6f),
            modifier = Modifier.size(40.dp),
        )
        Text(
            text = message,
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (onRetry != null) {
            Button(onClick = onRetry) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("إعادة المحاولة")
            }
        }
    }
}

@Composable
private fun VideoMetaBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
