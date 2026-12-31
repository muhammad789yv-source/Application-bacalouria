package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Replay30
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView
import com.example.data.FileBlobRepository
import com.example.data.StudyVideo
import com.example.data.TelegramVideoHelper
import com.example.data.YouTubeUrlHelper
import com.example.ui.components.glowAura
import com.example.utils.SafeUrl
import com.example.utils.VideoProgressStore
import com.example.utils.formatVideoTime
import kotlinx.coroutines.delay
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
    startSeconds: Int = 0,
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
                if (ytId != null) YouTubeUrlHelper.watchUrl(ytId, startSeconds) else video.videoUrl
            }
            video.sourceType == "TELEGRAM" -> {
                TelegramVideoHelper.parse(video.videoUrl)?.normalizedUrl ?: video.videoUrl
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
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()

    val progressStore = remember(context) { VideoProgressStore.get(context) }
    val progressMap by progressStore.progressMap.collectAsStateWithLifecycle()
    val preferredSpeed by progressStore.preferredSpeed.collectAsStateWithLifecycle()
    val preferredQuality by progressStore.preferredQuality.collectAsStateWithLifecycle()
    val savedProgress = progressMap[video.id]

    // Freeze initial resume position once when opening this video
    val initialResumeMs = remember(video.id) {
        val existing = progressStore.getProgress(video.id)
        if (existing?.canResume == true) existing.positionMs else 0L
    }

    var showResumeBanner by remember(video.id) { mutableStateOf(initialResumeMs > 0L) }
    var currentPositionMs by remember(video.id) { mutableLongStateOf(initialResumeMs) }
    var totalDurationMs by remember(video.id) { mutableLongStateOf(savedProgress?.durationMs ?: 0L) }
    var bufferedFraction by remember(video.id) { mutableFloatStateOf(0f) }

    var isPlaying by remember(video.id) { mutableStateOf(video.sourceType != "YOUTUBE") }
    var isBuffering by remember(video.id) { mutableStateOf(true) }
    var lastSavedAtMs by remember(video.id) { mutableLongStateOf(0L) }
    var isMuted by remember(video.id) { mutableStateOf(false) }
    var hasPlayerError by remember(video.id) { mutableStateOf(false) }
    var controlsVisible by remember(video.id) { mutableStateOf(true) }
    var controlsInteractionNonce by remember { mutableIntStateOf(0) }
    var isScrubbing by remember { mutableStateOf(false) }

    // Double-tap animated skip feedback (-10 or +10)
    var skipFeedbackDelta by remember { mutableIntStateOf(0) }
    var skipFeedbackNonce by remember { mutableIntStateOf(0) }

    var isFullscreen by remember { mutableStateOf(false) }
    var controlsLocked by remember { mutableStateOf(false) }
    var loopEnabled by remember { mutableStateOf(false) }
    var playbackSpeed by remember(video.id) { mutableFloatStateOf(preferredSpeed) }

    // Real video quality state (defaults to MAX — always forces highest real resolution available)
    var selectedQualityId by remember(video.id) {
        mutableStateOf(
            when {
                preferredQuality == QUALITY_MODE_AUTO -> QUALITY_MODE_AUTO
                preferredQuality == QUALITY_MODE_MAX -> QUALITY_MODE_MAX
                video.sourceType == "YOUTUBE" && preferredQuality.startsWith("yt_") -> preferredQuality
                else -> QUALITY_MODE_MAX
            },
        )
    }
    var availableQualities by remember(video.id) { mutableStateOf<List<VideoQualityOption>>(emptyList()) }
    var activeQualityLabel by remember(video.id) { mutableStateOf("") }
    var showQualityDialog by remember { mutableStateOf(false) }

    val qualityPillLabel = remember(selectedQualityId, activeQualityLabel, availableQualities) {
        VideoQualityHelper.shortPillLabel(selectedQualityId, activeQualityLabel, availableQualities)
    }

    // Sleep timer state (seconds remaining, 0 = off)
    var sleepTimerRemainingSec by remember { mutableIntStateOf(0) }
    var showSleepDialog by remember { mutableStateOf(false) }

    // Bookmark creation dialog
    var showBookmarkDialog by remember { mutableStateOf(false) }
    var bookmarkNote by remember { mutableStateOf("") }

    var resolvedLocalFile by remember(video.id) { mutableStateOf<File?>(null) }
    var isLoadingBlob by remember(video.id) { mutableStateOf(video.sourceType == "UPLOADED") }
    var blobProgress by remember(video.id) { mutableStateOf<Float?>(null) }
    var loadError by remember(video.id) { mutableStateOf<String?>(null) }
    var reloadNonce by remember(video.id) { mutableIntStateOf(0) }

    val ytController = remember(video.id) { YouTubePlayerController() }
    var exoPlayCommand by remember { mutableStateOf<Pair<Boolean, Int>?>(null) }
    var exoCommandCounter by remember { mutableIntStateOf(0) }
    var exoSeekRequest by remember { mutableStateOf<Pair<Long, Int>?>(null) }
    var seekCounter by remember { mutableIntStateOf(0) }

    val speedOptions = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }
    val telegramRef = remember(video.sourceType, video.videoUrl) {
        if (video.sourceType == "TELEGRAM" || TelegramVideoHelper.isTelegramUrl(video.videoUrl)) {
            TelegramVideoHelper.parse(video.videoUrl)
        } else null
    }
    val isTelegram = telegramRef != null
    var telegramDirectUrl by remember(video.id, reloadNonce) { mutableStateOf<String?>(null) }
    var isResolvingTelegram by remember(video.id, reloadNonce) {
        mutableStateOf(telegramRef != null && !telegramRef.isPrivate)
    }
    val usingTelegramWebView = isTelegram && !isResolvingTelegram && telegramDirectUrl.isNullOrBlank()

    val youtubeId = remember(video.youtubeId, video.videoUrl, video.thumbnailUrl) {
        video.youtubeId?.takeIf { it.isNotBlank() }
            ?: YouTubeUrlHelper.extractVideoId(video.videoUrl)
            ?: YouTubeUrlHelper.extractVideoIdFromThumbnailUrl(video.thumbnailUrl)
    }

    // Count view once per open
    LaunchedEffect(video.id) { onRecordView() }

    // Hide resume banner automatically after 9 seconds
    LaunchedEffect(showResumeBanner) {
        if (showResumeBanner) {
            delay(9_000L)
            showResumeBanner = false
        }
    }

    // Auto-hide custom player overlay after 3.5s while playing
    LaunchedEffect(controlsVisible, isPlaying, isScrubbing, controlsInteractionNonce, controlsLocked) {
        if (controlsVisible && isPlaying && !isScrubbing && !controlsLocked && !hasPlayerError) {
            delay(3_500L)
            controlsVisible = false
        }
    }

    // Clear double-tap ripple pill after brief animation
    LaunchedEffect(skipFeedbackNonce) {
        if (skipFeedbackDelta != 0) {
            delay(700L)
            skipFeedbackDelta = 0
        }
    }

    fun setPlayingState(play: Boolean) {
        isPlaying = play
        if (video.sourceType == "YOUTUBE") {
            if (play) ytController.play() else ytController.pause()
        } else {
            exoCommandCounter++
            exoPlayCommand = play to exoCommandCounter
        }
        controlsInteractionNonce++
    }

    // Sleep timer countdown -> auto pause and notify
    LaunchedEffect(sleepTimerRemainingSec > 0) {
        while (sleepTimerRemainingSec > 0) {
            delay(1_000L)
            sleepTimerRemainingSec = (sleepTimerRemainingSec - 1).coerceAtLeast(0)
            if (sleepTimerRemainingSec == 0) {
                setPlayingState(false)
                progressStore.savePosition(video.id, currentPositionMs, totalDurationMs)
                onNotify("تم إيقاف الفيديو تلقائياً بواسطة مؤقت النوم.")
            }
        }
    }

    // Pause cleanly & persist position when app enters background
    DisposableEffect(lifecycleOwner, video.id) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                progressStore.savePosition(video.id, currentPositionMs, totalDurationMs)
                isPlaying = false
                if (video.sourceType == "YOUTUBE") {
                    ytController.pause()
                } else {
                    exoCommandCounter++
                    exoPlayCommand = false to exoCommandCounter
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            progressStore.savePosition(video.id, currentPositionMs, totalDurationMs)
        }
    }

    // Keep screen awake while video dialog is open
    DisposableEffect(currentView) {
        val prevKeep = currentView.keepScreenOn
        currentView.keepScreenOn = true
        onDispose { currentView.keepScreenOn = prevKeep }
    }

    // Manage orientation safely for fullscreen toggle — بنرجّع الاتجاه الأصلي عند الخروج.
    DisposableEffect(isFullscreen, activity) {
        if (activity == null) return@DisposableEffect onDispose {}
        val prevOrientation = activity.requestedOrientation
        activity.requestedOrientation = if (isFullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            activity.requestedOrientation = prevOrientation
        }
    }

    // زر الرجوع في ملء الشاشة يخرج من الملء الأول بدل ما يقفل المشغل.
    if (isFullscreen && LocalOnBackPressedDispatcherOwner.current != null) {
        BackHandler { isFullscreen = false }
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

    // Resolve fresh direct MP4 URL for public Telegram posts (private channels go straight to WebView)
    LaunchedEffect(video.id, telegramRef, reloadNonce) {
        val ref = telegramRef
        if (ref == null || ref.isPrivate) {
            isResolvingTelegram = false
            telegramDirectUrl = null
            return@LaunchedEffect
        }
        isResolvingTelegram = true
        val res = TelegramVideoHelper.fetchMeta(ref.normalizedUrl)
        telegramDirectUrl = res.getOrNull()?.directVideoUrl?.takeIf { it.isNotBlank() }
        isResolvingTelegram = false
    }

    fun seekToMs(targetMs: Long) {
        val safeMs = targetMs.coerceAtLeast(0L)
        currentPositionMs = if (totalDurationMs > 0L) safeMs.coerceAtMost(totalDurationMs) else safeMs
        if (video.sourceType == "YOUTUBE") {
            ytController.seekToSeconds(currentPositionMs / 1000.0)
        } else {
            seekCounter++
            exoSeekRequest = currentPositionMs to seekCounter
        }
        controlsInteractionNonce++
    }

    fun skipBySeconds(deltaSec: Int, showBadge: Boolean = false) {
        val target = (currentPositionMs + deltaSec * 1000L).coerceAtLeast(0L)
        val clamped = if (totalDurationMs > 0L) target.coerceAtMost(totalDurationMs) else target
        currentPositionMs = clamped
        if (video.sourceType == "YOUTUBE") {
            ytController.seekBySeconds(deltaSec.toDouble())
        } else {
            seekToMs(clamped)
        }
        if (showBadge) {
            skipFeedbackDelta = deltaSec
            skipFeedbackNonce++
        }
        controlsInteractionNonce++
    }

    fun cycleSpeed() {
        val currentIdx = speedOptions.indexOfFirst { kotlin.math.abs(it - playbackSpeed) < 0.01f }
        val next = speedOptions[(currentIdx + 1) % speedOptions.size]
        playbackSpeed = next
        progressStore.setPreferredSpeed(next)
        controlsInteractionNonce++
    }

    val safeClose: () -> Unit = {
        progressStore.savePosition(video.id, currentPositionMs, totalDurationMs)
        onDismiss()
    }

    val stageHasFatalError = hasPlayerError || loadError != null

    Dialog(
        onDismissRequest = { if (!controlsLocked) safeClose() },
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
                // Sleek Cinema Header (hidden in fullscreen)
                if (!isFullscreen) {
                    val headerDark = Color(0xFF0A0F1E)
                    val cyanAccent = Color(0xFF38BDF8)
                    Surface(
                        color = headerDark,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = safeClose,
                                enabled = !controlsLocked,
                                modifier = Modifier.testTag("video_player_close_button"),
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "إغلاق المشغل",
                                    tint = Color.White,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = video.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        append("${video.subject} • ${video.term}")
                                        if (activeQualityLabel.isNotBlank()) {
                                            append(" • $activeQualityLabel")
                                        }
                                        if (sleepTimerRemainingSec > 0) {
                                            append(" • مؤقت ${formatVideoTime(sleepTimerRemainingSec * 1000L)}")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sleepTimerRemainingSec > 0 || activeQualityLabel.isNotBlank()) cyanAccent else Color(0xFF94A3B8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = {
                                    controlsLocked = !controlsLocked
                                    onNotify(if (controlsLocked) "تم قفل أزرار المشغل." else "تم فتح أزرار المشغل.")
                                },
                                modifier = Modifier.testTag("video_player_lock_button"),
                            ) {
                                Icon(
                                    imageVector = if (controlsLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                    contentDescription = if (controlsLocked) "فك قفل الأزرار" else "قفل الأزرار",
                                    tint = if (controlsLocked) Color(0xFFFCD34D) else Color(0xFFCBD5E1),
                                )
                            }
                            IconButton(
                                onClick = {
                                    val sec = (currentPositionMs / 1000L).toInt()
                                    shareStudyVideo(context, video, resolvedLocalFile, sec).onFailure {
                                        onNotify("تعذر فتح نافذة المشاركة.")
                                    }
                                },
                                modifier = Modifier.testTag("video_player_share_button"),
                            ) {
                                Icon(
                                    Icons.Filled.Share,
                                    contentDescription = "مشاركة الفيديو",
                                    tint = Color(0xFFCBD5E1),
                                )
                            }
                            IconButton(
                                onClick = { isFullscreen = !isFullscreen },
                                enabled = !controlsLocked,
                                modifier = Modifier.testTag("video_player_fullscreen_button"),
                            ) {
                                Icon(
                                    imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                    contentDescription = if (isFullscreen) "خروج من ملء الشاشة" else "ملء الشاشة",
                                    tint = Color.White,
                                )
                            }
                        }
                    }
                }

                // Unified App-Owned Player Stage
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
                                hasPlayerError = true
                                PlayerErrorOverlay(
                                    message = "رابط الفيديو غير صالح.",
                                    onRetry = null,
                                )
                            } else {
                                SandboxedYouTubePlayer(
                                    youtubeId = youtubeId,
                                    startSeconds = (initialResumeMs / 1000L).toInt(),
                                    playbackSpeed = playbackSpeed,
                                    loopEnabled = loopEnabled,
                                    isMuted = isMuted,
                                    controller = ytController,
                                    selectedQualityId = selectedQualityId,
                                    onAvailableQualitiesChanged = { options ->
                                        if (options.isNotEmpty()) availableQualities = options
                                    },
                                    onActiveQualityChanged = { label ->
                                        if (label.isNotBlank()) activeQualityLabel = label
                                    },
                                    onProgressUpdate = { posMs, durMs, buffered ->
                                        if (!isScrubbing) currentPositionMs = posMs
                                        if (durMs > 0L) totalDurationMs = durMs
                                        bufferedFraction = buffered
                                        val now = System.currentTimeMillis()
                                        if (now - lastSavedAtMs >= 3000L) {
                                            lastSavedAtMs = now
                                            progressStore.savePosition(video.id, posMs, durMs)
                                        }
                                    },
                                    onPlaybackStateChanged = { playing, buffering ->
                                        isPlaying = playing
                                        isBuffering = buffering
                                    },
                                    onHasErrorChanged = { err -> hasPlayerError = err },
                                    onVideoEnded = {
                                        progressStore.markCompleted(video.id, true)
                                        controlsVisible = true
                                        controlsInteractionNonce++
                                    },
                                    onOpenExternal = {
                                        val startSec = (currentPositionMs / 1000L).toInt()
                                        SafeUrl.openExternalUrl(context, YouTubeUrlHelper.watchUrl(youtubeId, startSec))
                                            .onFailure { onNotify("تعذر فتح الرابط الخارجي.") }
                                    },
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

                        isResolvingTelegram -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(24.dp),
                            ) {
                                CircularProgressIndicator(color = Color.White)
                                Text(
                                    text = "جاري تجهيز فيديو تيليجرام...",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }

                        usingTelegramWebView && telegramRef != null -> {
                            SandboxedTelegramWebPlayer(
                                telegramRef = telegramRef,
                                onOpenExternal = {
                                    SafeUrl.openExternalUrl(context, telegramRef.normalizedUrl)
                                        .onFailure { onNotify("تعذر فتح رابط تيليجرام.") }
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        else -> {
                            val mediaUri = remember(video.sourceType, video.videoUrl, resolvedLocalFile, telegramDirectUrl) {
                                when {
                                    video.sourceType == "UPLOADED" -> resolvedLocalFile?.let { Uri.fromFile(it) }
                                    !telegramDirectUrl.isNullOrBlank() -> SafeUrl.parseSafeHttpUri(telegramDirectUrl)
                                    else -> SafeUrl.parseSafeHttpUri(video.videoUrl)
                                }
                            }
                            if (mediaUri == null) {
                                hasPlayerError = true
                                PlayerErrorOverlay(
                                    message = "رابط الفيديو غير صالح أو غير آمن.",
                                    onRetry = null,
                                )
                            } else {
                                ExoVideoPlayerStage(
                                    mediaUri = mediaUri,
                                    startPositionMs = initialResumeMs,
                                    playbackSpeed = playbackSpeed,
                                    loopEnabled = loopEnabled,
                                    isMuted = isMuted,
                                    selectedQualityId = selectedQualityId,
                                    playCommand = exoPlayCommand,
                                    seekRequest = exoSeekRequest,
                                    onAvailableQualitiesChanged = { options ->
                                        availableQualities = options
                                    },
                                    onActiveQualityChanged = { label ->
                                        if (label.isNotBlank()) activeQualityLabel = label
                                    },
                                    onProgressUpdate = { posMs, durMs, buffered ->
                                        if (!isScrubbing) currentPositionMs = posMs
                                        if (durMs > 0L) totalDurationMs = durMs
                                        bufferedFraction = buffered
                                        val now = System.currentTimeMillis()
                                        if (now - lastSavedAtMs >= 3000L) {
                                            lastSavedAtMs = now
                                            progressStore.savePosition(video.id, posMs, durMs)
                                        }
                                    },
                                    onPlaybackStateChanged = { playing, buffering ->
                                        isPlaying = playing
                                        isBuffering = buffering
                                    },
                                    onHasErrorChanged = { err -> hasPlayerError = err },
                                    onVideoEnded = {
                                        progressStore.markCompleted(video.id, true)
                                        controlsVisible = true
                                        controlsInteractionNonce++
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }

                    // Smooth full-frame HD poster cover during initial load of YouTube videos
                    if (video.sourceType == "YOUTUBE" && !stageHasFatalError && isBuffering && currentPositionMs == initialResumeMs && !isPlaying) {
                        StudyVideoThumbnailImage(
                            video = video,
                            contentDescription = video.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.35f)),
                        )
                    }

                    // Unified App-Owned Controls Overlay (replaces BOTH YouTube UI & stock Media3 UI; hidden on Telegram WebView so user taps reach the embedded player/login directly)
                    if (!isLoadingBlob && !isResolvingTelegram && !usingTelegramWebView && !stageHasFatalError && !controlsLocked) {
                        CustomVideoControlsOverlay(
                            title = video.title,
                            isFullscreen = isFullscreen,
                            isPlaying = isPlaying,
                            isBuffering = isBuffering,
                            isMuted = isMuted,
                            loopEnabled = loopEnabled,
                            playbackSpeed = playbackSpeed,
                            qualityLabel = qualityPillLabel,
                            isMaxQuality = selectedQualityId == QUALITY_MODE_MAX,
                            currentPositionMs = currentPositionMs,
                            totalDurationMs = totalDurationMs,
                            bufferedFraction = bufferedFraction,
                            controlsVisible = controlsVisible,
                            skipFeedbackDelta = skipFeedbackDelta,
                            onToggleControls = {
                                controlsVisible = !controlsVisible
                                controlsInteractionNonce++
                            },
                            onDoubleTapSkip = { delta -> skipBySeconds(delta, showBadge = true) },
                            onTogglePlayPause = { setPlayingState(!isPlaying) },
                            onSkipBy = { delta -> skipBySeconds(delta, showBadge = true) },
                            onSeekStart = {
                                isScrubbing = true
                                controlsVisible = true
                            },
                            onSeekPreview = { ms -> currentPositionMs = ms },
                            onSeekFinish = { ms ->
                                isScrubbing = false
                                seekToMs(ms)
                            },
                            onToggleMute = {
                                isMuted = !isMuted
                                controlsInteractionNonce++
                            },
                            onCycleSpeed = { cycleSpeed() },
                            onOpenQuality = {
                                if (video.sourceType == "YOUTUBE") ytController.refreshQualityInfo()
                                showQualityDialog = true
                                controlsInteractionNonce++
                            },
                            onToggleLoop = {
                                loopEnabled = !loopEnabled
                                controlsInteractionNonce++
                                onNotify(if (loopEnabled) "تم تفعيل تكرار الفيديو." else "تم إيقاف التكرار.")
                            },
                            onLockControls = {
                                controlsLocked = true
                                controlsVisible = false
                                onNotify("تم قفل أزرار المشغل.")
                            },
                            onQuickBookmark = {
                                bookmarkNote = ""
                                showBookmarkDialog = true
                            },
                            onToggleFullscreen = {
                                isFullscreen = !isFullscreen
                                controlsInteractionNonce++
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    // Shield overlay when controls are locked
                    if (controlsLocked) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(onClick = { /* absorb accidental taps */ }),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Surface(
                                onClick = {
                                    controlsLocked = false
                                    controlsVisible = true
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = Color.Black.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                modifier = Modifier
                                    .padding(top = 12.dp)
                                    .testTag("video_unlock_controls_pill"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = Color(0xFFFCD34D),
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        "الأزرار مقفولة — اضغط للفتح",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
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
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Resume Playback Notification Banner
                        AnimatedVisibility(visible = showResumeBanner && initialResumeMs > 0L && !usingTelegramWebView) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.Restore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = "تم الاستئناف من ${formatVideoTime(initialResumeMs)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        onClick = {
                                            progressStore.resetPosition(video.id)
                                            seekToMs(0L)
                                            showResumeBanner = false
                                        },
                                    ) {
                                        Text("من البداية", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // Quick Seek & Pro Controls Deck (or Telegram WebView status card)
                        if (usingTelegramWebView) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = if (telegramRef?.isPrivate == true) {
                                            "فيديو قناة تيليجرام خاصة"
                                        } else {
                                            "مشغل تيليجرام المدمج"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (telegramRef?.isPrivate == true) {
                                            "يمكنك المشاهدة مباشرة داخل المشغل أعلاه بعد تسجيل الدخول بحساب تيليجرام مشترك في القناة."
                                        } else {
                                            "استخدم أزرار التحكم داخل مشغل تيليجرام أعلاه. ويمكنك التبديل إلى «عرض كامل» أو فتح الرابط في تطبيق تيليجرام."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    val isDone = savedProgress?.completed == true
                                    FilterChip(
                                        selected = isDone,
                                        onClick = {
                                            progressStore.markCompleted(video.id, !isDone)
                                            onNotify(if (!isDone) "تم تمييز الدرس كمكتمل ✓" else "تم إلغاء تمييز الاكتمال.")
                                        },
                                        leadingIcon = { Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text(if (isDone) "مكتمل ✓" else "تمييز كمكتمل") },
                                    )
                                }
                            }
                        } else Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 2.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            val cyanAccent = Color(0xFF0EA5E9)
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                // Top Pro Transport Bar: Skip ±30/±10 + Live Time Pill
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { skipBySeconds(-30) }, enabled = !controlsLocked) {
                                            Icon(Icons.Filled.Replay30, contentDescription = "تراجع 30 ثانية")
                                        }
                                        IconButton(onClick = { skipBySeconds(-10) }, enabled = !controlsLocked) {
                                            Icon(Icons.Filled.Replay10, contentDescription = "تراجع 10 ثوانٍ")
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                                    ) {
                                        Text(
                                            text = if (totalDurationMs > 0L) {
                                                "${formatVideoTime(currentPositionMs)} / ${formatVideoTime(totalDurationMs)}"
                                            } else {
                                                formatVideoTime(currentPositionMs)
                                            },
                                            style = MaterialTheme.typography.labelLarge.copy(textDirection = TextDirection.Ltr),
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { skipBySeconds(10) }, enabled = !controlsLocked) {
                                            Icon(Icons.Filled.Forward10, contentDescription = "تقديم 10 ثوانٍ")
                                        }
                                        IconButton(onClick = { skipBySeconds(30) }, enabled = !controlsLocked) {
                                            Icon(Icons.Filled.Forward30, contentDescription = "تقديم 30 ثانية")
                                        }
                                    }
                                }

                                // Real Video Quality Control Banner Button
                                Surface(
                                    onClick = {
                                        if (video.sourceType == "YOUTUBE") ytController.refreshQualityInfo()
                                        showQualityDialog = true
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = cyanAccent.copy(alpha = 0.12f),
                                    border = BorderStroke(1.2.dp, cyanAccent.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("video_deck_quality_button"),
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
                                                .size(36.dp)
                                                .glowAura(cyanAccent, alpha = 0.35f)
                                                .background(
                                                    Brush.linearGradient(listOf(cyanAccent, Color(0xFF6366F1))),
                                                    RoundedCornerShape(10.dp),
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.HighQuality,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "جودة التشغيل",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = when {
                                                    selectedQualityId == QUALITY_MODE_MAX && activeQualityLabel.isNotBlank() ->
                                                        "أعلى جودة • يعمل الآن على $activeQualityLabel"
                                                    selectedQualityId == QUALITY_MODE_MAX ->
                                                        "أعلى جودة متاحة تلقائياً (MAX)"
                                                    selectedQualityId == QUALITY_MODE_AUTO && activeQualityLabel.isNotBlank() ->
                                                        "تلقائي • يعمل الآن على $activeQualityLabel"
                                                    activeQualityLabel.isNotBlank() ->
                                                        "الحالية: $activeQualityLabel"
                                                    else -> "اختر من الدقات الحقيقية المتاحة"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = cyanAccent,
                                        ) {
                                            Text(
                                                text = qualityPillLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Ltr),
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            )
                                        }
                                    }
                                }

                                // Action Chips: Bookmark, Loop, Sleep Timer, Mark Done
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(horizontal = 2.dp),
                                ) {
                                    item {
                                        FilterChip(
                                            selected = false,
                                            onClick = {
                                                bookmarkNote = ""
                                                showBookmarkDialog = true
                                            },
                                            leadingIcon = { Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                            label = { Text("علامة ${formatVideoTime(currentPositionMs)}") },
                                            modifier = Modifier.testTag("video_add_bookmark_chip"),
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = loopEnabled,
                                            onClick = {
                                                loopEnabled = !loopEnabled
                                                onNotify(if (loopEnabled) "تم تفعيل تكرار الفيديو." else "تم إيقاف التكرار.")
                                            },
                                            leadingIcon = { Icon(Icons.Filled.Repeat, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                            label = { Text("تكرار") },
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = sleepTimerRemainingSec > 0,
                                            onClick = { showSleepDialog = true },
                                            leadingIcon = { Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                            label = {
                                                Text(
                                                    if (sleepTimerRemainingSec > 0) formatVideoTime(sleepTimerRemainingSec * 1000L)
                                                    else "مؤقت نوم",
                                                )
                                            },
                                        )
                                    }
                                    item {
                                        val isDone = savedProgress?.completed == true
                                        FilterChip(
                                            selected = isDone,
                                            onClick = {
                                                progressStore.markCompleted(video.id, !isDone)
                                                onNotify(if (!isDone) "تم تمييز الدرس كمكتمل ✓" else "تم إلغاء تمييز الاكتمال.")
                                            },
                                            leadingIcon = { Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                            label = { Text(if (isDone) "مكتمل ✓" else "تمييز كمكتمل") },
                                        )
                                    }
                                }

                                // Speed Selector (works identically across all sources)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.Speed,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(speedOptions) { speed ->
                                            val label = if (speed == 1.0f) "1x" else "${speed}x"
                                            FilterChip(
                                                selected = kotlin.math.abs(playbackSpeed - speed) < 0.01f,
                                                onClick = {
                                                    playbackSpeed = speed
                                                    progressStore.setPreferredSpeed(speed)
                                                },
                                                label = { Text(label) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                ),
                                                modifier = Modifier.testTag("video_speed_$label"),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Timestamped Study Bookmarks Card
                        val bookmarks = savedProgress?.bookmarks.orEmpty()
                        if (bookmarks.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "إشاراتك المرجعية (${bookmarks.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    bookmarks.forEachIndexed { idx, bm ->
                                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    seekToMs(bm.positionMs)
                                                    onNotify("تم الانتقال إلى ${formatVideoTime(bm.positionMs)}")
                                                }
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                            ) {
                                                Text(
                                                    text = formatVideoTime(bm.positionMs),
                                                    style = MaterialTheme.typography.labelMedium.copy(textDirection = TextDirection.Ltr),
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                )
                                            }
                                            Text(
                                                text = bm.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            IconButton(
                                                onClick = { progressStore.deleteBookmark(video.id, bm.id) },
                                            ) {
                                                Icon(
                                                    Icons.Filled.DeleteOutline,
                                                    contentDescription = "حذف العلامة",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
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
                                        text = video.subject,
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
                                    if (activeQualityLabel.isNotBlank()) {
                                        VideoMetaBadge(
                                            text = activeQualityLabel,
                                            containerColor = Color(0xFF0EA5E9).copy(alpha = 0.16f),
                                            contentColor = Color(0xFF0284C7),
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
                                                val sec = (currentPositionMs / 1000L).toInt()
                                                shareStudyVideo(context, video, resolvedLocalFile, sec).onFailure {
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
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBookmarkDialog) {
        val stampMs = currentPositionMs
        AlertDialog(
            onDismissRequest = { showBookmarkDialog = false },
            title = { Text("حفظ علامة عند ${formatVideoTime(stampMs)}") },
            text = {
                OutlinedTextField(
                    value = bookmarkNote,
                    onValueChange = { if (it.length <= 160) bookmarkNote = it },
                    label = { Text("ملاحظة قصيرة (اختياري)") },
                    placeholder = { Text("مثال: شرح قانون أوم للدائرة المغلقة") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        progressStore.addBookmark(video.id, stampMs, bookmarkNote)
                        showBookmarkDialog = false
                        onNotify("تم حفظ العلامة المرجعية عند ${formatVideoTime(stampMs)}")
                    },
                ) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBookmarkDialog = false }) { Text("إلغاء") }
            },
        )
    }

    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            title = { Text("مؤقت إيقاف التشغيل") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "إيقاف المؤقت", 15 to "15 دقيقة", 30 to "30 دقيقة", 45 to "45 دقيقة", 60 to "ساعة").forEach { (mins, label) ->
                        OutlinedButton(
                            onClick = {
                                sleepTimerRemainingSec = mins * 60
                                showSleepDialog = false
                                onNotify(if (mins > 0) "سيُوقف الفيديو تلقائياً بعد $label." else "تم إلغاء مؤقت النوم.")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepDialog = false }) { Text("إغلاق") }
            },
        )
    }
    if (showQualityDialog) {
        VideoQualitySheetDialog(
            sourceType = video.sourceType,
            selectedQualityId = selectedQualityId,
            activeQualityLabel = activeQualityLabel,
            availableOptions = availableQualities,
            onSelectQuality = { newId ->
                selectedQualityId = newId
                if (newId == QUALITY_MODE_MAX || newId == QUALITY_MODE_AUTO) {
                    progressStore.setPreferredQuality(newId)
                }
                if (video.sourceType == "YOUTUBE") {
                    ytController.setQuality(newId)
                }
                val label = when {
                    newId == QUALITY_MODE_MAX -> "تم تفعيل أعلى جودة متاحة تلقائياً."
                    newId == QUALITY_MODE_AUTO -> "تم تفعيل الجودة التلقائية حسب سرعة الإنترنت."
                    else -> {
                        val chosen = availableQualities.firstOrNull { it.id == newId }?.label
                        if (chosen != null) "تم ضبط الجودة على $chosen" else "تم تحديث الجودة."
                    }
                }
                onNotify(label)
            },
            onRefreshLevels = if (video.sourceType == "YOUTUBE") {
                {
                    ytController.refreshQualityInfo()
                    onNotify("تم تحديث قائمة الجودات المتاحة من المصدر.")
                }
            } else null,
            onDismiss = { showQualityDialog = false },
        )
    }
}

@Composable
private fun CustomVideoControlsOverlay(
    title: String,
    isFullscreen: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isMuted: Boolean,
    loopEnabled: Boolean,
    playbackSpeed: Float,
    qualityLabel: String,
    isMaxQuality: Boolean,
    currentPositionMs: Long,
    totalDurationMs: Long,
    bufferedFraction: Float,
    controlsVisible: Boolean,
    skipFeedbackDelta: Int,
    onToggleControls: () -> Unit,
    onDoubleTapSkip: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipBy: (Int) -> Unit,
    onSeekStart: () -> Unit,
    onSeekPreview: (Long) -> Unit,
    onSeekFinish: (Long) -> Unit,
    onToggleMute: () -> Unit,
    onCycleSpeed: () -> Unit,
    onOpenQuality: () -> Unit,
    onToggleLoop: () -> Unit,
    onLockControls: () -> Unit,
    onQuickBookmark: () -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val speedLabel = remember(playbackSpeed) {
        if (kotlin.math.abs(playbackSpeed - 1.0f) < 0.01f) "1x" else "${playbackSpeed}x"
    }
    var sliderDragFraction by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }

    val progressFraction = if (totalDurationMs > 0L) {
        (currentPositionMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val displayedFraction = if (dragging) sliderDragFraction else progressFraction
    val displayedMs = if (dragging && totalDurationMs > 0L) {
        (sliderDragFraction * totalDurationMs).toLong()
    } else {
        currentPositionMs
    }

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onToggleControls() },
                    onDoubleTap = { offset ->
                        // Left half skips backward 10s, right half skips forward 10s
                        val delta = if (offset.x < size.width / 2f) -10 else 10
                        onDoubleTapSkip(delta)
                    },
                )
            },
    ) {
        // Double-tap animated skip feedback pill
        AnimatedVisibility(
            visible = skipFeedbackDelta != 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(if (skipFeedbackDelta < 0) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 28.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = if (skipFeedbackDelta < 0) Icons.Filled.Replay10 else Icons.Filled.Forward10,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = if (skipFeedbackDelta < 0) "-10 ث" else "+10 ث",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Persistent subtle buffering ring even when controls are hidden
        if (isBuffering && !controlsVisible) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 3.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(44.dp),
            )
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.72f),
                            0.3f to Color.Black.copy(alpha = 0.14f),
                            0.7f to Color.Black.copy(alpha = 0.18f),
                            1.0f to Color.Black.copy(alpha = 0.88f),
                        ),
                    ),
            ) {
                // Top Mini Controls Bar
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .then(if (isFullscreen) Modifier.statusBarsPadding() else Modifier)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (isFullscreen) {
                        Text(
                            text = title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.52f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            modifier = Modifier.padding(start = 4.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(Color(0xFF38BDF8), CircleShape),
                                )
                                Text(
                                    text = "مشغل البكالوريا HD",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                    }

                    // Quality pill button (works inline & in fullscreen, 48dp touch target)
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenQuality)
                            .testTag("video_overlay_quality_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isMaxQuality) Color(0xFF0EA5E9).copy(alpha = 0.32f) else Color.White.copy(alpha = 0.2f),
                            border = BorderStroke(
                                1.dp,
                                if (isMaxQuality) Color(0xFF38BDF8).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.28f),
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.HighQuality,
                                    contentDescription = "تغيير جودة الفيديو",
                                    tint = if (isMaxQuality) Color(0xFF7DD3FC) else Color.White,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = qualityLabel,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Ltr),
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    // Speed cycle pill (48dp touch target)
                    Box(
                        modifier = Modifier
                            .size(width = 50.dp, height = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onCycleSpeed)
                            .testTag("video_overlay_speed_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.2f),
                        ) {
                            Text(
                                text = speedLabel,
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Ltr),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier.testTag("video_overlay_mute_button"),
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                            contentDescription = if (isMuted) "تشغيل الصوت" else "كتم الصوت",
                            tint = Color.White,
                        )
                    }

                    if (isFullscreen) {
                        IconButton(onClick = onLockControls) {
                            Icon(
                                imageVector = Icons.Filled.LockOpen,
                                contentDescription = "قفل الأزرار",
                                tint = Color.White,
                            )
                        }
                    }
                }

                // Center Play / Pause + ±10s frosted studio controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(26.dp),
                ) {
                    Surface(
                        onClick = { onSkipBy(-10) },
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.52f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("video_overlay_back10_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.Replay10,
                                contentDescription = "تراجع 10 ثوانٍ",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }

                    Surface(
                        onClick = onTogglePlayPause,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.96f),
                        border = BorderStroke(2.dp, Color.White.copy(alpha = 0.78f)),
                        modifier = Modifier
                            .size(66.dp)
                            .testTag("video_overlay_play_pause_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isBuffering) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(30.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp),
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = { onSkipBy(10) },
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.52f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("video_overlay_forward10_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.Forward10,
                                contentDescription = "تقديم 10 ثوانٍ",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                }

                // Bottom Sleek Scrubber & Actions
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .then(if (isFullscreen) Modifier.navigationBarsPadding() else Modifier)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Buffered progress track behind the slider
                        LinearProgressIndicator(
                            progress = { bufferedFraction.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = Color.White.copy(alpha = 0.45f),
                            trackColor = Color.White.copy(alpha = 0.18f),
                        )
                        Slider(
                            value = displayedFraction,
                            onValueChange = { value ->
                                if (!dragging) {
                                    dragging = true
                                    onSeekStart()
                                }
                                sliderDragFraction = value
                                if (totalDurationMs > 0L) {
                                    onSeekPreview((value * totalDurationMs).toLong())
                                }
                            },
                            onValueChangeFinished = {
                                val target = (sliderDragFraction * totalDurationMs).toLong()
                                dragging = false
                                onSeekFinish(target)
                            },
                            enabled = totalDurationMs > 0L,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.Transparent,
                                disabledThumbColor = Color.White.copy(alpha = 0.5f),
                                disabledActiveTrackColor = Color.White.copy(alpha = 0.35f),
                                disabledInactiveTrackColor = Color.Transparent,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("video_overlay_seek_slider"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (totalDurationMs > 0L) {
                                "${formatVideoTime(displayedMs)} / ${formatVideoTime(totalDurationMs)}"
                            } else {
                                formatVideoTime(displayedMs)
                            },
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Ltr),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = onQuickBookmark) {
                            Icon(
                                Icons.Filled.BookmarkAdd,
                                contentDescription = "إضافة علامة زمنية",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = onToggleLoop) {
                            Icon(
                                Icons.Filled.Repeat,
                                contentDescription = if (loopEnabled) "إيقاف التكرار" else "تفعيل التكرار",
                                tint = if (loopEnabled) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = onToggleFullscreen,
                            modifier = Modifier.testTag("video_overlay_fullscreen_button"),
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                contentDescription = if (isFullscreen) "خروج من ملء الشاشة" else "ملء الشاشة",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
private fun extractRealExoQualities(tracks: Tracks): List<VideoQualityOption> {
    val raw = mutableListOf<VideoQualityOption>()
    tracks.groups.forEachIndexed { groupIdx, group ->
        if (group.type == C.TRACK_TYPE_VIDEO && group.isSupported) {
            for (trackIdx in 0 until group.length) {
                if (!group.isTrackSupported(trackIdx)) continue
                val format = group.getTrackFormat(trackIdx)
                val height = format.height.coerceAtLeast(0)
                val width = format.width.coerceAtLeast(0)
                val bitrate = format.bitrate.coerceAtLeast(0)
                if (height <= 0 && width <= 0 && bitrate <= 0) continue
                val label = VideoQualityHelper.formatResolutionLabel(height, width)
                    .ifBlank { if (bitrate > 0) VideoQualityHelper.formatBitrate(bitrate) else "جودة المصدر" }
                val bitrateText = VideoQualityHelper.formatBitrate(bitrate)
                val detail = buildString {
                    if (width > 0 && height > 0) append("${width}×${height}")
                    if (bitrateText.isNotBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append(bitrateText)
                    }
                    if (format.frameRate > 0f && format.frameRate.isFinite()) {
                        if (isNotEmpty()) append(" • ")
                        append("${format.frameRate.toInt()} fps")
                    }
                }
                raw.add(
                    VideoQualityOption(
                        id = "exo_${groupIdx}_${trackIdx}",
                        label = label,
                        detail = detail,
                        height = height,
                        bitrateBps = bitrate,
                        groupIndex = groupIdx,
                        trackIndex = trackIdx,
                    ),
                )
            }
        }
    }
    return raw
        .sortedWith(compareByDescending<VideoQualityOption> { it.height }.thenByDescending { it.bitrateBps })
        .distinctBy { "${it.height}_${it.bitrateBps / 150_000}" }
}

@androidx.annotation.OptIn(UnstableApi::class)
private fun applyExoQualitySelection(
    trackSelector: DefaultTrackSelector,
    exoPlayer: ExoPlayer,
    selectedQualityId: String,
) {
    val builder = trackSelector.buildUponParameters()
    when {
        selectedQualityId == QUALITY_MODE_AUTO -> {
            builder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            builder.clearVideoSizeConstraints()
            builder.setForceHighestSupportedBitrate(false)
        }
        selectedQualityId.startsWith("exo_") -> {
            val parts = selectedQualityId.split("_")
            val gIdx = parts.getOrNull(1)?.toIntOrNull()
            val tIdx = parts.getOrNull(2)?.toIntOrNull()
            val group = gIdx?.let { exoPlayer.currentTracks.groups.getOrNull(it) }
            if (group != null && tIdx != null && group.type == C.TRACK_TYPE_VIDEO && tIdx in 0 until group.length) {
                builder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                builder.clearVideoSizeConstraints()
                builder.setForceHighestSupportedBitrate(false)
                builder.addOverride(TrackSelectionOverride(group.mediaTrackGroup, tIdx))
            } else {
                builder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                builder.clearVideoSizeConstraints()
                builder.setForceHighestSupportedBitrate(true)
            }
        }
        else -> {
            // QUALITY_MODE_MAX: always prefer highest real video track & bitrate supported
            builder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            builder.clearVideoSizeConstraints()
            builder.setForceHighestSupportedBitrate(true)
        }
    }
    trackSelector.setParameters(builder)
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun ExoVideoPlayerStage(
    mediaUri: Uri,
    startPositionMs: Long,
    playbackSpeed: Float,
    loopEnabled: Boolean,
    isMuted: Boolean,
    selectedQualityId: String,
    playCommand: Pair<Boolean, Int>?,
    seekRequest: Pair<Long, Int>?,
    onAvailableQualitiesChanged: (List<VideoQualityOption>) -> Unit,
    onActiveQualityChanged: (String) -> Unit,
    onProgressUpdate: (positionMs: Long, durationMs: Long, bufferedFraction: Float) -> Unit,
    onPlaybackStateChanged: (isPlaying: Boolean, isBuffering: Boolean) -> Unit,
    onHasErrorChanged: (Boolean) -> Unit,
    onVideoEnded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var playerError by remember(mediaUri) { mutableStateOf<String?>(null) }

    val trackSelector = remember(mediaUri) {
        DefaultTrackSelector(context).apply {
            setParameters(
                buildUponParameters()
                    .clearVideoSizeConstraints()
                    .setForceHighestSupportedBitrate(true),
            )
        }
    }

    val exoPlayer = remember(mediaUri) {
        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .build().apply {
                setMediaItem(MediaItem.fromUri(mediaUri))
                if (startPositionMs > 0L) seekTo(startPositionMs)
                playWhenReady = true
                prepare()
            }
    }

    LaunchedEffect(playerError) {
        onHasErrorChanged(playerError != null)
    }

    LaunchedEffect(exoPlayer, playbackSpeed) {
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
    }

    LaunchedEffect(exoPlayer, loopEnabled) {
        exoPlayer.repeatMode = if (loopEnabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    LaunchedEffect(exoPlayer, isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(exoPlayer, selectedQualityId) {
        applyExoQualitySelection(trackSelector, exoPlayer, selectedQualityId)
    }

    LaunchedEffect(playCommand) {
        playCommand?.let { (shouldPlay, _) ->
            if (shouldPlay) {
                if (exoPlayer.playbackState == Player.STATE_ENDED) exoPlayer.seekTo(0L)
                exoPlayer.play()
            } else {
                exoPlayer.pause()
            }
        }
    }

    LaunchedEffect(seekRequest) {
        seekRequest?.let { (targetMs, _) ->
            exoPlayer.seekTo(targetMs)
        }
    }

    // Smooth progress & buffered reporting for custom overlay
    LaunchedEffect(exoPlayer) {
        while (true) {
            delay(350L)
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            val buffered = if (dur > 0L) {
                (exoPlayer.bufferedPosition.coerceAtLeast(0L).toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            if (pos > 0L || dur > 0L) {
                onProgressUpdate(pos, dur, buffered)
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                val options = extractRealExoQualities(tracks)
                onAvailableQualitiesChanged(options)
                val fmt = exoPlayer.videoFormat
                if (fmt != null && (fmt.height > 0 || fmt.width > 0)) {
                    val label = VideoQualityHelper.formatResolutionLabel(fmt.height, fmt.width)
                    if (label.isNotBlank()) onActiveQualityChanged(label)
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.height > 0 || videoSize.width > 0) {
                    val label = VideoQualityHelper.formatResolutionLabel(videoSize.height, videoSize.width)
                    if (label.isNotBlank()) onActiveQualityChanged(label)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                onPlaybackStateChanged(isPlaying, exoPlayer.playbackState == Player.STATE_BUFFERING)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val buffering = playbackState == Player.STATE_BUFFERING
                onPlaybackStateChanged(exoPlayer.isPlaying, buffering)
                if (playbackState == Player.STATE_ENDED && !loopEnabled) {
                    onVideoEnded()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                playerError = when (error.errorCode) {
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                    -> "تعذر الاتصال بمصدر الفيديو. تأكد من الإنترنت وحاول مجدداً."
                    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                    -> "صيغة الفيديو غير مدعومة على هذا الجهاز."
                    else -> "تعذر تشغيل الفيديو (${error.errorCodeName})."
                }
                onPlaybackStateChanged(false, false)
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            val buf = if (dur > 0L) {
                (exoPlayer.bufferedPosition.coerceAtLeast(0L).toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            } else 0f
            if (pos > 0L) onProgressUpdate(pos, dur, buf)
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
                        useController = false
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                    }
                },
                update = { view ->
                    if (view.player != exoPlayer) view.player = exoPlayer
                    view.useController = false
                },
                modifier = Modifier.fillMaxSize(),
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
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
