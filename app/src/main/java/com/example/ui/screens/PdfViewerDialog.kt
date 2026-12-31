package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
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
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import android.widget.Toast
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.absoluteOffset

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clipToBounds

import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity

import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.IntOffset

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
import com.example.utils.FittedPageBounds

import com.example.utils.computeFittedPageBounds
import com.example.utils.shareContentPdfUri
import com.example.utils.strokeContainsNormalizedPoint
import kotlin.math.roundToInt
import org.json.JSONObject
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private val PEN_COLORS = listOf(
    Color(0xFFDC2626), // أحمر
    Color(0xFF2563EB), // أزرق
    Color(0xFF16A34A), // أخضر
    Color(0xFF7C3AED), // بنفسجي
    Color(0xFF0F172A), // حبر غامق
    Color(0xFFEA580C), // برتقالي
    Color(0xFF0EA5E9), // سماوي
    Color(0xFFDB2777), // بمبي غامق
    Color(0xFF65A30D), // زيتي
    Color(0xFF78350F), // بني
    Color(0xFF0F766E), // أخضر مزرق
    Color(0xFFF59E0B), // ذهبي
    Color(0xFF475569), // رمادي دخاني
    Color(0xFF7F1D1D), // نبيتي
    Color(0xFF0891B2), // تركواز غامق
    Color(0xFF9D174D), // فوشيا غامق
)

/** أقصى تكبير للصفحة. فوق كده الرندر بيستهلك ذاكرة أكتر من فايدته. */
private const val MAX_PDF_ZOOM = 6f

/**
 * علامة اتجاه من الشمال لليمين. الأرقام والشرطة المائلة في سطر عربي بيتقلب ترتيبها،
 * فبنحطها حوالين العداد عشان «الصفحة الحالية / الإجمالي» تفضل بالترتيب ده دايماً.
 */
private const val LRM = "\u200E"

/**
 * عرض الصفحة اللي بتتبعت للذكاء الاصطناعي. أعرض من الشاشة عن قصد،
 * عشان النص الصغير في الكتب الممسوحة يفضل مقروء للموديل.
 */
private const val AI_PAGE_RENDER_WIDTH_PX = 1600f

/** أقصى وقت نستناه لعرض صفحة قبل ما نعتبره فشل، عشان السبينر ميفضلش معلق أبداً. */
private const val RENDER_TIMEOUT_MS = 20_000L

private val HIGHLIGHTER_COLORS = listOf(
    Color(0xFFFACC15), // أصفر
    Color(0xFF4ADE80), // أخضر نعناعي
    Color(0xFF60A5FA), // أزرق سماوي
    Color(0xFFF472B6), // وردي
    Color(0xFFFB923C), // برتقالي فاتح
    Color(0xFFA78BFA), // ليلكي
    Color(0xFF2DD4BF), // تركواز
    Color(0xFFE5E7EB), // رمادي فاتح
    Color(0xFFFDE68A), // ذهبي فاتح
    Color(0xFF86EFAC), // أخضر فاتح
    Color(0xFFC4B5FD), // بنفسجي فاتح
)

/** أوضاع القراءة: عادي، ورقي دافئ (Sepia)، ليلي مريح، وOLED أسود عميق. */
private enum class PdfReadTheme(val labelAr: String) {
    LIGHT("عادي"),
    SEPIA("ورقي دافئ"),
    NIGHT("ليلي"),
    OLED("OLED داكن"),
}

private val SEPIA_PAGE_FILTER: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.95f, 0.05f, 0.02f, 0f, -6f,
            0.03f, 0.89f, 0.02f, 0f, -10f,
            0.01f, 0.04f, 0.72f, 0f, -14f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** مصفوفة عكس الألوان: صفحة PDF بيضاء بنص أسود تتحول لخلفية غامقة بنص فاتح للقراءة الليلية. */
private val NIGHT_PAGE_FILTER: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -0.92f, 0f, 0f, 0f, 232f,
            0f, -0.92f, 0f, 0f, 236f,
            0f, 0f, -0.88f, 0f, 240f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** مصفوفة OLED عالية التباين للسهر: خلفية سوداء شبه خالصة لتوفير البطارية وإراحة العين. */
private val OLED_PAGE_FILTER: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -1.08f, 0f, 0f, 0f, 238f,
            0f, -1.08f, 0f, 0f, 238f,
            0f, 0f, -1.05f, 0f, 232f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** يرسم صفحة من الملف بالدقة المناسبة لدرجة التكبير المطلوبة. */
private fun renderPdfPageResult(
    renderer: PdfRenderer,
    pageIndex: Int,
    targetWidthPx: Float,
): Result<Bitmap> = runCatching {
    synchronized(renderer) {
        renderer.openPage(pageIndex).use { page ->
            // الصورة بتترندر بعرض العرض الحقيقي بالظبط: لو الصفحة الأصلية أكبر بننزّلها
            // (كانت بتتثبت عند 1f فالصفحة اللي جواها صورة كبيرة كانت بتترندر أضعاف الحجم المطلوب)،
            // ولو أصغر بنكبّرها. الحد الأقصى للذاكرة بس.
            val scale = (targetWidthPx / page.width.coerceAtLeast(1)).coerceIn(0.1f, 6f)
            val width = (page.width * scale).toInt().coerceIn(300, 3500)
            val height = (page.height * scale).toInt().coerceIn(400, 5000)
            // ARGB_8888 مش RGB_565: كتبه سكان ملوّن، و16 بت بتخلي الألوان باهتة والتدرجات تطلع شرايط.
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(android.graphics.Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bmp
        }
    }
}

/** نفس الدالة بس بترجّع null بدل الخطأ، للاستخدام في التجهيز المسبق والذكاء الاصطناعي. */
private fun renderPdfPage(renderer: PdfRenderer, pageIndex: Int, targetWidthPx: Float): Bitmap? =
    renderPdfPageResult(renderer, pageIndex, targetWidthPx).getOrNull()

/**
 * كاش صغير لآخر الصفحات المترندرة، عشان الرجوع والرجوع للأمام يبقوا فوريين.
 * المفتاح فيه عرض الرندر: صفحة اترندرت بعرض صغير متتقدّمش لطلب بعرض أكبر.
 */
private object PdfPageCache {
    private const val MAX_BYTES = 28 * 1024 * 1024

    private val entries = object : LruCache<String, Bitmap>(MAX_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            value.allocationByteCount.coerceAtLeast(1)
    }

    private fun key(page: Int, widthPx: Int): String = "$page@${widthPx.coerceAtLeast(1) / 160}"

    fun get(page: Int, widthPx: Int): Bitmap? =
        entries.get(key(page, widthPx))?.takeUnless { it.isRecycled }

    fun put(page: Int, widthPx: Int, bitmap: Bitmap) {
        if (!bitmap.isRecycled) entries.put(key(page, widthPx), bitmap)
    }
}

private object PdfThumbCache {
    private const val MAX_BYTES = 6 * 1024 * 1024

    private val entries = object : LruCache<String, Bitmap>(MAX_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            value.allocationByteCount.coerceAtLeast(1)
    }

    private fun key(docKey: String, page: Int, widthPx: Int): String = "$docKey#$page@$widthPx"

    fun get(docKey: String, page: Int, widthPx: Int): Bitmap? =
        entries.get(key(docKey, page, widthPx))?.takeUnless { it.isRecycled }

    fun put(docKey: String, page: Int, widthPx: Int, bitmap: Bitmap) {
        if (!bitmap.isRecycled) entries.put(key(docKey, page, widthPx), bitmap)
    }
}

/**
 * تفضيلات قارئ PDF: الوضع الليلي وآخر صفحة لكل ملف.
 * بتتخزن في ملف JSON صغير جوه مساحة التطبيق، عشان تفضل بعد قفل التطبيق.
 */
private object PdfReaderPrefs {
    private const val FILE_NAME = "pdf_reader_prefs.json"

    private fun read(context: Context): JSONObject = runCatching {
        val file = File(context.filesDir, FILE_NAME)
        if (file.exists()) JSONObject(file.readText(Charsets.UTF_8)) else JSONObject()
    }.getOrDefault(JSONObject())

    private fun write(context: Context, json: JSONObject) {
        runCatching { File(context.filesDir, FILE_NAME).writeText(json.toString(), Charsets.UTF_8) }
    }

    fun nightMode(context: Context): Boolean = read(context).optBoolean("night", false)

    fun readTheme(context: Context): PdfReadTheme {
        val raw = read(context).optString("theme", "")
        return PdfReadTheme.entries.firstOrNull { it.name == raw }
            ?: if (nightMode(context)) PdfReadTheme.NIGHT else PdfReadTheme.LIGHT
    }

    fun setReadTheme(context: Context, theme: PdfReadTheme) {
        val json = read(context)
        runCatching {
            json.put("theme", theme.name)
            json.put("night", theme == PdfReadTheme.NIGHT)
        }
        write(context, json)
    }

    fun setNightMode(context: Context, enabled: Boolean) {
        setReadTheme(context, if (enabled) PdfReadTheme.NIGHT else PdfReadTheme.LIGHT)
    }

    fun bookmarks(context: Context, docKey: String): Set<Int> {
        val array = read(context).optJSONObject("marks")?.optJSONArray(docKey) ?: return emptySet()
        val result = HashSet<Int>(array.length())
        for (i in 0 until array.length()) {
            result.add(array.optInt(i, -1))
        }
        return result.filter { it >= 0 }.toSet()
    }

    fun setBookmarks(context: Context, docKey: String, pages: Set<Int>) {
        val json = read(context)
        val marks = json.optJSONObject("marks") ?: JSONObject().also { fresh ->
            runCatching { json.put("marks", fresh) }
        }
        runCatching {
            marks.put(docKey, org.json.JSONArray().apply { pages.sorted().forEach { put(it) } })
        }
        write(context, json)
    }

    fun readingDim(context: Context): Float =
        read(context).optDouble("dim", 0.0).toFloat().coerceIn(0f, 0.5f)

    fun setReadingDim(context: Context, dim: Float) {
        val json = read(context)
        runCatching { json.put("dim", dim.coerceIn(0f, 0.5f).toDouble()) }
        write(context, json)
    }

    fun lastPage(context: Context, docKey: String): Int =
        read(context).optJSONObject("last")?.optInt(docKey, 0) ?: 0

    fun setLastPage(context: Context, docKey: String, page: Int) {
        val json = read(context)
        val last = json.optJSONObject("last") ?: JSONObject().also { fresh ->
            runCatching { json.put("last", fresh) }
        }
        runCatching { last.put(docKey, page) }
        write(context, json)
    }
}

@Composable
fun PdfViewerDialog(
    uri: Uri,
    title: String,
    initialPage: Int = 0,
    subject: String? = null,
    aiRepository: AiRepository? = null,
    onAskInFullAi: ((prompt: String) -> Unit)? = null,
    onSaveAiToVault: ((title: String, body: String, subject: String) -> Unit)? = null,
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
    // بيفتح على آخر صفحة كان بيقرأها في نفس الملف، ولو مفيش، على الصفحة المطلوبة.
    var currentPage by remember(uri) {
        mutableIntStateOf(
            PdfReaderPrefs.lastPage(context, docKey).takeIf { it > 0 } ?: initialPage.coerceAtLeast(0),
        )
    }
    var readTheme by remember { mutableStateOf(PdfReaderPrefs.readTheme(context)) }
    var readingDim by remember { mutableFloatStateOf(PdfReaderPrefs.readingDim(context)) }
    var showComfortBar by remember { mutableStateOf(false) }
    var readingSeconds by remember(uri) { mutableIntStateOf(0) }
    LaunchedEffect(uri) {
        while (true) {
            delay(1000)
            readingSeconds += 1
        }
    }
    var showThumbnailStrip by remember { mutableStateOf(false) }
    var showPageGrid by remember { mutableStateOf(false) }
    var pageRotationDegrees by remember(uri, currentPage) { mutableIntStateOf(0) }
    var renderedBitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var renderedPageIndex by remember(uri) { mutableIntStateOf(-1) }
    var isLoading by remember(uri) { mutableStateOf(true) }
    var errorMessage by remember(uri) { mutableStateOf<String?>(null) }
    // كل مرة بيفشل فيها الرندر بنزوّد الرقم ده عشان نحاول تاني لما يضغط على الرسالة.
    var renderAttempt by remember(uri) { mutableIntStateOf(0) }

    // Annotation toolbar & state
    var showAnnotationBar by remember { mutableStateOf(false) }
    // أشرطة القارئ (القلم + الصفحات) بتتفتح وتتقفل بمقبض صغير، عشان الصفحة تفضل واضحة.
    var barsExpanded by remember { mutableStateOf(true) }
    var activeTool by remember { mutableStateOf(PdfTool.PAN) }
    var penColor by remember { mutableStateOf(PEN_COLORS[0]) }
    var highlighterColor by remember { mutableStateOf(HIGHLIGHTER_COLORS[0]) }
    var penWidthRatio by remember { mutableFloatStateOf(0.0065f) }
    var highlighterWidthRatio by remember { mutableFloatStateOf(0.036f) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val pageStrokes = remember { mutableStateListOf<PdfStroke>() }
    val redoStrokes = remember { mutableStateListOf<PdfStroke>() }
    var inProgressStroke by remember { mutableStateOf<PdfStroke?>(null) }
    // الليزر: مسار بيتلاشى لوحده، عمره ما بيتحفظ في الصفحة ولا بيختلط بأقلام القلم والتلوين.
    var laserMode by remember { mutableStateOf(false) }
    val laserTrail = remember { mutableStateListOf<PdfPoint>() }
    var laserAlpha by remember { mutableFloatStateOf(1f) }
    var laserDrawing by remember { mutableStateOf(false) }
    var laserFadeKey by remember { mutableIntStateOf(0) }

    // بيبدأ يخفت بعد نص ثانية من آخر لمسة، ولو رجع يرسم تاني الفيد بيتلغي.
    LaunchedEffect(laserFadeKey, laserDrawing) {
        if (laserDrawing || laserFadeKey == 0) return@LaunchedEffect
        delay(500)
        while (laserAlpha > 0.04f) {
            delay(35)
            laserAlpha = (laserAlpha - 0.08f).coerceAtLeast(0f)
        }
        laserTrail.clear()
        laserAlpha = 1f
    }
    var canvasBoxSize by remember { mutableStateOf(IntSize.Zero) }
    var annotatedPages by remember(docKey) { mutableStateOf(emptySet<Int>()) }

    // Zoom & pan state (active in PAN mode)
    var zoomScale by remember(uri, currentPage) { mutableFloatStateOf(1f) }
    var panOffset by remember(uri, currentPage) { mutableStateOf(Offset.Zero) }
    // مساحة العرض المتاحة للصفحة، ونسبة أبعاد الصفحة. التكبير بيغيّر مقاس الصفحة الحقيقي
    // بدل ما يكبّر الرسم بس، عشان اللمس والقلم يتبعوا نفس اللي شايفه المستخدم.
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var pageAspect by remember(uri) { mutableFloatStateOf(0f) }
    val localDensity = LocalDensity.current
    // عرض بديل أول ما نرندر قبل ما صندوق الصفحة يتقاس: عرض الشاشة.
    // من غيره الرندر كان بيستنى قياس صندوق مش موجود أصلاً، فيقف على «جاري عرض الصفحة…» للأبد.
    val windowConfig = LocalConfiguration.current
    val fallbackWidthPx = remember(windowConfig.screenWidthDp, localDensity) {
        with(localDensity) { windowConfig.screenWidthDp.dp.roundToPx() }.coerceAtLeast(720)
    }

    // In-reader AI Companion sheet
    var showAiSheet by remember { mutableStateOf(false) }

    // المراجع: صفحات محفوظة لكل ملف، وقائمة للتنقل السريع.
    var bookmarkedPages by remember(docKey) { mutableStateOf(PdfReaderPrefs.bookmarks(context, docKey)) }
    var showBookmarks by remember { mutableStateOf(false) }
    var jumpPageText by remember { mutableStateOf("") }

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

    LaunchedEffect(currentPage, docKey, pageCount) {
        if (pageCount > 0) {
            val pageToSave = currentPage
            withContext(Dispatchers.IO) {
                PdfReaderPrefs.setLastPage(context, docKey, pageToSave)
            }
        }
    }

    LaunchedEffect(docKey) {
        annotatedPages = withContext(Dispatchers.IO) {
            PdfAnnotationStore.annotatedPageIndices(context, docKey)
        }
    }

    // بنعيد رندر الصفحة على درجات محددة من التكبير بدل كل حركة، عشان التكبير يبان حاد.
    val renderStep = when {
        zoomScale <= 1.05f -> 1f
        zoomScale <= 1.5f -> 1.5f
        zoomScale <= 2f -> 2f
        zoomScale <= 2.6f -> 2.6f
        zoomScale <= 3.2f -> 3.2f
        zoomScale <= 4f -> 4f
        zoomScale <= 5f -> 5f
        else -> MAX_PDF_ZOOM
    }

    // صفحة بجودة أعلى للذكاء الاصطناعي بس: بتترند من الملف نفسه مش من اللي على الشاشة،
    // وبتترمي أول ما الشيت يقفل عشان ما تفضلش قابضة ذاكرة.
    var aiPageBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val openAiSheetWithPage: () -> Unit = {
        showAiSheet = true
        aiPageBitmap?.let { if (!it.isRecycled) it.recycle() }
        aiPageBitmap = null
        val pdfRenderer = rendererHolder.second
        if (pdfRenderer != null) {
            scope.launch {
                val hiRes = withContext(Dispatchers.IO) {
                    runCatching {
                        renderPdfPage(pdfRenderer, currentPage, AI_PAGE_RENDER_WIDTH_PX)
                    }.getOrNull()
                }
                if (hiRes != null) {
                    if (showAiSheet) {
                        aiPageBitmap = hiRes
                    } else {
                        if (!hiRes.isRecycled) hiRes.recycle()
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            aiPageBitmap?.let { if (!it.isRecycled) it.recycle() }
            aiPageBitmap = null
        }
    }

    // Load PDF page + persisted annotations for that page
    LaunchedEffect(rendererHolder, currentPage, docKey, renderStep, containerSize.width, renderAttempt) {
        val renderer = rendererHolder.second ?: return@LaunchedEffect
        if (renderer.pageCount <= 0) {
            errorMessage = "الملف لا يحتوي على صفحات قابلة للعرض."
            isLoading = false
            return@LaunchedEffect
        }
        // نعرض مؤشر التحميل عند فتح الملف أو الانتقال لصفحة جديدة (مش عند إعادة دقة التكبير لنفس الصفحة).
        isLoading = renderedBitmap == null || renderedPageIndex != currentPage
        // بنمسح رسالة الخطأ القديمة عشان المحاولة الجديدة تبان، وميظهرش خطأ قديم وهو بيحاول.
        errorMessage = null
        inProgressStroke = null
        laserTrail.clear()
        laserAlpha = 1f
        laserDrawing = false
        val targetIndex = currentPage.coerceIn(0, renderer.pageCount - 1)
        val baseRender = renderStep <= 1.05f
        // بنرندر بعرض البكسل اللي الصفحة هتتعرض بيه فعلاً. لو القياس لسه مجاش بنستخدم
        // عرض الشاشة كبديل، ولما القياس يوصل بيتعاد الرندر بدقة أدق.
        val effectiveWidth = if (containerSize.width > 0) containerSize.width else fallbackWidthPx
        val targetWidthPx = (effectiveWidth.toFloat() * zoomScale).coerceIn(720f, 3500f)
        val targetWidthInt = targetWidthPx.toInt()
        val bitmap = withTimeoutOrNull(RENDER_TIMEOUT_MS) {
            withContext(Dispatchers.IO) {
                val cached = if (baseRender) PdfPageCache.get(targetIndex, targetWidthInt) else null
                if (cached != null) {
                    Result.success(cached)
                } else {
                    var attempt = renderPdfPageResult(renderer, targetIndex, targetWidthPx)
                    // لو فشل الرندر بالعرض الكامل بنجرّب تاني بعرض أصغر قبل ما نعلن الفشل،
                    // لأن أشهر سبب للفشل هو إن الصورة كبيرة على الذاكرة.
                    if (attempt.isFailure && targetWidthPx > 900f) {
                        attempt = renderPdfPageResult(renderer, targetIndex, 800f)
                    }
                    attempt.onSuccess { if (baseRender) PdfPageCache.put(targetIndex, targetWidthInt, it) }
                    attempt
                }
            }
        } ?: Result.failure(IllegalStateException("انتهت مهلة عرض الصفحة."))
        bitmap.exceptionOrNull()?.let { err ->
            Log.e("PdfViewer", "تعذر رندر الصفحة ${targetIndex + 1}", err)
        }
        val pageBitmap = bitmap.getOrNull()
        pageBitmap?.let { pageAspect = it.height.toFloat() / it.width.toFloat() }
        val loadedStrokes = PdfAnnotationStore.loadPageStrokes(context, docKey, targetIndex)
        pageStrokes.clear()
        pageStrokes.addAll(loadedStrokes)
        redoStrokes.clear()
        if (pageBitmap != null) {
            renderedBitmap = pageBitmap
            renderedPageIndex = targetIndex
            errorMessage = null
        } else {
            // بنمسح الصفحة القديمة عشان متفضلش معروضة مع رسالة الخطأ.
            renderedBitmap = null
            errorMessage = "الصفحة دي مش قابلة للعرض في الملف ده. اضغط على الرسالة عشان نحاول تاني."
        }
        isLoading = false
        // تجهيز الصفحة التالية والسابقة في الخلفية لتقليب فوري في الاتجاهين.
        if (baseRender) {
            listOf(targetIndex + 1, targetIndex - 1)
                .filter { it in 0 until renderer.pageCount && PdfPageCache.get(it, targetWidthInt) == null }
                .forEach { neighborIndex ->
                    scope.launch(Dispatchers.IO) {
                        renderPdfPage(renderer, neighborIndex, targetWidthPx)
                            ?.let { PdfPageCache.put(neighborIndex, targetWidthInt, it) }
                    }
                }
        }
    }

    fun clampPanToZoom(zoom: Float) {
        val cw = containerSize.width.toFloat()
        val ch = containerSize.height.toFloat()
        if (cw <= 0f || ch <= 0f || pageAspect <= 0f) return
        val baseWidth = cw
        val maxX = ((baseWidth * zoom) - cw).coerceAtLeast(0f) / 2f
        val maxY = (((baseWidth * pageAspect) * zoom) - ch).coerceAtLeast(0f) / 2f
        panOffset = Offset(
            x = panOffset.x.coerceIn(-maxX, maxX),
            y = panOffset.y.coerceIn(-maxY, maxY),
        )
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

    LaunchedEffect(containerSize, pageAspect) {
        clampPanToZoom(zoomScale)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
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
                                val pct = (((currentPage + 1).toFloat() / pageCount.toFloat()) * 100f).toInt().coerceIn(0, 100)
                                val noteLabel = if (currentPage in annotatedPages) " • بها ملاحظات" else ""
                                val mins = readingSeconds / 60
                                val secs = readingSeconds % 60
                                val timerLabel = " • ${mins}:${secs.toString().padStart(2, '0')}"
                                Text(
                                    text = "صفحة ${currentPage + 1} من $pageCount • $pct%$timerLabel$noteLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (currentPage in annotatedPages) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        // Pen / Highlighter Toggle
                        FilledTonalIconButton(
                            onClick = {
                                showAnnotationBar = !showAnnotationBar
                                // لو الأشرطة مقفولة، زرار القلم بيفتحها تاني بدل ما يبان إنه مش شغال.
                                barsExpanded = true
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
                                onClick = openAiSheetWithPage,
                                modifier = Modifier.testTag("pdf_ai_assistant_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = "اسأل المساعد الذكي عن هذه الصفحة",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        // Share current PDF file
                        IconButton(
                            onClick = {
                                runCatching { shareContentPdfUri(context, uri, title) }
                                    .onFailure {
                                        Toast.makeText(context, "تعذر مشاركة هذا الملف.", Toast.LENGTH_SHORT).show()
                                    }
                            },
                            modifier = Modifier.testTag("pdf_viewer_share_button"),
                        ) {
                            Icon(
                                Icons.Filled.Share,
                                contentDescription = "مشاركة ملف PDF",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("pdf_viewer_close_button"),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "إغلاق عارض PDF")
                        }
                    }
                    if (pageCount > 0) {
                        LinearProgressIndicator(
                            progress = { ((currentPage + 1).toFloat() / pageCount.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                    // Collapsible Reading Comfort Bar (4 themes + eye-comfort dimmer)
                    AnimatedVisibility(visible = showComfortBar && barsExpanded && !showAnnotationBar) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    items(PdfReadTheme.entries) { themeOption ->
                                        FilterChip(
                                            selected = readTheme == themeOption,
                                            onClick = {
                                                readTheme = themeOption
                                                PdfReaderPrefs.setReadTheme(context, themeOption)
                                            },
                                            label = {
                                                Text(
                                                    text = themeOption.labelAr,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (readTheme == themeOption) FontWeight.Bold else FontWeight.Medium,
                                                )
                                            },
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Brightness6,
                                        contentDescription = "خفوت مريح للعين",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "راحة العين",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Slider(
                                        value = readingDim,
                                        onValueChange = { readingDim = it },
                                        onValueChangeFinished = {
                                            PdfReaderPrefs.setReadingDim(context, readingDim)
                                        },
                                        valueRange = 0f..0.48f,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${((1f - readingDim) * 100f).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }

                // Collapsible Pen / Highlighter / Color / Undo Toolbar
                AnimatedVisibility(visible = showAnnotationBar && barsExpanded) {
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
                                            selected = activeTool == PdfTool.PEN,
                                            label = "قلم",
                                            icon = Icons.Filled.Draw,
                                            onClick = {
                                                laserMode = false
                                                activeTool = PdfTool.PEN
                                            },
                                            testTag = "pdf_tool_pen",
                                        )
                                    }
                                    item {
                                        ToolChip(
                                            selected = activeTool == PdfTool.HIGHLIGHTER,
                                            label = "تلوين",
                                            icon = Icons.Filled.BorderColor,
                                            onClick = {
                                                laserMode = false
                                                activeTool = PdfTool.HIGHLIGHTER
                                            },
                                            testTag = "pdf_tool_highlighter",
                                        )
                                    }
                                    item {
                                        ToolChip(
                                            selected = activeTool == PdfTool.ERASER,
                                            label = "ممحاة",
                                            icon = Icons.Filled.CleaningServices,
                                            onClick = {
                                                laserMode = false
                                                activeTool = PdfTool.ERASER
                                            },
                                            testTag = "pdf_tool_eraser",
                                        )
                                    }
                                    item {
                                        ToolChip(
                                            selected = laserMode,
                                            label = "ليزر",
                                            icon = Icons.Filled.Bolt,
                                            onClick = {
                                                laserMode = true
                                                activeTool = PdfTool.PAN
                                                laserTrail.clear()
                                                laserAlpha = 1f
                                            },
                                            testTag = "pdf_tool_laser",
                                        )
                                    }
                                }
                                IconButton(
                                    enabled = pageStrokes.isNotEmpty(),
                                    onClick = {
                                        if (pageStrokes.isNotEmpty()) {
                                            val undone = pageStrokes.removeAt(pageStrokes.lastIndex)
                                            redoStrokes.add(undone)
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
                                    enabled = redoStrokes.isNotEmpty(),
                                    onClick = {
                                        if (redoStrokes.isNotEmpty()) {
                                            pageStrokes.add(redoStrokes.removeAt(redoStrokes.lastIndex))
                                            persistCurrentPage()
                                        }
                                    },
                                    modifier = Modifier.testTag("pdf_redo_stroke_button"),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Redo,
                                        contentDescription = "إعادة آخر خط",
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

                            // قسم الأشكال: بيترسم بنفس لون وسمك القلم، وبيتحفظ مع باقي الملاحظات.
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                item {
                                    Text(
                                        text = "أشكال:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                item {
                                    ToolChip(
                                        selected = activeTool == PdfTool.RECT,
                                        label = "مستطيل",
                                        icon = Icons.Filled.CropSquare,
                                        onClick = {
                                            laserMode = false
                                            activeTool = PdfTool.RECT
                                        },
                                        testTag = "pdf_shape_rect",
                                    )
                                }
                                item {
                                    ToolChip(
                                        selected = activeTool == PdfTool.CIRCLE,
                                        label = "دايرة",
                                        icon = Icons.Filled.Circle,
                                        onClick = {
                                            laserMode = false
                                            activeTool = PdfTool.CIRCLE
                                        },
                                        testTag = "pdf_shape_circle",
                                    )
                                }
                                item {
                                    ToolChip(
                                        selected = activeTool == PdfTool.ARROW,
                                        label = "سهم",
                                        icon = Icons.Filled.NorthEast,
                                        onClick = {
                                            laserMode = false
                                            activeTool = PdfTool.ARROW
                                        },
                                        testTag = "pdf_shape_arrow",
                                    )
                                }
                                item {
                                    ToolChip(
                                        selected = activeTool == PdfTool.LINE,
                                        label = "خط",
                                        icon = Icons.Filled.Remove,
                                        onClick = {
                                            laserMode = false
                                            activeTool = PdfTool.LINE
                                        },
                                        testTag = "pdf_shape_line",
                                    )
                                }
                            }

                            // Color dots + stroke thickness slider for Pen / Highlighter / shapes
                            if (activeTool == PdfTool.PEN || activeTool == PdfTool.HIGHLIGHTER || isShapeTool(activeTool)) {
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

                // Page Canvas + Drawing Overlay (theme-matched paper backdrop)
                val viewportBackdrop = when (readTheme) {
                    PdfReadTheme.LIGHT -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    PdfReadTheme.SEPIA -> Color(0xFFE7DAC2)
                    PdfReadTheme.NIGHT -> Color(0xFF131924)
                    PdfReadTheme.OLED -> Color(0xFF040507)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(viewportBackdrop)
                        .padding(10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        errorMessage != null -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .clickable { renderAttempt += 1 }
                                    .padding(16.dp),
                            ) {
                                Text(
                                    text = errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center,
                                )
                                OutlinedButton(
                                    onClick = { renderAttempt += 1 },
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Text("جرّب تعرض الصفحة تاني", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        renderedBitmap != null -> {
                            val bmp = renderedBitmap!!
                            val aspect = if (pageAspect > 0f) pageAspect else bmp.height.toFloat() / bmp.width.toFloat()
                            // 100% معناها إن الصفحة بعرض الشاشة بالكامل، والطول بيتبع نسبة الصفحة،
                            // مش «الصفحة كلها جوه الشاشة» اللي كانت بتخلي العرض صغير حتى مع التكبير.
                            val baseWidth = if (containerSize.width > 0 && containerSize.height > 0) {
                                containerSize.width.toFloat()
                            } else {
                                fallbackWidthPx.toFloat()
                            }
                            val pageWidthPx = (baseWidth * zoomScale).coerceAtLeast(1f)
                            // ارتفاع الصفحة = العرض × نسبة الأبعاد. كانت مقسومة، فالصفحة كانت بتتحسب
                            // أقصر من حقيقتها، فالصورة بتتصغّر جوه الصندوق ومفيش مساحة تحريك رأسية.
                            val pageHeightPx = ((baseWidth * aspect) * zoomScale).coerceAtLeast(1f)
                            // الكانفس بقى هو الصفحة نفسها، فالإحداثيات بتبدأ من صفر وتنتهي عند مقاس الصفحة.
                            val bounds = remember(canvasBoxSize) {
                                FittedPageBounds(
                                    left = 0f,
                                    top = 0f,
                                    width = canvasBoxSize.width.toFloat().coerceAtLeast(1f),
                                    height = canvasBoxSize.height.toFloat().coerceAtLeast(1f),
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clipToBounds()
                                    .onSizeChanged { containerSize = it }
                                    // السحب بيتقاس على الإطار الثابت حوالين الصفحة مش على الصفحة نفسها،
                                    // وإلا الصفحة تتحرك مع الصباع في الوقت اللي بنقيس فيه الحركة.
                                    .then(
                                        if (activeTool == PdfTool.PAN && !laserMode) {
                                            Modifier
                                                .pointerInput(currentPage, uri) {
                                                    detectTapGestures(
                                                        onTap = {
                                                            barsExpanded = !barsExpanded
                                                        },
                                                        onDoubleTap = {
                                                            val nextZoom = if (zoomScale < 1.8f) 2.5f else 1f
                                                            zoomScale = nextZoom
                                                            if (nextZoom <= 1.01f) panOffset = Offset.Zero else clampPanToZoom(nextZoom)
                                                        },
                                                    )
                                                }
                                                .pointerInput(currentPage, uri) {
                                                    detectTransformGestures { _, pan, zoom, _ ->
                                                        val nextZoom = (zoomScale * zoom).coerceIn(1f, MAX_PDF_ZOOM)
                                                        zoomScale = nextZoom
                                                        val cw = containerSize.width.toFloat()
                                                        val ch = containerSize.height.toFloat()
                                                        val a = if (pageAspect > 0f) pageAspect else 1f
                                                        val bw = if (cw > 0f && ch > 0f) cw else 1f
                                                        val maxPanX = ((bw * nextZoom) - cw).coerceAtLeast(0f) / 2f
                                                        val maxPanY = (((bw * a) * nextZoom) - ch).coerceAtLeast(0f) / 2f
                                                        panOffset = Offset(
                                                            x = (panOffset.x + pan.x).coerceIn(-maxPanX, maxPanX),
                                                            y = (panOffset.y + pan.y).coerceIn(-maxPanY, maxPanY),
                                                        )
                                                    }
                                                }
                                        } else {
                                            Modifier
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                            Box(
                                modifier = Modifier
                                    .then(
                                        if (containerSize.width <= 0 || containerSize.height <= 0) {
                                            // أول إطار قبل ما نعرف مساحة العرض: خليها تملأ المساحة بدل مقاس 1 بكسل.
                                            Modifier.fillMaxSize()
                                        } else {
                                            // requiredSize مش size: مقاس الصفحة المكبّرة أكبر من المساحة المتاحة،
                                            // و size بيتقصّر على قيود الأب فالتكبير ما كانش بيبان خالص.
                                            Modifier.requiredSize(
                                                width = with(localDensity) { pageWidthPx.toDp() },
                                                height = with(localDensity) { pageHeightPx.toDp() },
                                            )
                                        },
                                    )
                                    // absoluteOffset مش offset: offset بيتقلب في الاتجاه من اليمين للشمال،
                                    // فكانت الصفحة بتتحرك عكس صباعه.
                                    .absoluteOffset { IntOffset(panOffset.x.roundToInt(), panOffset.y.roundToInt()) }
                                    .graphicsLayer { rotationZ = pageRotationDegrees.toFloat() }
                                    .onSizeChanged { canvasBoxSize = it },
                                contentAlignment = Alignment.Center,
                            ) {
                                val pageColorFilter = when (readTheme) {
                                    PdfReadTheme.LIGHT -> null
                                    PdfReadTheme.SEPIA -> SEPIA_PAGE_FILTER
                                    PdfReadTheme.NIGHT -> NIGHT_PAGE_FILTER
                                    PdfReadTheme.OLED -> OLED_PAGE_FILTER
                                }
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    shadowElevation = if (readTheme == PdfReadTheme.OLED) 0.dp else 6.dp,
                                    color = Color.Transparent,
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "صفحة ${currentPage + 1} من $title",
                                            contentScale = ContentScale.Fit,
                                            colorFilter = pageColorFilter,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        if (readingDim > 0.01f) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        (if (readTheme == PdfReadTheme.SEPIA) Color(0xFF452C12) else Color.Black)
                                                            .copy(alpha = readingDim),
                                                    ),
                                            )
                                        }
                                    }
                                }

                                // قيم الليزر بتتقري هنا عشان الكانفس يرسم من جديد مع كل خطوة في الاختفاء.
                                val laserDrawAlpha = laserAlpha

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
                                                                redoStrokes.clear()
                                                                persistCurrentPage()
                                                            }
                                                            inProgressStroke = null
                                                        },
                                                        onDragCancel = {
                                                            inProgressStroke = null
                                                        },
                                                    )
                                                }

                                                PdfTool.RECT, PdfTool.CIRCLE, PdfTool.ARROW, PdfTool.LINE -> Modifier.pointerInput(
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
                                                                points = listOf(PdfPoint(nx, ny), PdfPoint(nx, ny)),
                                                            )
                                                        },
                                                        onDrag = { change, _ ->
                                                            change.consume()
                                                            val cur = inProgressStroke ?: return@detectDragGestures
                                                            if (cur.points.isEmpty()) return@detectDragGestures
                                                            val nx = ((change.position.x - bounds.left) / bounds.width).coerceIn(0f, 1f)
                                                            val ny = ((change.position.y - bounds.top) / bounds.height).coerceIn(0f, 1f)
                                                            inProgressStroke = cur.copy(
                                                                points = listOf(cur.points.first(), PdfPoint(nx, ny)),
                                                            )
                                                        },
                                                        onDragEnd = {
                                                            inProgressStroke?.let { finished ->
                                                                val a = finished.points.firstOrNull()
                                                                val b = finished.points.getOrNull(1)
                                                                if (a != null && b != null) {
                                                                    val dx = b.x - a.x
                                                                    val dy = b.y - a.y
                                                                    // ضغطة صغيرة بالغلط ما تسيبش شكل بايظ على الصفحة.
                                                                    if ((dx * dx) + (dy * dy) > 0.0004f) {
                                                                        pageStrokes.add(finished)
                                                                        redoStrokes.clear()
                                                                        persistCurrentPage()
                                                                    }
                                                                }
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
                                                            val removed = pageStrokes.removeAll { strokeHitTest(it, nx, ny) }
                                                            if (removed) persistCurrentPage()
                                                        }
                                                    }
                                                    .pointerInput(bounds, currentPage) {
                                                        detectDragGestures { change, _ ->
                                                            change.consume()
                                                            val nx = ((change.position.x - bounds.left) / bounds.width).coerceIn(0f, 1f)
                                                            val ny = ((change.position.y - bounds.top) / bounds.height).coerceIn(0f, 1f)
                                                            val removed = pageStrokes.removeAll { strokeHitTest(it, nx, ny) }
                                                            if (removed) persistCurrentPage()
                                                        }
                                                    }

                                                PdfTool.PAN -> if (laserMode) {
                                                    Modifier.pointerInput(currentPage, bounds, uri) {
                                                        detectDragGestures(
                                                            onDragStart = { startPos ->
                                                                if (bounds.width <= 0f || bounds.height <= 0f) return@detectDragGestures
                                                                val nx = ((startPos.x - bounds.left) / bounds.width).coerceIn(0f, 1f)
                                                                val ny = ((startPos.y - bounds.top) / bounds.height).coerceIn(0f, 1f)
                                                                laserTrail.clear()
                                                                laserTrail.add(PdfPoint(nx, ny))
                                                                laserAlpha = 1f
                                                                laserDrawing = true
                                                            },
                                                            onDrag = { change, _ ->
                                                                change.consume()
                                                                val nx = ((change.position.x - bounds.left) / bounds.width).coerceIn(0f, 1f)
                                                                val ny = ((change.position.y - bounds.top) / bounds.height).coerceIn(0f, 1f)
                                                                laserTrail.add(PdfPoint(nx, ny))
                                                            },
                                                            onDragEnd = {
                                                                laserDrawing = false
                                                                laserFadeKey += 1
                                                            },
                                                            onDragCancel = {
                                                                laserDrawing = false
                                                                laserFadeKey += 1
                                                            },
                                                        )
                                                    }
                                                } else {
                                                    Modifier
                                                }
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

                                        // الأشكال بتترسم من نقطتين: أول نقطة وآخر نقطة من السحب.
                                        if (isShapeTool(stroke.tool)) {
                                            val a = stroke.points.first()
                                            val b = stroke.points.getOrNull(1) ?: a
                                            val x0 = bounds.left + a.x * bounds.width
                                            val y0 = bounds.top + a.y * bounds.height
                                            val x1 = bounds.left + b.x * bounds.width
                                            val y1 = bounds.top + b.y * bounds.height
                                            val topLeft = Offset(minOf(x0, x1), minOf(y0, y1))
                                            val w = kotlin.math.abs(x1 - x0)
                                            val h = kotlin.math.abs(y1 - y0)
                                            when (stroke.tool) {
                                                PdfTool.RECT -> drawRect(
                                                    color = strokeColor,
                                                    topLeft = topLeft,
                                                    size = Size(w, h),
                                                    style = Stroke(width = pxWidth, join = StrokeJoin.Round),
                                                )

                                                PdfTool.CIRCLE -> drawOval(
                                                    color = strokeColor,
                                                    topLeft = topLeft,
                                                    size = Size(w, h),
                                                    style = Stroke(width = pxWidth),
                                                )

                                                PdfTool.ARROW -> {
                                                    drawLine(
                                                        color = strokeColor,
                                                        start = Offset(x0, y0),
                                                        end = Offset(x1, y1),
                                                        strokeWidth = pxWidth,
                                                        cap = StrokeCap.Round,
                                                    )
                                                    val len = kotlin.math.sqrt(((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0)).toDouble())
                                                    val head = (len * 0.22).coerceAtLeast(pxWidth * 4.0)
                                                    val ang = kotlin.math.atan2((y1 - y0).toDouble(), (x1 - x0).toDouble())
                                                    val spread = Math.PI / 7.0
                                                    listOf(ang + Math.PI - spread, ang + Math.PI + spread).forEach { wing ->
                                                        drawLine(
                                                            color = strokeColor,
                                                            start = Offset(x1, y1),
                                                            end = Offset(
                                                                x1 + (kotlin.math.cos(wing) * head).toFloat(),
                                                                y1 + (kotlin.math.sin(wing) * head).toFloat(),
                                                            ),
                                                            strokeWidth = pxWidth,
                                                            cap = StrokeCap.Round,
                                                        )
                                                    }
                                                }

                                                else -> drawLine(
                                                    color = strokeColor,
                                                    start = Offset(x0, y0),
                                                    end = Offset(x1, y1),
                                                    strokeWidth = pxWidth,
                                                    cap = StrokeCap.Round,
                                                )
                                            }
                                            return
                                        }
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

                                    // مسار الليزر: بيتحرك مع نفس تحويل الصفحة، وبيختفي لوحده.
                                    if (laserTrail.isNotEmpty()) {
                                        val laserPath = Path()
                                        laserTrail.forEachIndexed { idx, p ->
                                            val lx = bounds.left + p.x * bounds.width
                                            val ly = bounds.top + p.y * bounds.height
                                            if (idx == 0) laserPath.moveTo(lx, ly) else laserPath.lineTo(lx, ly)
                                        }
                                        val coreWidth = (bounds.width * 0.005f).coerceAtLeast(2f)
                                        drawPath(
                                            path = laserPath,
                                            color = Color(0xFFFF1744).copy(alpha = 0.20f * laserDrawAlpha),
                                            style = Stroke(
                                                width = coreWidth * 2.6f,
                                                cap = StrokeCap.Round,
                                                join = StrokeJoin.Round,
                                            ),
                                        )
                                        drawPath(
                                            path = laserPath,
                                            color = Color(0xFFFF1744).copy(alpha = 0.92f * laserDrawAlpha),
                                            style = Stroke(
                                                width = coreWidth,
                                                cap = StrokeCap.Round,
                                                join = StrokeJoin.Round,
                                            ),
                                        )
                                    }
                                }
                            }
                            } // Close zoomed page Box so the side toolbar stays anchored to viewport!

                            // شريط الأدوات على حرف الصفحة الثابت، عمره ما يخرج بره الشاشة وقت التكبير.
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 6.dp),
                                shape = RoundedCornerShape(26.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                shadowElevation = 3.dp,
                                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    // التحريك بقى هنا مع التكبير والوضع الليلي، وبيبان مفعّل بلون واضح.
                                    IconButton(
                                        onClick = {
                                            laserMode = false
                                            activeTool = PdfTool.PAN
                                            // التحريك مش رسم، فبنقفل شريط القلم عشان شريط الصفحات يرجع.
                                            showAnnotationBar = false
                                        },
                                        modifier = Modifier
                                            .testTag("pdf_pan_tool_button")
                                            .background(
                                                color = if (activeTool == PdfTool.PAN && !laserMode) {
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                } else {
                                                    Color.Transparent
                                                },
                                                shape = CircleShape,
                                            ),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PanTool,
                                            contentDescription = if (activeTool == PdfTool.PAN && !laserMode) {
                                                "وضع التحريك مفعّل"
                                            } else {
                                                "تحريك الصفحة"
                                            },
                                            tint = if (activeTool == PdfTool.PAN && !laserMode) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }

                                    HorizontalDivider(
                                        modifier = Modifier
                                            .width(24.dp)
                                            .padding(vertical = 2.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )

                                    IconButton(
                                        enabled = zoomScale < MAX_PDF_ZOOM,
                                        onClick = {
                                            zoomScale = (zoomScale + 0.5f).coerceAtMost(MAX_PDF_ZOOM)
                                            clampPanToZoom(zoomScale)
                                        },
                                    ) {
                                        Icon(Icons.Filled.ZoomIn, "تكبير الصفحة", Modifier.size(18.dp))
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
                                            .padding(vertical = 2.dp),
                                    )

                                    IconButton(
                                        enabled = zoomScale > 1.01f,
                                        onClick = {
                                            zoomScale = (zoomScale - 0.5f).coerceAtLeast(1f)
                                            clampPanToZoom(zoomScale)
                                        },
                                    ) {
                                        Icon(Icons.Filled.ZoomOut, "تصغير الصفحة", Modifier.size(18.dp))
                                    }

                                    HorizontalDivider(
                                        modifier = Modifier
                                            .width(24.dp)
                                            .padding(vertical = 2.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )

                                    IconButton(
                                        onClick = { showComfortBar = !showComfortBar },
                                        modifier = Modifier.testTag("pdf_comfort_bar_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Brightness6,
                                            contentDescription = "راحة العين والسطوع",
                                            tint = if (showComfortBar || readingDim > 0.01f) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            val next = when (readTheme) {
                                                PdfReadTheme.LIGHT -> PdfReadTheme.SEPIA
                                                PdfReadTheme.SEPIA -> PdfReadTheme.NIGHT
                                                PdfReadTheme.NIGHT -> PdfReadTheme.OLED
                                                PdfReadTheme.OLED -> PdfReadTheme.LIGHT
                                            }
                                            readTheme = next
                                            PdfReaderPrefs.setReadTheme(context, next)
                                        },
                                        modifier = Modifier.testTag("pdf_night_mode_button"),
                                    ) {
                                        Icon(
                                            imageVector = when (readTheme) {
                                                PdfReadTheme.LIGHT -> Icons.Filled.LightMode
                                                PdfReadTheme.SEPIA -> Icons.Filled.MenuBook
                                                PdfReadTheme.NIGHT, PdfReadTheme.OLED -> Icons.Filled.DarkMode
                                            },
                                            contentDescription = "وضع القراءة: ${readTheme.labelAr}",
                                            tint = when (readTheme) {
                                                PdfReadTheme.LIGHT -> MaterialTheme.colorScheme.onSurfaceVariant
                                                PdfReadTheme.SEPIA -> Color(0xFFB45309)
                                                PdfReadTheme.NIGHT -> MaterialTheme.colorScheme.primary
                                                PdfReadTheme.OLED -> Color(0xFF38BDF8)
                                            },
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }

                                    IconButton(
                                        onClick = { pageRotationDegrees = (pageRotationDegrees + 90) % 360 },
                                        modifier = Modifier.testTag("pdf_rotate_page_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.RotateRight,
                                            contentDescription = "تدوير الصفحة 90 درجة",
                                            tint = if (pageRotationDegrees != 0) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }

                                    if (pageCount > 1) {
                                        IconButton(
                                            onClick = { showThumbnailStrip = !showThumbnailStrip },
                                            modifier = Modifier.testTag("pdf_thumbnails_toggle_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ViewCarousel,
                                                contentDescription = "معاينة مصغرات الصفحات",
                                                tint = if (showThumbnailStrip) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = { showPageGrid = true },
                                            modifier = Modifier.testTag("pdf_page_grid_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.GridView,
                                                contentDescription = "عرض كل الصفحات كشبكة",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            val page = currentPage
                                            val updated = if (page in bookmarkedPages) {
                                                bookmarkedPages - page
                                            } else {
                                                bookmarkedPages + page
                                            }
                                            bookmarkedPages = updated
                                            PdfReaderPrefs.setBookmarks(context, docKey, updated)
                                        },
                                        modifier = Modifier.testTag("pdf_bookmark_button"),
                                    ) {
                                        Icon(
                                            imageVector = if (currentPage in bookmarkedPages) {
                                                Icons.Filled.Bookmark
                                            } else {
                                                Icons.Filled.BookmarkBorder
                                            },
                                            contentDescription = "حفظ الصفحة في المراجع",
                                            tint = if (currentPage in bookmarkedPages) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }

                                    IconButton(
                                        onClick = { showBookmarks = true },
                                        modifier = Modifier.testTag("pdf_bookmarks_list_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.List,
                                            contentDescription = "المراجع والانتقال لصفحة",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }

                                    if (aiRepository != null && !showAnnotationBar) {
                                        IconButton(
                                            onClick = openAiSheetWithPage,
                                            modifier = Modifier.testTag("pdf_ai_fab_pill"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.AutoAwesome,
                                                contentDescription = "لخّص / اسأل الذكي",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }

                                    HorizontalDivider(
                                        modifier = Modifier
                                            .width(24.dp)
                                            .padding(vertical = 2.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )

                                    // فتح وقفل أشرطة القارئ من نفس شريط الحرف.
                                    IconButton(
                                        onClick = { barsExpanded = !barsExpanded },
                                        modifier = Modifier.testTag("pdf_bars_toggle"),
                                    ) {
                                        Icon(
                                            imageVector = if (barsExpanded) {
                                                Icons.Filled.KeyboardArrowDown
                                            } else {
                                                Icons.Filled.KeyboardArrowUp
                                            },
                                            contentDescription = if (barsExpanded) {
                                                "إخفاء أشرطة الأدوات"
                                            } else {
                                                "إظهار أشرطة الأدوات"
                                            },
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        } // Close outer viewport Box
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

                // Footer page navigation + Adobe-style thumbnail filmstrip
                if (pageCount > 1) {
                    AnimatedVisibility(visible = barsExpanded && !showAnnotationBar) {
                        Column {
                            AnimatedVisibility(visible = showThumbnailStrip) {
                                val thumbRenderer = rendererHolder.second
                                if (thumbRenderer != null) {
                                    PdfThumbnailStrip(
                                        docKey = docKey,
                                        renderer = thumbRenderer,
                                        pageCount = pageCount,
                                        currentPage = currentPage,
                                        bookmarkedPages = bookmarkedPages,
                                        annotatedPages = annotatedPages,
                                        colorFilter = when (readTheme) {
                                            PdfReadTheme.LIGHT -> null
                                            PdfReadTheme.SEPIA -> SEPIA_PAGE_FILTER
                                            PdfReadTheme.NIGHT -> NIGHT_PAGE_FILTER
                                            PdfReadTheme.OLED -> OLED_PAGE_FILTER
                                        },
                                        onSelectPage = { idx -> currentPage = idx },
                                    )
                                }
                            }
                            HorizontalDivider()
                            Surface(color = MaterialTheme.colorScheme.surface) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    var sliderPage by remember(currentPage, pageCount) {
                                        mutableFloatStateOf(currentPage.toFloat())
                                    }
                                    Slider(
                                        value = sliderPage,
                                        onValueChange = { sliderPage = it },
                                        onValueChangeFinished = {
                                            currentPage = sliderPage.toInt().coerceIn(0, pageCount - 1)
                                        },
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
                                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "الصفحة السابقة")
                                        }
                                        val footerPct = (((currentPage + 1).toFloat() / pageCount.toFloat()) * 100f).toInt().coerceIn(0, 100)
                                        Surface(
                                            onClick = { showBookmarks = true },
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("pdf_page_jump_button"),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Text(
                                                    text = "$LRM${currentPage + 1} / $pageCount$LRM",
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        textDirection = TextDirection.Ltr,
                                                    ),
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = MaterialTheme.colorScheme.primary,
                                                ) {
                                                    Text(
                                                        text = "$footerPct%",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                        FilledTonalIconButton(
                                            onClick = { if (currentPage < pageCount - 1) currentPage += 1 },
                                            enabled = currentPage < pageCount - 1,
                                            modifier = Modifier.testTag("pdf_next_page_button"),
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "الصفحة التالية")
                                        }
                                    }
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

        if (showPageGrid) {
            val gridRenderer = rendererHolder.second
            if (gridRenderer != null) {
                PdfPageGridDialog(
                    docKey = docKey,
                    renderer = gridRenderer,
                    pageCount = pageCount,
                    currentPage = currentPage,
                    bookmarkedPages = bookmarkedPages,
                    annotatedPages = annotatedPages,
                    colorFilter = when (readTheme) {
                        PdfReadTheme.LIGHT -> null
                        PdfReadTheme.SEPIA -> SEPIA_PAGE_FILTER
                        PdfReadTheme.NIGHT -> NIGHT_PAGE_FILTER
                        PdfReadTheme.OLED -> OLED_PAGE_FILTER
                    },
                    onSelectPage = { idx ->
                        currentPage = idx
                        showPageGrid = false
                    },
                    onDismiss = { showPageGrid = false },
                )
            }
        }

        if (showBookmarks) {
            AlertDialog(
                onDismissRequest = { showBookmarks = false },
                title = { Text("المراجع والانتقال السريع", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (bookmarkedPages.isEmpty()) {
                                "لا توجد صفحات محفوظة بعد. اضغط أيقونة العلامة لحفظ الصفحة الحالية."
                            } else {
                                "الصفحات المحفوظة (${bookmarkedPages.size})"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val bmRenderer = rendererHolder.second
                        bookmarkedPages.sorted().forEach { page ->
                            var miniBmp by remember(bmRenderer, docKey, page) {
                                mutableStateOf(PdfThumbCache.get(docKey, page, 132))
                            }
                            LaunchedEffect(bmRenderer, docKey, page) {
                                if (miniBmp == null && bmRenderer != null) {
                                    miniBmp = renderPdfThumbnailCached(docKey, bmRenderer, page, 132)
                                }
                            }
                            Surface(
                                onClick = {
                                    currentPage = page.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
                                    showBookmarks = false
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(34.dp)
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.White),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (miniBmp != null) {
                                            Image(
                                                bitmap = miniBmp!!.asImageBitmap(),
                                                contentDescription = "مصغرة صفحة ${page + 1}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "صفحة ${page + 1}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (page in annotatedPages) {
                                            Text(
                                                text = "تحتوي على ملاحظات بالقلم",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    IconButton(onClick = {
                                        val updated = bookmarkedPages - page
                                        bookmarkedPages = updated
                                        PdfReaderPrefs.setBookmarks(context, docKey, updated)
                                    }) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "حذف الصفحة من المراجع",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = jumpPageText,
                                onValueChange = { value ->
                                    jumpPageText = value.filter { it.isDigit() }.take(5)
                                },
                                label = { Text("اذهب لصفحة (1 - $pageCount)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    val target = jumpPageText.toIntOrNull()
                                    if (target != null && target >= 1) {
                                        currentPage = (target - 1).coerceIn(0, (pageCount - 1).coerceAtLeast(0))
                                        jumpPageText = ""
                                        showBookmarks = false
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text("اذهب")
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showBookmarks = false }) { Text("إغلاق") }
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
            pageBitmap = aiPageBitmap ?: renderedBitmap,
            onDismiss = {
                showAiSheet = false
                aiPageBitmap?.let { if (!it.isRecycled) it.recycle() }
                aiPageBitmap = null
            },
            onContinueInFullAi = onAskInFullAi?.let { callback ->
                { prompt ->
                    showAiSheet = false
                    onDismiss()
                    callback(prompt)
                }
            },
            onSaveToVault = onSaveAiToVault,
        )
    }
}

private fun isShapeTool(tool: PdfTool): Boolean =
    tool == PdfTool.RECT || tool == PdfTool.CIRCLE || tool == PdfTool.ARROW || tool == PdfTool.LINE

/**
 * لمسة الممحاة: الأشكال بتتقاس على حوافها مش على خط وهمي بين نقطتيها.
 */
private fun strokeHitTest(stroke: PdfStroke, nx: Float, ny: Float): Boolean {
    if (!isShapeTool(stroke.tool)) return strokeContainsNormalizedPoint(stroke, nx, ny)
    val a = stroke.points.firstOrNull() ?: return false
    val b = stroke.points.getOrNull(1) ?: a
    val left = minOf(a.x, b.x)
    val right = maxOf(a.x, b.x)
    val top = minOf(a.y, b.y)
    val bottom = maxOf(a.y, b.y)
    val r = 0.03f
    return when (stroke.tool) {
        PdfTool.RECT -> {
            val nearVertical = (kotlin.math.abs(nx - left) <= r || kotlin.math.abs(nx - right) <= r) &&
                ny >= top - r && ny <= bottom + r
            val nearHorizontal = (kotlin.math.abs(ny - top) <= r || kotlin.math.abs(ny - bottom) <= r) &&
                nx >= left - r && nx <= right + r
            nearVertical || nearHorizontal
        }

        PdfTool.CIRCLE -> {
            val cx = (left + right) / 2f
            val cy = (top + bottom) / 2f
            val rx = ((right - left) / 2f).coerceAtLeast(0.001f)
            val ry = ((bottom - top) / 2f).coerceAtLeast(0.001f)
            val dx = (nx - cx) / rx
            val dy = (ny - cy) / ry
            kotlin.math.abs(kotlin.math.sqrt((dx * dx) + (dy * dy)) - 1f) <= 0.18f
        }

        else -> strokeContainsNormalizedPoint(stroke, nx, ny)
    }
}

private suspend fun renderPdfThumbnailCached(
    docKey: String,
    renderer: PdfRenderer,
    pageIdx: Int,
    widthPx: Int,
): Bitmap? = withContext(Dispatchers.IO) {
    PdfThumbCache.get(docKey, pageIdx, widthPx)?.let { return@withContext it }
    runCatching {
        synchronized(renderer) {
            renderer.openPage(pageIdx).use { p ->
                val h = (widthPx * (p.height.toFloat() / p.width.coerceAtLeast(1).toFloat()))
                    .toInt()
                    .coerceIn(100, 340)
                val bmp = Bitmap.createBitmap(widthPx, h, Bitmap.Config.RGB_565)
                bmp.eraseColor(android.graphics.Color.WHITE)
                p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                PdfThumbCache.put(docKey, pageIdx, widthPx, bmp)
                bmp
            }
        }
    }.getOrNull()
}

@Composable
private fun PdfThumbnailStrip(
    docKey: String,
    renderer: PdfRenderer,
    pageCount: Int,
    currentPage: Int,
    bookmarkedPages: Set<Int>,
    annotatedPages: Set<Int>,
    colorFilter: ColorFilter?,
    onSelectPage: (Int) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items((0 until pageCount).toList(), key = { it }) { pageIdx ->
                val isSelected = pageIdx == currentPage
                val isBookmarked = pageIdx in bookmarkedPages
                val isAnnotated = pageIdx in annotatedPages
                var thumb by remember(docKey, renderer, pageIdx) {
                    mutableStateOf(PdfThumbCache.get(docKey, pageIdx, 132))
                }

                LaunchedEffect(docKey, renderer, pageIdx) {
                    if (thumb == null) {
                        thumb = renderPdfThumbnailCached(docKey, renderer, pageIdx, 132)
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(10.dp),
                        )
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { onSelectPage(pageIdx) }
                        .padding(3.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(54.dp)
                            .height(72.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (thumb != null) {
                            Image(
                                bitmap = thumb!!.asImageBitmap(),
                                contentDescription = "مصغرة صفحة ${pageIdx + 1}",
                                contentScale = ContentScale.Crop,
                                colorFilter = colorFilter,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.5.dp)
                        }
                        if (isBookmarked) {
                            Icon(
                                imageVector = Icons.Filled.Bookmark,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(12.dp),
                            )
                        }
                        if (isAnnotated) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(3.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE11D48)),
                            )
                        }
                    }
                    Text(
                        text = "${pageIdx + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PdfPageGridDialog(
    docKey: String,
    renderer: PdfRenderer,
    pageCount: Int,
    currentPage: Int,
    bookmarkedPages: Set<Int>,
    annotatedPages: Set<Int>,
    colorFilter: ColorFilter?,
    onSelectPage: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "كل الصفحات ($pageCount)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "اضغط على أي صفحة للانتقال المباشر",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        // فوق طبقة الزووم/السحب: من غير zIndex اللمسة بتوصل للـpointerInput
                        // اللي تحت وزرار الإغلاق مايستجيبش (نفس مشكلة عارض الصور).
                        IconButton(onClick = onDismiss, modifier = Modifier.zIndex(2f)) {
                            Icon(Icons.Filled.Close, contentDescription = "إغلاق شبكة الصفحات")
                        }
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    gridItems((0 until pageCount).toList(), key = { "grid_$it" }) { pageIdx ->
                        val isSelected = pageIdx == currentPage
                        val isBookmarked = pageIdx in bookmarkedPages
                        val isAnnotated = pageIdx in annotatedPages
                        var thumb by remember(docKey, renderer, pageIdx) {
                            mutableStateOf(PdfThumbCache.get(docKey, pageIdx, 220))
                        }
                        LaunchedEffect(docKey, renderer, pageIdx) {
                            if (thumb == null) {
                                thumb = renderPdfThumbnailCached(docKey, renderer, pageIdx, 220)
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { onSelectPage(pageIdx) }
                                .padding(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(132.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb!!.asImageBitmap(),
                                        contentDescription = "صفحة ${pageIdx + 1}",
                                        contentScale = ContentScale.Crop,
                                        colorFilter = colorFilter,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                }
                                if (isBookmarked) {
                                    Icon(
                                        imageVector = Icons.Filled.Bookmark,
                                        contentDescription = "صفحة محفوظة",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(16.dp),
                                    )
                                }
                                if (isAnnotated) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFFE11D48),
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(4.dp)
                                            .size(9.dp),
                                    ) {}
                                }
                            }
                            Text(
                                text = "صفحة ${pageIdx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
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
