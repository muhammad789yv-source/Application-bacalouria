package com.example.ui.whiteboard

import android.Manifest
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CropLandscape
import androidx.compose.material.icons.filled.CropPortrait
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Rectangle
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wallpaper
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.AiRepository
import com.example.data.AiStudyMode
import com.example.data.FileBlobRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private val StudioBackdropTop = Color(0xFF070C17)
private val StudioBackdropBottom = Color(0xFF0F172A)
private val StudioSurface = Color(0xFF131C2E)
private val StudioSurfaceElevated = Color(0xFF1B2740)
private val StudioAccent = Color(0xFF38BDF8)
private val StudioTeal = Color(0xFF14B8A6)
private val StudioBorder = Color(0x28FFFFFF)

@Composable
fun WhiteboardScreen(
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    aiRepository: AiRepository? = null,
) {
    val context = LocalContext.current
    val currentView = LocalView.current
    val scope = rememberCoroutineScope()

    val slides = remember { mutableStateListOf(WhiteboardSlide()) }
    var currentSlideIndex by remember { mutableIntStateOf(0) }
    val safeIndex = currentSlideIndex.coerceIn(0, (slides.size - 1).coerceAtLeast(0))
    val currentSlide = slides[safeIndex]

    var selectedTool by remember { mutableStateOf(WhiteboardTool.PEN) }
    var eraserMode by remember { mutableStateOf(EraserMode.OBJECT) }
    var eraserRadiusRatio by remember { mutableFloatStateOf(0.052f) }
    var eraserCursor by remember { mutableStateOf<NormalizedPoint?>(null) }
    var selectedColor by remember { mutableIntStateOf(WHITEBOARD_COLORS.first()) }
    var strokeWidthRatio by remember { mutableFloatStateOf(0.0085f) }
    var showStrokePanel by remember { mutableStateOf(false) }
    var showBgMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showRecSettings by remember { mutableStateOf(false) }

    // Recording preferences (persisted)
    var recConfig by remember { mutableStateOf(loadWhiteboardRecordingConfig(context)) }

    // Live drawing states (mutable backing buffers avoid O(n^2) list copies on every touch sample)
    var activeStroke by remember { mutableStateOf<StrokeElement?>(null) }
    val activeStrokePoints = remember { ArrayList<NormalizedPoint>(256) }
    var drawRevision by remember { mutableIntStateOf(0) }
    var activeShape by remember { mutableStateOf<ShapeElement?>(null) }
    var laserPoints by remember { mutableStateOf<List<LaserPoint>>(emptyList()) }
    var laserTick by remember { mutableLongStateOf(0L) }
    val laserBuffer = remember { ArrayDeque<LaserPoint>(48) }
    var showBoardAiDialog by remember { mutableStateOf(false) }
    var boardAiPrompt by remember { mutableStateOf("اشرح ما على السبورة وحل المسألة خطوة بخطوة") }
    var boardAiReply by remember { mutableStateOf("") }
    var boardAiLoading by remember { mutableStateOf(false) }
    var boardAiError by remember { mutableStateOf<String?>(null) }

    // Optional imported worksheet bitmaps cached per slideId
    val slideBitmaps = remember { mutableMapOf<String, Bitmap>() }
    var bitmapVersion by remember { mutableIntStateOf(0) }

    // Text annotation modal
    var pendingTextPos by remember { mutableStateOf<NormalizedPoint?>(null) }
    var textInput by remember { mutableStateOf("") }

    // Video Recording states
    val hasMicPermission = {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    var micGranted by remember { mutableStateOf(hasMicPermission()) }
    var activeRecorder by remember { mutableStateOf<WhiteboardVideoRecorder?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var isFinalizingVideo by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableLongStateOf(0L) }
    var savedResult by remember { mutableStateOf<RecordedVideoResult?>(null) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var lastCanvasIsLandscape by remember { mutableStateOf(false) }

    // Keep thread-safe live getters for the encoder thread
    val liveSlideLabel by rememberUpdatedState("${safeIndex + 1}/${slides.size}")
    val liveToolLabel by rememberUpdatedState(selectedTool.labelAr)
    val liveColor by rememberUpdatedState(selectedColor)

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        micGranted = granted
        val updated = recConfig.copy(withAudio = granted)
        recConfig = updated
        saveWhiteboardRecordingConfig(context, updated)
        onNotify(
            if (granted) "تم تفعيل الميكروفون لتسجيل صوتك مع الشرح"
            else "سيتم تسجيل الفيديو بدون صوت (يمكنك السماح لاحقاً من الإعدادات).",
        )
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val raw = BitmapFactory.decodeStream(stream) ?: return@runCatching null
                            val maxDim = 1440
                            val scale = minOf(maxDim.toFloat() / raw.width.toFloat(), maxDim.toFloat() / raw.height.toFloat(), 1f)
                            val scaled = if (scale < 1f) {
                                val nw = (raw.width * scale).toInt().coerceAtLeast(1)
                                val nh = (raw.height * scale).toInt().coerceAtLeast(1)
                                Bitmap.createScaledBitmap(raw, nw, nh, true)
                                    .also { if (it !== raw) raw.recycle() }
                            } else {
                                raw
                            }
                            val file = File(context.cacheDir, "wb_bg_${currentSlide.id}.jpg")
                            FileOutputStream(file).use { out -> scaled.compress(Bitmap.CompressFormat.JPEG, 90, out) }
                            scaled
                        }
                    }.getOrNull()
                }
                if (decoded != null) {
                    slideBitmaps[currentSlide.id] = decoded
                    bitmapVersion++
                    onNotify("تم إضافة الصورة إلى خلفية السبورة.")
                } else {
                    onNotify("تعذر تحميل الصورة المختارة.")
                }
            }
        }
    }

    fun currentSnapshot(): WhiteboardRenderSnapshot = WhiteboardRenderSnapshot(
        slide = currentSlide,
        activeStroke = activeStroke,
        activeShape = activeShape,
        laserPoints = laserPoints,
        backgroundBitmap = slideBitmaps[currentSlide.id],
    )

    // Push live changes to active recorder immediately
    LaunchedEffect(
        currentSlide,
        activeStroke,
        activeShape,
        laserPoints,
        bitmapVersion,
        isRecording,
    ) {
        activeRecorder?.updateSnapshot(currentSnapshot())
    }

    // Fade laser pointer smoothly when active
    LaunchedEffect(laserPoints.isNotEmpty()) {
        while (laserPoints.isNotEmpty()) {
            val now = System.currentTimeMillis()
            laserTick = now
            val pruned = laserPoints.filter { now - it.timestampMs < 950L }
            if (pruned.size != laserPoints.size) {
                laserPoints = pruned
            }
            delay(40L)
        }
    }

    // Poll elapsed recording timer
    LaunchedEffect(isRecording, isPaused) {
        while (isRecording) {
            elapsedSec = (activeRecorder?.elapsedMillis() ?: 0L) / 1000L
            delay(250L)
        }
    }

    // Keep screen awake during teaching/recording
    DisposableEffect(currentView, isRecording) {
        val prev = currentView.keepScreenOn
        currentView.keepScreenOn = true
        onDispose {
            currentView.keepScreenOn = prev
        }
    }

    // Cleanup recorder and bitmaps on screen exit
    DisposableEffect(Unit) {
        onDispose {
            activeRecorder?.abort()
            slideBitmaps.values.forEach { if (!it.isRecycled) it.recycle() }
            slideBitmaps.clear()
        }
    }

    BackHandler {
        if (isRecording) {
            showExitConfirm = true
        } else {
            onBack()
        }
    }

    val startRecording: () -> Unit = {
        if (!isRecording && !isFinalizingVideo) {
            val useAudio = recConfig.withAudio && hasMicPermission()
            val (encW, encH) = recConfig.resolveDimensions(lastCanvasIsLandscape)
            val initialSnap = currentSnapshot()
            isFinalizingVideo = true
            scope.launch {
                val recorder = WhiteboardVideoRecorder(
                    context = context,
                    width = encW,
                    height = encH,
                    fps = recConfig.fps,
                    bitrate = recConfig.resolvedBitrate(),
                    withAudio = useAudio,
                    captureFullStudio = recConfig.captureFullStudio,
                    showSlideBadge = recConfig.showSlideBadge,
                    showTimerBadge = recConfig.showTimerBadge,
                    showBrandTag = recConfig.showBrandTag,
                    slideLabelProvider = { liveSlideLabel },
                    activeToolLabelProvider = { liveToolLabel },
                    activeColorProvider = { liveColor },
                )
                val result = withContext(Dispatchers.IO) {
                    recorder.start(initialSnap)
                }
                isFinalizingVideo = false
                result.onSuccess {
                    activeRecorder = recorder
                    isRecording = true
                    isPaused = false
                    elapsedSec = 0L
                    val modeText = if (recConfig.captureFullStudio) "كامل الشاشة" else "السبورة فقط"
                    onNotify("بدأ التسجيل (${encW}×${encH} • $modeText${if (useAudio) " • صوت" else " • صامت"})")
                }.onFailure { err ->
                    onNotify(err.localizedMessage ?: "تعذر بدء مسجل الفيديو على هذا الجهاز.")
                }
            }
        }
    }

    val stopRecording: () -> Unit = {
        val rec = activeRecorder
        if (rec != null && isRecording) {
            isRecording = false
            isPaused = false
            isFinalizingVideo = true
            scope.launch {
                val res = withContext(Dispatchers.IO) { rec.stopAndSaveToGallery() }
                activeRecorder = null
                isFinalizingVideo = false
                res.onSuccess { info ->
                    savedResult = info
                }.onFailure { err ->
                    onNotify(err.localizedMessage ?: "تعذر حفظ الفيديو.")
                }
            }
        }
    }

    fun updateSlide(transform: (WhiteboardSlide) -> WhiteboardSlide) {
        slides[safeIndex] = transform(slides[safeIndex])
    }

    val recPulseColor by animateColorAsState(
        targetValue = if (isRecording && !isPaused) Color(0xFFDC2626) else Color(0xFFB45309),
        label = "rec_pulse",
    )
    // Only run the infinite blinking animation while actively recording (saves GPU/CPU when idle).
    val blinkAlpha = if (isRecording && !isPaused) {
        val infiniteTransition = rememberInfiniteTransition(label = "rec_blink")
        val animated by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
            label = "blink",
        )
        animated
    } else {
        1f
    }

    val effectiveMicOn = recConfig.withAudio && micGranted

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(StudioBackdropTop, StudioBackdropBottom)),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Floating Modern Studio Header
        Surface(
            color = StudioSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, StudioBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .shadow(10.dp, RoundedCornerShape(22.dp), clip = false),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(
                    onClick = { if (isRecording) showExitConfirm = true else onBack() },
                    modifier = Modifier.testTag("whiteboard_back_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "العودة",
                        tint = Color.White,
                    )
                }

                // Sleek Slide Switcher Pill
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = StudioSurfaceElevated,
                    border = BorderStroke(1.dp, StudioBorder),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (safeIndex > 0) currentSlideIndex = safeIndex - 1 },
                            enabled = safeIndex > 0,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "الشريحة السابقة",
                                tint = if (safeIndex > 0) Color.White else Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = "${safeIndex + 1} / ${slides.size}",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium.copy(textDirection = TextDirection.Ltr),
                            fontWeight = FontWeight.Bold,
                        )
                        IconButton(
                            onClick = {
                                if (safeIndex < slides.lastIndex) {
                                    currentSlideIndex = safeIndex + 1
                                } else {
                                    slides.add(WhiteboardSlide(background = currentSlide.background))
                                    currentSlideIndex = slides.lastIndex
                                }
                            },
                            modifier = Modifier.testTag("whiteboard_next_or_add_slide"),
                        ) {
                            Icon(
                                if (safeIndex < slides.lastIndex) Icons.AutoMirrored.Filled.ArrowBack else Icons.Filled.Add,
                                contentDescription = if (safeIndex < slides.lastIndex) "الشريحة التالية" else "شريحة جديدة",
                                tint = StudioAccent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                // Recording Settings Gear
                IconButton(
                    onClick = { showRecSettings = true },
                    enabled = !isRecording,
                    modifier = Modifier.testTag("whiteboard_rec_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "إعدادات تسجيل الفيديو",
                        tint = if (isRecording) Color.White.copy(alpha = 0.3f) else StudioAccent,
                        modifier = Modifier.size(22.dp),
                    )
                }

                // Mic Toggle
                IconButton(
                    onClick = {
                        if (!effectiveMicOn && !hasMicPermission()) {
                            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            val next = !recConfig.withAudio
                            recConfig = recConfig.copy(withAudio = next)
                            saveWhiteboardRecordingConfig(context, recConfig)
                            onNotify(if (next) "الميكروفون مفعّل" else "الميكروفون مكتوم")
                        }
                    },
                    enabled = !isRecording,
                    modifier = Modifier.testTag("whiteboard_mic_button"),
                ) {
                    Icon(
                        imageVector = if (effectiveMicOn) Icons.Filled.Mic else Icons.Filled.MicOff,
                        contentDescription = "تبديل الميكروفون",
                        tint = if (effectiveMicOn) Color(0xFF34D399) else Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(21.dp),
                    )
                }

                // Record / Live Control Pill
                if (!isRecording) {
                    Button(
                        onClick = startRecording,
                        enabled = !isFinalizingVideo,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFEF4444),
                            contentColor = Color.White,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("whiteboard_record_button"),
                    ) {
                        Icon(Icons.Filled.FiberManualRecord, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("تسجيل", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = recPulseColor,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 10.dp, end = 2.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .alpha(if (isPaused) 1f else blinkAlpha)
                                    .background(Color.White, CircleShape),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = formatMmSs(elapsedSec),
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium.copy(textDirection = TextDirection.Ltr),
                                fontWeight = FontWeight.Bold,
                            )
                            IconButton(
                                onClick = {
                                    val next = !isPaused
                                    isPaused = next
                                    activeRecorder?.setPaused(next)
                                },
                                modifier = Modifier.testTag("whiteboard_pause_button"),
                            ) {
                                Icon(
                                    imageVector = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                    contentDescription = if (isPaused) "استئناف" else "إيقاف مؤقت",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                onClick = stopRecording,
                                modifier = Modifier.testTag("whiteboard_stop_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = "إيقاف وحفظ الفيديو",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                // Overflow Menu
                Box {
                    IconButton(onClick = { showOverflowMenu = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "خيارات السبورة", tint = Color.White)
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("إعدادات تسجيل الفيديو") },
                            leadingIcon = { Icon(Icons.Filled.Videocam, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                showRecSettings = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("تغيير خلفية السبورة") },
                            leadingIcon = { Icon(Icons.Filled.Wallpaper, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                showBgMenu = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("إدراج صورة سؤال / ورقة") },
                            leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("حفظ السبورة كصورة PNG") },
                            leadingIcon = { Icon(Icons.Filled.CameraAlt, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                val (pw, ph) = recConfig.resolveDimensions(lastCanvasIsLandscape)
                                scope.launch {
                                    val res = withContext(Dispatchers.IO) {
                                        saveWhiteboardSnapshotPng(context, currentSnapshot(), width = pw, height = ph)
                                    }
                                    res.onSuccess {
                                        onNotify("تم حفظ صورة السبورة (${pw}×${ph}) في المعرض.")
                                    }.onFailure { err ->
                                        onNotify(err.localizedMessage ?: "تعذر حفظ الصورة.")
                                    }
                                }
                            },
                        )
                        if (aiRepository != null) {
                            DropdownMenuItem(
                                text = { Text("اسأل AI عن السبورة") },
                                leadingIcon = { Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = StudioAccent) },
                                onClick = {
                                    showOverflowMenu = false
                                    boardAiError = null
                                    boardAiReply = ""
                                    showBoardAiDialog = true
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("نسخ الشريحة الحالية (تكرار)") },
                            leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                val copy = WhiteboardSlide(
                                    background = currentSlide.background,
                                    elements = currentSlide.elements.toList(),
                                )
                                slideBitmaps[currentSlide.id]?.takeUnless { it.isRecycled }?.let { bmp ->
                                    slideBitmaps[copy.id] = bmp
                                }
                                slides.add(safeIndex + 1, copy)
                                currentSlideIndex = safeIndex + 1
                                onNotify("تم تكرار الشريحة (${slides.size} شرائح)")
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("مسح الشريحة الحالية") },
                            leadingIcon = { Icon(Icons.Filled.DeleteSweep, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                slideBitmaps.remove(currentSlide.id)
                                bitmapVersion++
                                updateSlide {
                                    it.copy(
                                        elements = emptyList(),
                                        redoStack = emptyList(),
                                        undoHistory = (it.undoHistory + listOf(it.elements)).takeLast(40),
                                        redoHistory = emptyList(),
                                    )
                                }
                            },
                        )
                        if (slides.size > 1) {
                            DropdownMenuItem(
                                text = { Text("حذف الشريحة") },
                                leadingIcon = {
                                    Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    slideBitmaps.remove(currentSlide.id)
                                    slides.removeAt(safeIndex)
                                    currentSlideIndex = safeIndex.coerceAtMost(slides.lastIndex)
                                },
                            )
                        }
                    }
                }
            }
        }

        // Background Chips + Quick Recording Profile Badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(BoardBackground.entries, key = { it.name }) { bg ->
                    val selected = currentSlide.background == bg
                    Surface(
                        onClick = {
                            updateSlide { it.copy(background = bg) }
                            selectedColor = bg.defaultInk
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) StudioSurfaceElevated else Color.White.copy(alpha = 0.04f),
                        border = BorderStroke(
                            1.dp,
                            if (selected) StudioAccent else StudioBorder,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(34.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(bg.bgColor),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                                modifier = Modifier.size(12.dp),
                            ) {}
                            Text(
                                text = bg.labelAr,
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Clickable Recording Mode/Aspect Summary Chip
            Surface(
                onClick = { if (!isRecording) showRecSettings = true },
                shape = RoundedCornerShape(999.dp),
                color = if (isRecording) Color(0xFFDC2626).copy(alpha = 0.25f) else StudioAccent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, if (isRecording) Color(0xFFEF4444) else StudioAccent.copy(alpha = 0.45f)),
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = when (recConfig.orientation) {
                            WhiteboardRecOrientation.LANDSCAPE -> Icons.Filled.CropLandscape
                            WhiteboardRecOrientation.PORTRAIT -> Icons.Filled.CropPortrait
                            WhiteboardRecOrientation.AUTO -> Icons.Filled.ScreenRotation
                        },
                        contentDescription = null,
                        tint = if (isRecording) Color(0xFFFCA5A5) else StudioAccent,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (isRecording) {
                            if (isPaused) "مؤقت" else "مباشر"
                        } else {
                            "${recConfig.orientation.shortLabelAr} • ${if (recConfig.captureFullStudio) "كامل" else "سبورة"}"
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }

        // Main Interactive Drawing Stage (respects 16:9 / 9:16 preview framing!)
        val latestTool by rememberUpdatedState(selectedTool)
        val latestEraserMode by rememberUpdatedState(eraserMode)
        val latestEraserRadius by rememberUpdatedState(eraserRadiusRatio)
        val latestColor by rememberUpdatedState(selectedColor)
        val latestWidthRatio by rememberUpdatedState(strokeWidthRatio)

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            val availW = maxWidth
            val availH = maxHeight
            lastCanvasIsLandscape = availW > availH

            val (frameW, frameH) = remember(availW, availH, recConfig.orientation) {
                when (recConfig.orientation) {
                    WhiteboardRecOrientation.AUTO -> availW to availH
                    WhiteboardRecOrientation.LANDSCAPE -> {
                        val targetRatio = 16f / 9f
                        val wVal = availW.value
                        val hVal = availH.value
                        if (wVal / hVal > targetRatio) {
                            (hVal * targetRatio).dp to availH
                        } else {
                            availW to (wVal / targetRatio).dp
                        }
                    }
                    WhiteboardRecOrientation.PORTRAIT -> {
                        val targetRatio = 9f / 16f
                        val wVal = availW.value
                        val hVal = availH.value
                        if (wVal / hVal > targetRatio) {
                            (hVal * targetRatio).dp to availH
                        } else {
                            availW to (wVal / targetRatio).dp
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .width(frameW)
                    .height(frameH)
                    .shadow(14.dp, RoundedCornerShape(22.dp), clip = false)
                    .clip(RoundedCornerShape(22.dp))
                    .border(
                        width = if (isRecording && !isPaused) 2.5.dp else 1.2.dp,
                        color = if (isRecording && !isPaused) Color(0xFFEF4444) else StudioAccent.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(22.dp),
                    )
                    .pointerInput(safeIndex) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val wPx = size.width.toFloat().coerceAtLeast(1f)
                            val hPx = size.height.toFloat().coerceAtLeast(1f)
                            val startPt = NormalizedPoint(
                                (down.position.x / wPx).coerceIn(0f, 1f),
                                (down.position.y / hPx).coerceIn(0f, 1f),
                            )
                            val tool = latestTool
                            val color = latestColor
                            val widthRatio = latestWidthRatio
                            val currentEraserMode = latestEraserMode
                            val currentEraserRadius = latestEraserRadius

                            if (tool == WhiteboardTool.TEXT) {
                                down.consume()
                                pendingTextPos = NormalizedPoint(
                                    startPt.x.coerceIn(0.03f, 0.86f),
                                    startPt.y.coerceIn(0.05f, 0.90f),
                                )
                                textInput = ""
                                return@awaitEachGesture
                            }

                            down.consume()
                            val snapshotBeforeGesture = slides[safeIndex].elements
                            var objectEraseRemovedAny = false
                            var lastErasePt = startPt

                            fun interpolatePoints(a: NormalizedPoint, b: NormalizedPoint, step: Float): List<NormalizedPoint> {
                                val dx = b.x - a.x
                                val dy = b.y - a.y
                                val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                                if (dist <= step) return listOf(b)
                                val steps = (dist / step).toInt().coerceIn(1, 24)
                                return (1..steps).map { i ->
                                    val t = i.toFloat() / steps.toFloat()
                                    NormalizedPoint(a.x + dx * t, a.y + dy * t)
                                }
                            }

                            fun eraseObjectsAlong(from: NormalizedPoint, to: NormalizedPoint) {
                                val pts = listOf(from) + interpolatePoints(from, to, (currentEraserRadius * 0.45f).coerceAtLeast(0.012f))
                                val cur = slides[safeIndex].elements
                                val kept = cur.filterNot { el -> pts.any { p -> hitTestBoardElement(el, p, currentEraserRadius) } }
                                if (kept.size != cur.size) {
                                    objectEraseRemovedAny = true
                                    updateSlide { it.copy(elements = kept) }
                                }
                            }

                            when (tool) {
                                WhiteboardTool.PEN, WhiteboardTool.HIGHLIGHTER -> {
                                    activeStrokePoints.clear()
                                    activeStrokePoints.add(startPt)
                                    activeStroke = StrokeElement(
                                        points = activeStrokePoints,
                                        color = color,
                                        widthRatio = widthRatio,
                                        isHighlighter = tool == WhiteboardTool.HIGHLIGHTER,
                                        isEraser = false,
                                    )
                                    drawRevision++
                                }
                                WhiteboardTool.ERASER -> {
                                    eraserCursor = startPt
                                    if (currentEraserMode == EraserMode.OBJECT) {
                                        eraseObjectsAlong(startPt, startPt)
                                    } else {
                                        activeStrokePoints.clear()
                                        activeStrokePoints.add(startPt)
                                        activeStroke = StrokeElement(
                                            points = activeStrokePoints,
                                            color = color,
                                            widthRatio = (currentEraserRadius * 2.1f).coerceAtLeast(0.032f),
                                            isHighlighter = false,
                                            isEraser = true,
                                        )
                                        drawRevision++
                                    }
                                }
                                WhiteboardTool.LASER -> {
                                    if (laserBuffer.size >= 45) laserBuffer.removeFirst()
                                    laserBuffer.addLast(LaserPoint(startPt, System.currentTimeMillis()))
                                    laserPoints = laserBuffer.toList()
                                }
                                WhiteboardTool.LINE, WhiteboardTool.RECTANGLE, WhiteboardTool.CIRCLE, WhiteboardTool.ARROW -> {
                                    activeShape = ShapeElement(
                                        tool = tool,
                                        start = startPt,
                                        end = startPt,
                                        color = color,
                                        widthRatio = widthRatio,
                                    )
                                }
                                WhiteboardTool.TEXT -> Unit
                            }

                            val dragged = drag(down.id) { change ->
                                change.consume()
                                val np = NormalizedPoint(
                                    (change.position.x / wPx).coerceIn(0f, 1f),
                                    (change.position.y / hPx).coerceIn(0f, 1f),
                                )
                                when (tool) {
                                    WhiteboardTool.PEN, WhiteboardTool.HIGHLIGHTER -> {
                                        val last = activeStrokePoints.lastOrNull()
                                        if (last == null || kotlin.math.abs(np.x - last.x) + kotlin.math.abs(np.y - last.y) >= 0.0018f) {
                                            activeStrokePoints.add(np)
                                            drawRevision++
                                        }
                                    }
                                    WhiteboardTool.ERASER -> {
                                        eraserCursor = np
                                        if (currentEraserMode == EraserMode.OBJECT) {
                                            eraseObjectsAlong(lastErasePt, np)
                                        } else {
                                            val interp = interpolatePoints(lastErasePt, np, 0.012f)
                                            activeStrokePoints.addAll(interp)
                                            drawRevision++
                                        }
                                        lastErasePt = np
                                    }
                                    WhiteboardTool.LASER -> {
                                        if (laserBuffer.size >= 45) laserBuffer.removeFirst()
                                        laserBuffer.addLast(LaserPoint(np, System.currentTimeMillis()))
                                        laserPoints = laserBuffer.toList()
                                    }
                                    WhiteboardTool.LINE, WhiteboardTool.RECTANGLE, WhiteboardTool.CIRCLE, WhiteboardTool.ARROW -> {
                                        activeShape = activeShape?.copy(end = np)
                                    }
                                    WhiteboardTool.TEXT -> Unit
                                }
                            }

                            eraserCursor = null

                            if (tool == WhiteboardTool.ERASER && currentEraserMode == EraserMode.OBJECT) {
                                if (objectEraseRemovedAny) {
                                    updateSlide {
                                        it.copy(
                                            undoHistory = (it.undoHistory + listOf(snapshotBeforeGesture)).takeLast(40),
                                            redoHistory = emptyList(),
                                            redoStack = emptyList(),
                                        )
                                    }
                                }
                            } else if (dragged) {
                                activeStroke?.let { st ->
                                    val finalized = st.copy(points = activeStrokePoints.toList())
                                    updateSlide {
                                        it.copy(
                                            elements = it.elements + finalized,
                                            undoHistory = (it.undoHistory + listOf(snapshotBeforeGesture)).takeLast(40),
                                            redoHistory = emptyList(),
                                            redoStack = emptyList(),
                                        )
                                    }
                                    activeStroke = null
                                    activeStrokePoints.clear()
                                    drawRevision++
                                }
                                activeShape?.let { sh ->
                                    updateSlide {
                                        it.copy(
                                            elements = it.elements + sh,
                                            undoHistory = (it.undoHistory + listOf(snapshotBeforeGesture)).takeLast(40),
                                            redoHistory = emptyList(),
                                            redoStack = emptyList(),
                                        )
                                    }
                                    activeShape = null
                                }
                            } else {
                                activeStroke?.let { st ->
                                    val finalized = st.copy(points = activeStrokePoints.toList())
                                    updateSlide {
                                        it.copy(
                                            elements = it.elements + finalized,
                                            undoHistory = (it.undoHistory + listOf(snapshotBeforeGesture)).takeLast(40),
                                            redoHistory = emptyList(),
                                            redoStack = emptyList(),
                                        )
                                    }
                                }
                                activeStroke = null
                                activeStrokePoints.clear()
                                activeShape = null
                                drawRevision++
                            }
                        }
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val nowMs = if (laserTick > 0L) laserTick else System.currentTimeMillis()
                    @Suppress("UNUSED_EXPRESSION")
                    bitmapVersion
                    @Suppress("UNUSED_EXPRESSION")
                    drawRevision
                    val snap = WhiteboardRenderSnapshot(
                        slide = currentSlide,
                        activeStroke = activeStroke,
                        activeShape = activeShape,
                        laserPoints = laserPoints,
                        backgroundBitmap = slideBitmaps[currentSlide.id],
                        eraserCursor = eraserCursor,
                        eraserCursorRadiusRatio = eraserRadiusRatio,
                    )
                    drawIntoCanvas { composeCanvas ->
                        renderWhiteboardFrame(
                            canvas = composeCanvas.nativeCanvas,
                            width = size.width.toInt(),
                            height = size.height.toInt(),
                            snapshot = snap,
                            nowMs = nowMs,
                        )
                    }
                }

                // Refined empty state overlay
                if (currentSlide.elements.isEmpty() && activeStroke == null && activeShape == null && !slideBitmaps.containsKey(currentSlide.id)) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (currentSlide.background.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f),
                        modifier = Modifier.align(Alignment.Center).padding(16.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Filled.Draw,
                                contentDescription = null,
                                tint = if (currentSlide.background.isDark) Color.White.copy(alpha = 0.5f) else Color.Black.copy(alpha = 0.35f),
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                text = if (selectedTool == WhiteboardTool.TEXT) {
                                    "اضغط في أي مكان لكتابة نص أو معادلة"
                                } else {
                                    "مساحتك جاهزة للشرح والتسجيل"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (currentSlide.background.isDark) Color.White.copy(alpha = 0.65f) else Color.Black.copy(alpha = 0.55f),
                            )
                            Text(
                                text = "اضغط على أيقونة الإعدادات لاختيار أفقي أو تصوير كامل",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (currentSlide.background.isDark) Color.White.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.4f),
                            )
                        }
                    }
                }

                // Finalizing MP4 overlay
                if (isFinalizingVideo) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(color = StudioAccent)
                            Text(
                                text = "جاري تجهيز وحفظ الفيديو MP4...",
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        // Sleek Floating Bottom Studio Tool Dock
        Surface(
            color = StudioSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, StudioBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .shadow(12.dp, RoundedCornerShape(24.dp), clip = false),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Inline Smooth Eraser Mode & Size Bar (shown when Eraser is active)
                AnimatedVisibility(visible = selectedTool == WhiteboardTool.ERASER) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            EraserMode.entries.forEach { mode ->
                                val active = eraserMode == mode
                                Surface(
                                    onClick = { eraserMode = mode },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (active) Color(0xFF0284C7) else StudioSurfaceElevated,
                                    border = BorderStroke(1.dp, if (active) StudioAccent else StudioBorder),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(36.dp)
                                        .testTag("whiteboard_eraser_mode_${mode.name.lowercase()}"),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                    ) {
                                        Text(
                                            text = if (mode == EraserMode.OBJECT) "كاملة (الخط كله)" else "دقيقة (ناعمة)",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            Surface(
                                onClick = {
                                    if (currentSlide.elements.isNotEmpty() || slideBitmaps.containsKey(currentSlide.id)) {
                                        val prev = currentSlide.elements
                                        slideBitmaps.remove(currentSlide.id)
                                        bitmapVersion++
                                        updateSlide {
                                            it.copy(
                                                elements = emptyList(),
                                                redoStack = emptyList(),
                                                undoHistory = (it.undoHistory + listOf(prev)).takeLast(40),
                                                redoHistory = emptyList(),
                                            )
                                        }
                                        onNotify("تم مسح الشريحة (اضغط تراجع لاسترجاعها)")
                                    }
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFFDC2626).copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(36.dp)
                                    .testTag("whiteboard_clear_slide_pill"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.DeleteSweep,
                                        contentDescription = "مسح الشريحة",
                                        tint = Color(0xFFFCA5A5),
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "مسح الكل",
                                        color = Color(0xFFFECACA),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "حجم الممحاة",
                                color = Color.White.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Slider(
                                value = eraserRadiusRatio,
                                onValueChange = { eraserRadiusRatio = it },
                                valueRange = 0.024f..0.11f,
                                colors = SliderDefaults.colors(
                                    thumbColor = StudioAccent,
                                    activeTrackColor = StudioAccent,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                                ),
                                modifier = Modifier.weight(1f).height(26.dp),
                            )
                            Box(
                                modifier = Modifier
                                    .size((eraserRadiusRatio * 340f).coerceIn(14f, 34f).dp)
                                    .background(StudioAccent.copy(alpha = 0.25f), CircleShape)
                                    .border(1.5.dp, StudioAccent, CircleShape),
                            )
                        }
                    }
                }

                // Expandable Stroke Thickness Bar with quick presets
                AnimatedVisibility(visible = showStrokePanel && selectedTool != WhiteboardTool.ERASER) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("سُمك الخط", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            listOf("رفيع" to 0.0045f, "متوسط" to 0.0085f, "عريض" to 0.0155f).forEach { (label, ratio) ->
                                val active = kotlin.math.abs(strokeWidthRatio - ratio) < 0.0015f
                                Surface(
                                    onClick = { strokeWidthRatio = ratio },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (active) StudioTeal else StudioSurfaceElevated,
                                    border = BorderStroke(1.dp, if (active) Color(0xFF5EEAD4) else StudioBorder),
                                ) {
                                    Text(
                                        text = label,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            Surface(
                                shape = CircleShape,
                                color = Color(selectedColor),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                                modifier = Modifier.size((strokeWidthRatio * 1200f).coerceIn(8f, 26f).dp),
                            ) {}
                        }
                        Slider(
                            value = strokeWidthRatio,
                            onValueChange = { strokeWidthRatio = it },
                            valueRange = 0.003f..0.024f,
                            colors = SliderDefaults.colors(
                                thumbColor = StudioAccent,
                                activeTrackColor = StudioAccent,
                                inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                            ),
                            modifier = Modifier.fillMaxWidth().height(28.dp),
                        )
                    }
                }

                // Color Palette + Stroke Toggle + Undo/Redo
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items(WHITEBOARD_COLORS) { colorInt ->
                            val isSelected = selectedColor == colorInt
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(if (isSelected) 34.dp else 28.dp)
                                    .clip(CircleShape)
                                    .background(Color(colorInt))
                                    .border(
                                        width = if (isSelected) 3.dp else 1.2.dp,
                                        color = if (isSelected) StudioAccent else Color.White.copy(alpha = 0.4f),
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        selectedColor = colorInt
                                        if (selectedTool == WhiteboardTool.ERASER) {
                                            selectedTool = WhiteboardTool.PEN
                                        }
                                    },
                            )
                        }
                    }

                    // Stroke preview dot button
                    IconButton(onClick = { showStrokePanel = !showStrokePanel }) {
                        Surface(
                            shape = CircleShape,
                            color = if (showStrokePanel) StudioAccent.copy(alpha = 0.25f) else StudioSurfaceElevated,
                            border = BorderStroke(1.dp, if (showStrokePanel) StudioAccent else StudioBorder),
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Box(
                                    modifier = Modifier
                                        .size((strokeWidthRatio * 1000f).coerceIn(7f, 18f).dp)
                                        .background(Color.White, CircleShape),
                                )
                            }
                        }
                    }
                    val canUndo = currentSlide.undoHistory.isNotEmpty() || currentSlide.elements.isNotEmpty()
                    val canRedo = currentSlide.redoHistory.isNotEmpty() || currentSlide.redoStack.isNotEmpty()
                    IconButton(
                        onClick = {
                            if (currentSlide.undoHistory.isNotEmpty()) {
                                val prevElements = currentSlide.undoHistory.last()
                                val currentElements = currentSlide.elements
                                updateSlide {
                                    it.copy(
                                        elements = prevElements,
                                        undoHistory = it.undoHistory.dropLast(1),
                                        redoHistory = (it.redoHistory + listOf(currentElements)).takeLast(40),
                                    )
                                }
                            } else if (currentSlide.elements.isNotEmpty()) {
                                val last = currentSlide.elements.last()
                                updateSlide {
                                    it.copy(
                                        elements = it.elements.dropLast(1),
                                        redoStack = it.redoStack + last,
                                    )
                                }
                            }
                        },
                        enabled = canUndo,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "تراجع",
                            tint = if (canUndo) Color.White else Color.White.copy(alpha = 0.28f),
                        )
                    }
                    IconButton(
                        onClick = {
                            if (currentSlide.redoHistory.isNotEmpty()) {
                                val nextElements = currentSlide.redoHistory.last()
                                val currentElements = currentSlide.elements
                                updateSlide {
                                    it.copy(
                                        elements = nextElements,
                                        redoHistory = it.redoHistory.dropLast(1),
                                        undoHistory = (it.undoHistory + listOf(currentElements)).takeLast(40),
                                    )
                                }
                            } else if (currentSlide.redoStack.isNotEmpty()) {
                                val restored = currentSlide.redoStack.last()
                                updateSlide {
                                    it.copy(
                                        elements = it.elements + restored,
                                        redoStack = it.redoStack.dropLast(1),
                                    )
                                }
                            }
                        },
                        enabled = canRedo,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "إعادة",
                            tint = if (canRedo) Color.White else Color.White.copy(alpha = 0.28f),
                        )
                    }
                }

                // Elevated Tool Selector Strip
                val toolItems: List<Triple<WhiteboardTool, ImageVector, String>> = remember {
                    listOf(
                        Triple(WhiteboardTool.PEN, Icons.Filled.Brush, "قلم"),
                        Triple(WhiteboardTool.HIGHLIGHTER, Icons.Filled.Draw, "تظليل"),
                        Triple(WhiteboardTool.ERASER, Icons.Filled.AutoFixHigh, "ممحاة"),
                        Triple(WhiteboardTool.LASER, Icons.Filled.Flare, "ليزر"),
                        Triple(WhiteboardTool.LINE, Icons.Filled.HorizontalRule, "خط"),
                        Triple(WhiteboardTool.RECTANGLE, Icons.Filled.Rectangle, "مستطيل"),
                        Triple(WhiteboardTool.CIRCLE, Icons.Filled.RadioButtonUnchecked, "دائرة"),
                        Triple(WhiteboardTool.ARROW, Icons.Filled.NorthEast, "سهم"),
                        Triple(WhiteboardTool.TEXT, Icons.Filled.TextFields, "نص"),
                    )
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                ) {
                    items(toolItems, key = { it.first.name }) { (tool, icon, label) ->
                        val active = selectedTool == tool
                        Surface(
                            onClick = { selectedTool = tool },
                            shape = RoundedCornerShape(16.dp),
                            color = if (active) StudioTeal else StudioSurfaceElevated,
                            border = BorderStroke(
                                1.2.dp,
                                if (active) Color(0xFF5EEAD4) else StudioBorder,
                            ),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    icon,
                                    contentDescription = label,
                                    tint = if (active) Color.White else Color.White.copy(alpha = 0.82f),
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = label,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Recording Settings Dialog
    if (showRecSettings) {
        WhiteboardRecordingSettingsDialog(
            config = recConfig,
            hasMicPermission = micGranted,
            isScreenLandscape = lastCanvasIsLandscape,
            onRequestMic = { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
            onSave = { updated ->
                recConfig = updated
                saveWhiteboardRecordingConfig(context, updated)
                showRecSettings = false
                onNotify("تم حفظ إعدادات التسجيل: ${updated.summaryAr()}")
            },
            onDismiss = { showRecSettings = false },
        )
    }

    // Background Style Picker Dialog
    if (showBgMenu) {
        AlertDialog(
            onDismissRequest = { showBgMenu = false },
            title = { Text("اختر خلفية السبورة", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BoardBackground.entries.forEach { bg ->
                        val selected = currentSlide.background == bg
                        Surface(
                            onClick = {
                                updateSlide { it.copy(background = bg) }
                                selectedColor = bg.defaultInk
                                showBgMenu = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(bg.bgColor),
                                    border = BorderStroke(1.dp, Color.Gray),
                                    modifier = Modifier.size(28.dp),
                                ) {}
                                Text(bg.labelAr, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBgMenu = false }) { Text("إغلاق") }
            },
        )
    }

    // Text Placement Dialog
    pendingTextPos?.let { pos ->
        AlertDialog(
            onDismissRequest = { pendingTextPos = null },
            title = { Text("إضافة نص على السبورة", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    label = { Text("اكتب الشرح أو المعادلة...") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    enabled = textInput.isNotBlank(),
                    onClick = {
                        val el = TextElement(
                            position = pos,
                            text = textInput.trim(),
                            color = selectedColor,
                        )
                        updateSlide {
                            it.copy(
                                elements = it.elements + el,
                                undoHistory = (it.undoHistory + listOf(it.elements)).takeLast(40),
                                redoHistory = emptyList(),
                                redoStack = emptyList(),
                            )
                        }
                        pendingTextPos = null
                    },
                ) {
                    Text("إضافة")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingTextPos = null }) { Text("إلغاء") }
            },
        )
    }

    // Saved Video Celebration Dialog
    savedResult?.let { info ->
        AlertDialog(
            onDismissRequest = { savedResult = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF059669))
                    Text("تم حفظ الفيديو في هاتفك!", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("الملف: ${info.displayName}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("المدة: ${formatMmSs(info.durationMs / 1000L)}", style = MaterialTheme.typography.bodySmall)
                    Text("الحجم: ${FileBlobRepository.formatBytes(info.sizeBytes)}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = if (info.hasAudio) "الصوت: مسجّل بالميكروفون ✓" else "الصوت: بدون صوت",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "المسار: Movies/BaccalaureateWhiteboard",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val shareUri = runCatching {
                            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", info.cacheFile)
                        }.getOrNull() ?: info.galleryUri
                        if (shareUri != null) {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "video/mp4"
                                putExtra(Intent.EXTRA_STREAM, shareUri)
                                putExtra(Intent.EXTRA_TEXT, "شرح درس عبر السبورة التفاعلية — تطبيق متراكم البكالوريا")
                                clipData = ClipData.newRawUri(info.displayName, shareUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(shareIntent, "مشاركة فيديو الشرح").apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                })
                            }.onFailure {
                                onNotify("تعذر فتح نافذة المشاركة.")
                            }
                        }
                    },
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مشاركة")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(
                        onClick = {
                            val playUri = runCatching {
                                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", info.cacheFile)
                            }.getOrNull() ?: info.galleryUri
                            if (playUri != null) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(playUri, "video/mp4")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                        },
                                    )
                                }.onFailure {
                                    onNotify("افتح الفيديو من تطبيق الاستوديو / المعرض.")
                                }
                            }
                        },
                    ) {
                        Text("تشغيل")
                    }
                    TextButton(onClick = { savedResult = null }) {
                        Text("متابعة")
                    }
                }
            },
        )
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("إيقاف التسجيل والخروج؟", fontWeight = FontWeight.Bold) },
            text = { Text("التسجيل يعمل الآن. هل تريد حفظ الفيديو قبل الخروج أم إلغاؤه؟") },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirm = false
                        stopRecording()
                    },
                ) {
                    Text("حفظ الفيديو")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showExitConfirm = false
                        activeRecorder?.abort()
                        activeRecorder = null
                        isRecording = false
                        onBack()
                    },
                ) {
                    Text("إلغاء والخروج")
                }
            },
        )
    }

    if (showBoardAiDialog && aiRepository != null) {
        AlertDialog(
            onDismissRequest = { if (!boardAiLoading) showBoardAiDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = StudioAccent)
                    Text("اسأل الذكاء الاصطناعي عن السبورة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = boardAiPrompt,
                        onValueChange = { boardAiPrompt = it },
                        label = { Text("ماذا تريد من المساعد؟") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (boardAiLoading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("جارٍ قراءة السبورة والحل...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (!boardAiError.isNullOrBlank()) {
                        Text(boardAiError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    if (boardAiReply.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = boardAiReply,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !boardAiLoading && boardAiPrompt.isNotBlank(),
                    onClick = {
                        boardAiError = null
                        boardAiReply = ""
                        boardAiLoading = true
                        val snap = currentSnapshot()
                        scope.launch {
                            val bmp = withContext(Dispatchers.Default) {
                                runCatching {
                                    val w = 1080
                                    val h = if (lastCanvasIsLandscape) 608 else 1440
                                    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                    val c = android.graphics.Canvas(b)
                                    renderWhiteboardFrame(c, w, h, snap, System.currentTimeMillis())
                                    b
                                }.getOrNull()
                            }
                            try {
                                aiRepository.streamChatReply(
                                    history = emptyList(),
                                    userMessage = boardAiPrompt.trim(),
                                    studyMode = AiStudyMode.EXPLAIN,
                                    imageBitmap = bmp,
                                    fastMode = false,
                                ).catch { e ->
                                    boardAiError = e.localizedMessage ?: "تعذر الاتصال بالمساعد الذكي."
                                }.collect { accumulated ->
                                    boardAiReply = accumulated
                                }
                            } catch (e: Exception) {
                                boardAiError = e.localizedMessage ?: "حدث خطأ أثناء التحليل."
                            } finally {
                                runCatching { bmp?.recycle() }
                                boardAiLoading = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("whiteboard_ai_analyze_button"),
                ) {
                    Text(if (boardAiLoading) "جارٍ التحليل..." else "تحليل السبورة")
                }
            },
            dismissButton = {
                TextButton(enabled = !boardAiLoading, onClick = { showBoardAiDialog = false }) { Text("إغلاق") }
            },
        )
    }
}

@Composable
private fun WhiteboardRecordingSettingsDialog(
    config: WhiteboardRecordingConfig,
    hasMicPermission: Boolean,
    isScreenLandscape: Boolean,
    onRequestMic: () -> Unit,
    onSave: (WhiteboardRecordingConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(config) { mutableStateOf(config) }
    val (previewW, previewH) = draft.resolveDimensions(isScreenLandscape)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Filled.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("إعدادات تسجيل الفيديو", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Capture Mode
                Text("منطقة التصوير", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SettingsOptionCard(
                        title = "الشاشة كاملة",
                        subtitle = "السبورة + الأدوات والمؤقت",
                        icon = Icons.Filled.Fullscreen,
                        selected = draft.captureFullStudio,
                        onClick = { draft = draft.copy(captureFullStudio = true) },
                        modifier = Modifier.weight(1f),
                    )
                    SettingsOptionCard(
                        title = "السبورة فقط",
                        subtitle = "لوحة شرح نظيفة بدون أشرطة",
                        icon = Icons.Filled.Draw,
                        selected = !draft.captureFullStudio,
                        onClick = { draft = draft.copy(captureFullStudio = false) },
                        modifier = Modifier.weight(1f),
                    )
                }

                // Orientation
                Text("الاتجاه والأبعاد", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    WhiteboardRecOrientation.entries.forEach { orient ->
                        val active = draft.orientation == orient
                        Surface(
                            onClick = { draft = draft.copy(orientation = orient) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = orient.labelAr,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Quality
                Text("جودة الفيديو", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WhiteboardRecQuality.entries.forEach { qual ->
                        val active = draft.quality == qual
                        Surface(
                            onClick = { draft = draft.copy(quality = qual) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = qual.labelAr,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                // FPS
                Text("نعومة الحركة (الإطارات)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(15, 24, 30).forEach { fps ->
                        val active = draft.fps == fps
                        Surface(
                            onClick = { draft = draft.copy(fps = fps) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$fps إطار",
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Toggles
                SettingSwitchRow(
                    title = "تسجيل صوت الميكروفون",
                    subtitle = if (hasMicPermission) "يسجّل شرحك الصوتي مع الفيديو" else "اضغط للسماح بالوصول للميكروفون",
                    checked = draft.withAudio && hasMicPermission,
                    onCheckedChange = { want ->
                        if (want && !hasMicPermission) {
                            onRequestMic()
                        } else {
                            draft = draft.copy(withAudio = want)
                        }
                    },
                )
                SettingSwitchRow(
                    title = "إظهار رقم الشريحة",
                    subtitle = "شارة 1/N أعلى الفيديو",
                    checked = draft.showSlideBadge,
                    onCheckedChange = { draft = draft.copy(showSlideBadge = it) },
                )
                SettingSwitchRow(
                    title = "إظهار مؤقت التسجيل",
                    subtitle = "عداد الوقت المنقضي أثناء الشرح",
                    checked = draft.showTimerBadge,
                    onCheckedChange = { draft = draft.copy(showTimerBadge = it) },
                )
                SettingSwitchRow(
                    title = "إظهار اسم الاستوديو",
                    subtitle = "علامة خفيفة «استوديو البكالوريا»",
                    checked = draft.showBrandTag,
                    onCheckedChange = { draft = draft.copy(showBrandTag = it) },
                )

                // Summary Preview Chip
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "الدقة النهائية: ${previewW}×${previewH} • ${draft.fps} إطار/ث • ${if (draft.captureFullStudio) "كامل الشاشة" else "السبورة فقط"}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(draft) },
                modifier = Modifier.testTag("whiteboard_rec_settings_save"),
            ) {
                Text("حفظ الإعدادات")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}

@Composable
private fun SettingsOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun formatMmSs(totalSec: Long): String {
    val s = totalSec.coerceAtLeast(0L)
    val mins = s / 60L
    val rem = s % 60L
    return "%02d:%02d".format(mins, rem)
}
