package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AiRepository
import com.example.ui.components.PdfAiSheet
import com.example.utils.AppPreferences
import com.example.utils.PdfAnnotationStore
import com.example.utils.PdfPoint
import com.example.utils.PdfStroke
import com.example.utils.PdfTool
import com.example.utils.computeFittedPageBounds
import com.example.utils.strokeContainsNormalizedPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val PEN_COLORS = listOf(
    Color(0xFFDC2626), // Red
    Color(0xFF2563EB), // Blue
    Color(0xFF16A34A), // Green
    Color(0xFF7C3AED), // Violet
    Color(0xFF0F172A), // Deep Ink
    Color(0xFFEA580C), // Orange
)

private val HIGHLIGHTER_COLORS = listOf(
    Color(0xFFFACC15), // Classic Yellow
    Color(0xFF4ADE80), // Mint Green
    Color(0xFF60A5FA), // Sky Blue
    Color(0xFFF472B6), // Rose Pink
    Color(0xFFFB923C), // Soft Orange
)

@Composable
fun PdfViewerDialog(
    uri: Uri,
    title: String,
    initialPage: Int = 0,
    subject: String? = null,
    aiRepository: AiRepository? = null,
    onAskInFullAi: ((prompt: String) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val appSettings by remember { AppPreferences.get(context).state }.collectAsStateWithLifecycle()

    DisposableEffect(view, appSettings.keepScreenOnWhileReading) {
        val prev = view.keepScreenOn
        view.keepScreenOn = appSettings.keepScreenOnWhileReading
        onDispose { view.keepScreenOn = prev }
    }

    val docKey = remember(uri, title) { PdfAnnotationStore.documentKey(uri, title) }

    var pageCount by remember(uri) { mutableIntStateOf(0) }
    var currentPage by remember(uri) { mutableIntStateOf(initialPage.coerceAtLeast(0)) }
    var renderedBitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(uri) { mutableStateOf(true) }
    var errorMessage by remember(uri) { mutableStateOf<String?>(null) }

    // Annotation toolbar & state
    var showAnnotationBar by remember { mutableStateOf(false) }
    var activeTool by remember { mutableStateOf(PdfTool.PAN) }
    var penColor by remember { mutableStateOf(PEN_COLORS[0]) }
    var highlighterColor by remember { mutableStateOf(HIGHLIGHTER_COLORS[0]) }
    var penWidthRatio by remember { mutableFloatStateOf(0.0065f) }
    var highlighterWidthRatio by remember { mutableFloatStateOf(0.036f) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val pageStrokes = remember { mutableStateListOf<PdfStroke>() }
    var inProgressStroke by remember { mutableStateOf<PdfStroke?>(null) }
    var canvasBoxSize by remember { mutableStateOf(IntSize.Zero) }
    var annotatedPages by remember(docKey) { mutableStateOf(emptySet<Int>()) }

    // Zoom & pan state (active in PAN mode)
    var zoomScale by remember(uri, currentPage) { mutableFloatStateOf(1f) }
    var panOffset by remember(uri, currentPage) { mutableStateOf(Offset.Zero) }

    // In-reader AI Companion sheet
    var showAiSheet by remember { mutableStateOf(false) }

    val rendererHolder = remember(uri) {
        var fd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        var openError: String? = null
        try {
            fd = context.contentResolver.openFileDescriptor(uri, "r")
            if (fd != null) {
                renderer = PdfRenderer(fd)
            } else {
                openError = "تعذر فتح ملف PDF المحدد."
            }
        } catch (_: Exception) {
            openError = "الملف غير صالح أو يحتاج إلى إعادة اختياره."
            runCatching { fd?.close() }
            fd = null
        }
        Triple(fd, renderer, openError)
    }

    DisposableEffect(rendererHolder) {
        val (fd, renderer, openErr) = rendererHolder
        if (openErr != null) {
            errorMessage = openErr
            isLoading = false
        } else if (renderer != null) {
            pageCount = renderer.pageCount
            currentPage = currentPage.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
        }
        onDispose {
            runCatching { renderer?.close() }
            runCatching { fd?.close() }
        }
    }

    LaunchedEffect(docKey) {
        annotatedPages = withContext(Dispatchers.IO) {
            PdfAnnotationStore.annotatedPageIndices(context, docKey)
        }
    }

    // Load PDF page + persisted annotations for that page
    LaunchedEffect(rendererHolder, currentPage, docKey) {
        val renderer = rendererHolder.second ?: return@LaunchedEffect
        if (renderer.pageCount <= 0) {
            errorMessage = "الملف لا يحتوي على صفحات قابلة للعرض."
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        inProgressStroke = null
        val targetIndex = currentPage.coerceIn(0, renderer.pageCount - 1)
        val bitmap = withContext(Dispatchers.IO) {
            runCatching {
                synchronized(renderer) {
                    renderer.openPage(targetIndex).use { page ->
                        val scale = (1440f / page.width.coerceAtLeast(1)).coerceIn(1f, 2.6f)
                        val width = (page.width * scale).toInt().coerceIn(300, 1800)
                        val height = (page.height * scale).toInt().coerceIn(400, 2600)
                        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }.getOrNull()
        }
        val loadedStrokes = PdfAnnotationStore.loadPageStrokes(context, docKey, targetIndex)
        pageStrokes.clear()
        pageStrokes.addAll(loadedStrokes)
        if (bitmap != null) {
            renderedBitmap = bitmap
            errorMessage = null
        } else {
            errorMessage = "تعذر عرض هذه الصفحة من الملف."
        }
        isLoading = false
    }

    fun persistCurrentPage() {
        val snapshot = pageStrokes.toList()
        val pageIdx = currentPage
        annotatedPages = if (snapshot.isEmpty()) annotatedPages - pageIdx else annotatedPages + pageIdx
        scope.launch {
            PdfAnnotationStore.savePageStrokes(context, docKey, pageIdx, snapshot)
        }
    }

    val activeColor = if (activeTool == PdfTool.HIGHLIGHTER) highlighterColor else penColor
    val activeWidth = if (activeTool == PdfTool.HIGHLIGHTER) highlighterWidthRatio else penWidthRatio

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                        Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (pageCount > 0) {
                                val noteLabel = if (currentPage in annotatedPages) " • بها ملاحظات" else ""
                                Text(
                                    text = "صفحة ${currentPage + 1} من $pageCount$noteLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (currentPage in annotatedPages) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }

                        // Pen / Highlighter Toggle
                        FilledTonalIconButton(
                            onClick = {
                                showAnnotationBar = !showAnnotationBar
                                activeTool = if (showAnnotationBar && activeTool == PdfTool.PAN) {
                                    PdfTool.PEN
                                } else if (!showAnnotationBar) {
                                    PdfTool.PAN
                                } else {
                                    activeTool
                                }
                            },
                            modifier = Modifier.testTag("pdf_annotate_toggle_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Draw,
                                contentDescription = "أدوات القلم والتلوين",
                                tint = if (showAnnotationBar) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }

                        // Integrated AI Companion Button
                        if (aiRepository != null) {
                            FilledTonalIconButton(
                                onClick = { showAiSheet = true },
                                modifier = Modifier.testTag("pdf_ai_assistant_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = "اسأل المساعد الذكي عن هذه الصفحة",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("pdf_viewer_close_button"),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "إغلاق عارض PDF")
                        }
                    }
                }

                // Collapsible Pen / Highlighter / Color / Undo Toolbar
                AnimatedVisibility(visible = showAnnotationBar) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            // Tool selection + Undo + Clear
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                LazyRow(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    item {
                                        ToolChip(
                                            selected = activeTool == PdfTool.PAN,
                                            label = "تحريك",
                                            icon = Icons.Filled.PanTool,
                                            onClick = { activeTool = PdfTool.PAN },
                                            testTag = "pdf_tool_pan",
                                        )
                                    }
                                    item {
                                        ToolChip(
                                            selected = activeTool == PdfTool.PEN,
                                            label = "قلم",
                                            icon = Icons.Filled.Draw,
                                            onClick = { activeTool = PdfTool.PEN },
                                            testTag = "pdf_tool_pen",
                                        )
                                    }
                                    item {
                                        ToolChip(
                                            selected = activeTool == PdfTool.HIGHLIGHTER,
                                            label = "تلوين",
                                            icon = Icons.Filled.BorderColor,
                                            onClick = { activeTool = PdfTool.HIGHLIGHTER },
                                            testTag = "pdf_tool_highlighter",
                                        )
                                    }
                                    item {
                                        ToolChip(
                                            selected = activeTool == PdfTool.ERASER,
                                            label = "ممحاة",
                                            icon = Icons.Filled.CleaningServices,
                                            onClick = { activeTool = PdfTool.ERASER },
                                            testTag = "pdf_tool_eraser",
                                        )
                                    }
                                }
                                IconButton(
                                    enabled = pageStrokes.isNotEmpty(),
                                    onClick = {
                                        if (pageStrokes.isNotEmpty()) {
                                            pageStrokes.removeAt(pageStrokes.lastIndex)
                                            persistCurrentPage()
                                        }
                                    },
                                    modifier = Modifier.testTag("pdf_undo_stroke_button"),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Undo,
                                        contentDescription = "تراجع عن آخر خط",
                                    )
                                }
                                IconButton(
                                    enabled = pageStrokes.isNotEmpty(),
                                    onClick = { showClearConfirm = true },
                                    modifier = Modifier.testTag("pdf_clear_page_button"),
                                ) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "مسح رسومات الصفحة",
                                        tint = if (pageStrokes.isNotEmpty()) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                        },
                                    )
                                }
                            }

                            // Color dots + stroke thickness slider for Pen / Highlighter
                            if (activeTool == PdfTool.PEN || activeTool == PdfTool.HIGHLIGHTER) {
                                val palette = if (activeTool == PdfTool.HIGHLIGHTER) HIGHLIGHTER_COLORS else PEN_COLORS
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        items(palette) { swatch ->
                                            val isSelected = activeColor == swatch
                                            Box(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(swatch)
                                                    .border(
                                                        width = if (isSelected) 3.dp else 1.dp,
                                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White,
                                                        shape = CircleShape,
                                                    )
                                                    .clickable {
                                                        if (activeTool == PdfTool.HIGHLIGHTER) {
                                                            highlighterColor = swatch
                                                        } else {
                                                            penColor = swatch
                                                        }
                                                    },
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    val range = if (activeTool == PdfTool.HIGHLIGHTER) 0.018f..0.065f else 0.003f..0.018f
                                    Slider(
                                        value = activeWidth.coerceIn(range.start, range.endInclusive),
                                        onValueChange = { v ->
                                            if (activeTool == PdfTool.HIGHLIGHTER) {
                                                highlighterWidthRatio = v
                                            } else {
                                                penWidthRatio = v
                                            }
                                        },
                                        valueRange = range,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                }

                // Page Canvas + Drawing Overlay
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        errorMessage != null -> {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        renderedBitmap != null -> {
                            val bmp = renderedBitmap!!
                            val bounds = remember(canvasBoxSize, bmp.width, bmp.height) {
                                computeFittedPageBounds(
                                    containerW = canvasBoxSize.width.toFloat(),
                                    containerH = canvasBoxSize.height.toFloat(),
                                    bitmapW = bmp.width,
                                    bitmapH = bmp.height,
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = zoomScale,
                                        scaleY = zoomScale,
                                        translationX = panOffset.x,
                                        translationY = panOffset.y,
                                    )
                                    .onSizeChanged { canvasBoxSize = it }
                                    .then(
                                        if (activeTool == PdfTool.PAN) {
                                            Modifier.pointerInput(currentPage, uri) {
                                                detectTransformGestures { _, pan, zoom, _ ->
                                                    val nextZoom = (zoomScale * zoom).coerceIn(1f, 3.5f)
                                                    zoomScale = nextZoom
                                                    if (nextZoom <= 1.01f) {
                                                        panOffset = Offset.Zero
                                                    } else {
                                                        val maxPanX = size.width * (nextZoom - 1f) / 2f
                                                        val maxPanY = size.height * (nextZoom - 1f) / 2f
                                                        panOffset = Offset(
                                                            x = (panOffset.x + pan.x).coerceIn(-maxPanX, maxPanX),
                                                            y = (panOffset.y + pan.y).coerceIn(-maxPanY, maxPanY),
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            Modifier
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "صفحة ${currentPage + 1} من $title",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize(),
                                )

                                // Annotation Canvas mapped strictly to fitted PDF page bounds
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(
                                            when (activeTool) {
                                                PdfTool.PEN, PdfTool.HIGHLIGHTER -> Modifier.pointerInput(
                                                    activeTool,
                                                    activeColor,
                                                    activeWidth,
                                                    bounds,
                                                    currentPage,
                                                ) {
                                                    detectDragGestures(
                                                        onDragStart = { startPos ->
                                                            if (bounds.width <= 0f || bounds.height <= 0f) return@detectDragGestures
                                                            val nx = ((startPos.x - bounds.left) / bounds.width).coerceIn(0f, 1f)
                                                            val ny = ((startPos.y - bounds.top) / bounds.height).coerceIn(0f, 1f)
                                                            inProgressStroke = PdfStroke(
                                                                tool = activeTool,
                                                                colorArgb = activeColor.toArgb(),
                                                                widthRatio = activeWidth,
                                                                points = listOf(PdfPoint(nx, ny)),
                                                            )
                                                        },
                                                        onDrag = { change, _ ->
                                                            change.consume()
                                                            val cur = inProgressStroke ?: return@detectDragGestures
                                                            val nx = ((change.position.x - bounds.left) / bounds.width).coerceIn(0f, 1f)
                                                            val ny = ((change.position.y - bounds.top) / bounds.height).coerceIn(0f, 1f)
                                                            inProgressStroke = cur.copy(points = cur.points + PdfPoint(nx, ny))
                                                        },
                                                        onDragEnd = {
                                                            inProgressStroke?.let { finished ->
                                                                pageStrokes.add(finished)
                                                                persistCurrentPage()
                                                            }
                                                            inProgressStroke = null
                                                        },
                                                        onDragCancel = {
                                                            inProgressStroke = null
                                                        },
                                                    )
                                                }

                                                PdfTool.ERASER -> Modifier
                                                    .pointerInput(bounds, currentPage) {
                                                        detectTapGestures { tap ->
                                                            val nx = ((tap.x - bounds.left) / bounds.width).coerceIn(0f, 1f)
                                                            val ny = ((tap.y - bounds.top) / bounds.height).coerceIn(0f, 1f)
                                                            val removed = pageStrokes.removeAll { strokeContainsNormalizedPoint(it, nx, ny) }
                                                            if (removed) persistCurrentPage()
                                                        }
                                                    }
                                                    .pointerInput(bounds, currentPage) {
                                                        detectDragGestures { change, _ ->
                                                            change.consume()
                                                            val nx = ((change.position.x - bounds.left) / bounds.width).coerceIn(0f, 1f)
                                                            val ny = ((change.position.y - bounds.top) / bounds.height).coerceIn(0f, 1f)
                                                            val removed = pageStrokes.removeAll { strokeContainsNormalizedPoint(it, nx, ny) }
                                                            if (removed) persistCurrentPage()
                                                        }
                                                    }

                                                PdfTool.PAN -> Modifier
                                            },
                                        ),
                                ) {
                                    fun drawPdfStroke(stroke: PdfStroke) {
                                        if (stroke.points.isEmpty()) return
                                        val isHighlight = stroke.tool == PdfTool.HIGHLIGHTER
                                        val strokeColor = Color(stroke.colorArgb).copy(
                                            alpha = if (isHighlight) 0.36f else 0.96f,
                                        )
                                        val pxWidth = (stroke.widthRatio * bounds.width).coerceAtLeast(if (isHighlight) 8f else 2f)
                                        if (stroke.points.size == 1) {
                                            val p = stroke.points.first()
                                            drawCircle(
                                                color = strokeColor,
                                                radius = pxWidth / 2f,
                                                center = Offset(
                                                    x = bounds.left + p.x * bounds.width,
                                                    y = bounds.top + p.y * bounds.height,
                                                ),
                                            )
                                        } else {
                                            val path = Path()
                                            val first = stroke.points.first()
                                            path.moveTo(
                                                bounds.left + first.x * bounds.width,
                                                bounds.top + first.y * bounds.height,
                                            )
                                            for (i in 1 until stroke.points.size) {
                                                val prev = stroke.points[i - 1]
                                                val cur = stroke.points[i]
                                                val mx = bounds.left + ((prev.x + cur.x) / 2f) * bounds.width
                                                val my = bounds.top + ((prev.y + cur.y) / 2f) * bounds.height
                                                path.quadraticTo(
                                                    bounds.left + prev.x * bounds.width,
                                                    bounds.top + prev.y * bounds.height,
                                                    mx,
                                                    my,
                                                )
                                            }
                                            val last = stroke.points.last()
                                            path.lineTo(
                                                bounds.left + last.x * bounds.width,
                                                bounds.top + last.y * bounds.height,
                                            )
                                            drawPath(
                                                path = path,
                                                color = strokeColor,
                                                style = Stroke(
                                                    width = pxWidth,
                                                    cap = if (isHighlight) StrokeCap.Square else StrokeCap.Round,
                                                    join = StrokeJoin.Round,
                                                ),
                                            )
                                        }
                                    }

                                    pageStrokes.forEach { drawPdfStroke(it) }
                                    inProgressStroke?.let { drawPdfStroke(it) }
                                }
                            }

                            // Floating compact zoom + quick Ask AI pill
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (activeTool == PdfTool.PAN) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                        shadowElevation = 3.dp,
                                        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                enabled = zoomScale > 1.01f,
                                                onClick = {
                                                    zoomScale = (zoomScale - 0.4f).coerceAtLeast(1f)
                                                    if (zoomScale <= 1.01f) panOffset = Offset.Zero
                                                },
                                            ) {
                                                Icon(Icons.Filled.ZoomOut, contentDescription = "تصغير الصفحة", modifier = Modifier.size(18.dp))
                                            }
                                            Text(
                                                text = "${(zoomScale * 100).toInt()}%",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clickable {
                                                        zoomScale = 1f
                                                        panOffset = Offset.Zero
                                                    }
                                                    .padding(horizontal = 4.dp),
                                            )
                                            IconButton(
                                                enabled = zoomScale < 3.4f,
                                                onClick = { zoomScale = (zoomScale + 0.4f).coerceAtMost(3.5f) },
                                            ) {
                                                Icon(Icons.Filled.ZoomIn, contentDescription = "تكبير الصفحة", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                                if (aiRepository != null && !showAnnotationBar) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primary,
                                        shadowElevation = 4.dp,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(50))
                                            .clickable { showAiSheet = true }
                                            .testTag("pdf_ai_fab_pill"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.AutoAwesome,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = "لخّص / اسأل الذكي",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isLoading && errorMessage == null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            shadowElevation = 4.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("جاري عرض الصفحة...", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                // Footer page navigation
                if (pageCount > 1) {
                    HorizontalDivider()
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Slider(
                                value = currentPage.toFloat(),
                                onValueChange = { currentPage = it.toInt().coerceIn(0, pageCount - 1) },
                                valueRange = 0f..(pageCount - 1).toFloat(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FilledTonalIconButton(
                                    onClick = { if (currentPage > 0) currentPage -= 1 },
                                    enabled = currentPage > 0,
                                    modifier = Modifier.testTag("pdf_prev_page_button"),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "الصفحة السابقة")
                                }
                                Text(
                                    text = "${currentPage + 1} / $pageCount",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                FilledTonalIconButton(
                                    onClick = { if (currentPage < pageCount - 1) currentPage += 1 },
                                    enabled = currentPage < pageCount - 1,
                                    modifier = Modifier.testTag("pdf_next_page_button"),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "الصفحة التالية")
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp).width(1.dp))
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            icon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("مسح ملاحظات هذه الصفحة؟", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف جميع خطوط القلم والتلوين في صفحة ${currentPage + 1} فقط.") },
            confirmButton = {
                Button(
                    onClick = {
                        pageStrokes.clear()
                        persistCurrentPage()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("مسح")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("إلغاء") }
            },
        )
    }

    if (showAiSheet && aiRepository != null) {
        PdfAiSheet(
            aiRepository = aiRepository,
            bookTitle = title,
            subject = subject,
            pageNumber = currentPage + 1,
            pageCount = pageCount,
            pageBitmap = renderedBitmap,
            onDismiss = { showAiSheet = false },
            onContinueInFullAi = onAskInFullAi?.let { callback ->
                { prompt ->
                    showAiSheet = false
                    onDismiss()
                    callback(prompt)
                }
            },
        )
    }
}

@Composable
private fun ToolChip(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
        modifier = Modifier.testTag(testTag),
    )
}
