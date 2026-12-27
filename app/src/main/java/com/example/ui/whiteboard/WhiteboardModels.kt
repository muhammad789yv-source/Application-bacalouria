package com.example.ui.whiteboard

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class WhiteboardTool(val labelAr: String) {
    PEN("قلم"),
    HIGHLIGHTER("تظليل"),
    ERASER("ممحاة"),
    LASER("ليزر"),
    LINE("خط"),
    RECTANGLE("مستطيل"),
    CIRCLE("دائرة"),
    ARROW("سهم"),
    TEXT("نص"),
}

enum class EraserMode(val labelAr: String, val hintAr: String) {
    OBJECT("ممحاة كاملة", "يمسح الخط أو الشكل بالكامل"),
    PRECISION("ممحاة دقيقة", "مسح ناعم وعريض"),
}

enum class BoardBackground(
    val labelAr: String,
    val bgColor: Int,
    val lineColor: Int,
    val defaultInk: Int,
    val isDark: Boolean,
) {
    WHITE("أبيض", Color.WHITE, Color.rgb(226, 232, 240), Color.rgb(15, 23, 42), false),
    CHALKBOARD("سبورة خضراء", Color.rgb(18, 63, 47), Color.argb(60, 255, 255, 255), Color.WHITE, true),
    LINED("دفتر مسطّر", Color.rgb(255, 252, 245), Color.rgb(191, 219, 254), Color.rgb(30, 41, 59), false),
    GRID("مربعات رياضيات", Color.rgb(248, 250, 252), Color.rgb(203, 213, 225), Color.rgb(15, 23, 42), false),
    DARK_SLATE("داكن أنيق", Color.rgb(15, 23, 42), Color.argb(45, 148, 163, 184), Color.WHITE, true),
}

data class NormalizedPoint(val x: Float, val y: Float)

sealed interface BoardElement {
    val id: String
}

data class StrokeElement(
    override val id: String = UUID.randomUUID().toString(),
    val points: List<NormalizedPoint>,
    val color: Int,
    /** Stroke width as a fraction of canvas min-dimension (e.g. 0.008f). */
    val widthRatio: Float,
    val isHighlighter: Boolean = false,
    val isEraser: Boolean = false,
) : BoardElement

data class ShapeElement(
    override val id: String = UUID.randomUUID().toString(),
    val tool: WhiteboardTool,
    val start: NormalizedPoint,
    val end: NormalizedPoint,
    val color: Int,
    val widthRatio: Float,
) : BoardElement

data class TextElement(
    override val id: String = UUID.randomUUID().toString(),
    val position: NormalizedPoint,
    val text: String,
    val color: Int,
    val textSizeRatio: Float = 0.042f,
) : BoardElement

data class LaserPoint(
    val point: NormalizedPoint,
    val timestampMs: Long,
)

data class WhiteboardSlide(
    val id: String = UUID.randomUUID().toString(),
    val background: BoardBackground = BoardBackground.WHITE,
    val elements: List<BoardElement> = emptyList(),
    val redoStack: List<BoardElement> = emptyList(),
    val undoHistory: List<List<BoardElement>> = emptyList(),
    val redoHistory: List<List<BoardElement>> = emptyList(),
    val backgroundImagePath: String? = null,
)

/** Thread-safe snapshot pushed from Compose UI to the background MP4 encoder thread. */
data class WhiteboardRenderSnapshot(
    val slide: WhiteboardSlide,
    val activeStroke: StrokeElement?,
    val activeShape: ShapeElement?,
    val laserPoints: List<LaserPoint>,
    val backgroundBitmap: Bitmap?,
    val eraserCursor: NormalizedPoint? = null,
    val eraserCursorRadiusRatio: Float = 0.055f,
)

private fun distToSegment(
    px: Float,
    py: Float,
    ax: Float,
    ay: Float,
    bx: Float,
    by: Float,
): Float {
    val vx = bx - ax
    val vy = by - ay
    val lenSq = vx * vx + vy * vy
    if (lenSq <= 1e-8f) {
        val dx = px - ax
        val dy = py - ay
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }
    val t = (((px - ax) * vx + (py - ay) * vy) / lenSq).coerceIn(0f, 1f)
    val projX = ax + t * vx
    val projY = ay + t * vy
    val dx = px - projX
    val dy = py - projY
    return kotlin.math.sqrt(dx * dx + dy * dy)
}

/** Smooth normalized-space hit testing for whole-object erasing. */
fun hitTestBoardElement(
    element: BoardElement,
    pt: NormalizedPoint,
    radius: Float,
): Boolean = when (element) {
    is StrokeElement -> {
        if (element.isEraser || element.points.isEmpty()) {
            false
        } else {
            val hitR = radius + element.widthRatio * (if (element.isHighlighter) 1.5f else 0.7f)
            if (element.points.size == 1) {
                val p0 = element.points[0]
                val dx = pt.x - p0.x
                val dy = pt.y - p0.y
                kotlin.math.sqrt(dx * dx + dy * dy) <= hitR
            } else {
                var hit = false
                for (i in 1 until element.points.size) {
                    val a = element.points[i - 1]
                    val b = element.points[i]
                    if (distToSegment(pt.x, pt.y, a.x, a.y, b.x, b.y) <= hitR) {
                        hit = true
                        break
                    }
                }
                hit
            }
        }
    }
    is ShapeElement -> {
        val hitR = radius + element.widthRatio * 0.7f
        when (element.tool) {
            WhiteboardTool.LINE, WhiteboardTool.ARROW ->
                distToSegment(
                    pt.x, pt.y,
                    element.start.x, element.start.y,
                    element.end.x, element.end.y,
                ) <= hitR
            WhiteboardTool.RECTANGLE, WhiteboardTool.CIRCLE -> {
                val left = min(element.start.x, element.end.x)
                val right = maxOf(element.start.x, element.end.x)
                val top = min(element.start.y, element.end.y)
                val bottom = maxOf(element.start.y, element.end.y)
                val nearEdge = (pt.x in (left - hitR)..(right + hitR) &&
                    (kotlin.math.abs(pt.y - top) <= hitR || kotlin.math.abs(pt.y - bottom) <= hitR)) ||
                    (pt.y in (top - hitR)..(bottom + hitR) &&
                        (kotlin.math.abs(pt.x - left) <= hitR || kotlin.math.abs(pt.x - right) <= hitR))
                val inside = pt.x in left..right && pt.y in top..bottom
                nearEdge || inside
            }
            else -> false
        }
    }
    is TextElement -> {
        val approxW = (element.text.length.coerceIn(4, 24) * 0.022f).coerceAtLeast(0.14f)
        val approxH = (element.text.lines().size.coerceIn(1, 5) * 0.068f).coerceAtLeast(0.075f)
        pt.x in (element.position.x - radius)..(element.position.x + approxW + radius) &&
            pt.y in (element.position.y - radius)..(element.position.y + approxH + radius)
    }
}

val WHITEBOARD_COLORS = listOf(
    Color.rgb(15, 23, 42),     // Ink Dark
    Color.WHITE,               // Chalk White
    Color.rgb(220, 38, 38),    // Red
    Color.rgb(29, 78, 216),    // Sapphire Blue
    Color.rgb(5, 150, 105),    // Emerald Green
    Color.rgb(234, 88, 12),    // Vivid Orange
    Color.rgb(124, 58, 237),   // Royal Purple
    Color.rgb(250, 204, 21),   // Highlighter Yellow
)

enum class WhiteboardRecOrientation(val labelAr: String, val shortLabelAr: String) {
    AUTO("تلقائي", "تلقائي"),
    LANDSCAPE("أفقي (16:9)", "16:9"),
    PORTRAIT("عمودي (9:16)", "9:16"),
}

enum class WhiteboardRecQuality(val labelAr: String, val shortLabelAr: String) {
    HD_720("قياسية (720p)", "720p"),
    FHD_1080("عالية (1080p)", "1080p"),
}

data class WhiteboardRecordingConfig(
    val orientation: WhiteboardRecOrientation = WhiteboardRecOrientation.AUTO,
    val quality: WhiteboardRecQuality = WhiteboardRecQuality.HD_720,
    val fps: Int = 24,
    val captureFullStudio: Boolean = true,
    val withAudio: Boolean = true,
    val showSlideBadge: Boolean = true,
    val showTimerBadge: Boolean = true,
    val showBrandTag: Boolean = false,
) {
    fun resolveDimensions(isScreenLandscape: Boolean): Pair<Int, Int> {
        val landscape = when (orientation) {
            WhiteboardRecOrientation.AUTO -> isScreenLandscape
            WhiteboardRecOrientation.LANDSCAPE -> true
            WhiteboardRecOrientation.PORTRAIT -> false
        }
        return when (quality) {
            WhiteboardRecQuality.HD_720 -> if (landscape) 1280 to 720 else 720 to 1280
            WhiteboardRecQuality.FHD_1080 -> if (landscape) 1920 to 1080 else 1080 to 1920
        }
    }

    fun resolvedBitrate(): Int = when (quality) {
        WhiteboardRecQuality.HD_720 -> if (fps >= 24) 2_800_000 else 2_200_000
        WhiteboardRecQuality.FHD_1080 -> if (fps >= 24) 5_200_000 else 4_000_000
    }

    fun summaryAr(): String {
        val mode = if (captureFullStudio) "الشاشة كاملة" else "السبورة فقط"
        return "${orientation.shortLabelAr} • ${quality.shortLabelAr} • ${fps}fps • $mode"
    }
}

private const val WB_REC_PREFS = "whiteboard_rec_prefs"

fun loadWhiteboardRecordingConfig(context: Context): WhiteboardRecordingConfig {
    val prefs = context.getSharedPreferences(WB_REC_PREFS, Context.MODE_PRIVATE)
    val orient = prefs.getString("orientation", WhiteboardRecOrientation.AUTO.name)
        ?.let { runCatching { WhiteboardRecOrientation.valueOf(it) }.getOrNull() }
        ?: WhiteboardRecOrientation.AUTO
    val qual = prefs.getString("quality", WhiteboardRecQuality.HD_720.name)
        ?.let { runCatching { WhiteboardRecQuality.valueOf(it) }.getOrNull() }
        ?: WhiteboardRecQuality.HD_720
    val fps = prefs.getInt("fps", 24).let { if (it in listOf(15, 24, 30)) it else 24 }
    return WhiteboardRecordingConfig(
        orientation = orient,
        quality = qual,
        fps = fps,
        captureFullStudio = prefs.getBoolean("capture_full_studio", true),
        withAudio = prefs.getBoolean("with_audio", true),
        showSlideBadge = prefs.getBoolean("show_slide_badge", true),
        showTimerBadge = prefs.getBoolean("show_timer_badge", true),
        showBrandTag = prefs.getBoolean("show_brand_tag", false),
    )
}

fun saveWhiteboardRecordingConfig(context: Context, config: WhiteboardRecordingConfig) {
    context.getSharedPreferences(WB_REC_PREFS, Context.MODE_PRIVATE).edit()
        .putString("orientation", config.orientation.name)
        .putString("quality", config.quality.name)
        .putInt("fps", config.fps)
        .putBoolean("capture_full_studio", config.captureFullStudio)
        .putBoolean("with_audio", config.withAudio)
        .putBoolean("show_slide_badge", config.showSlideBadge)
        .putBoolean("show_timer_badge", config.showTimerBadge)
        .putBoolean("show_brand_tag", config.showBrandTag)
        .apply()
}


/**
 * Shared pixel-accurate Android Canvas renderer used BOTH for the live Compose whiteboard
 * and for offscreen hardware H.264 video frames, guaranteeing WYSIWYG recording.
 */
fun renderWhiteboardFrame(
    canvas: Canvas,
    width: Int,
    height: Int,
    snapshot: WhiteboardRenderSnapshot,
    nowMs: Long = System.currentTimeMillis(),
) {
    val w = width.toFloat().coerceAtLeast(1f)
    val h = height.toFloat().coerceAtLeast(1f)
    val minDim = min(w, h)
    val bg = snapshot.slide.background

    // 1. Base background fill
    canvas.drawColor(bg.bgColor)

    // 2. Background pattern (lined / math grid)
    val patternPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = bg.lineColor
        strokeWidth = (minDim * 0.002f).coerceAtLeast(1f)
    }
    when (bg) {
        BoardBackground.LINED -> {
            val step = (h / 20f).coerceAtLeast(24f)
            var y = step
            while (y < h) {
                canvas.drawLine(0f, y, w, y, patternPaint)
                y += step
            }
            // Margin line
            val marginPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(120, 239, 68, 68)
                strokeWidth = (minDim * 0.0025f).coerceAtLeast(1.5f)
            }
            val marginX = w * 0.88f
            canvas.drawLine(marginX, 0f, marginX, h, marginPaint)
        }
        BoardBackground.GRID -> {
            val step = (minDim / 18f).coerceAtLeast(22f)
            var x = step
            while (x < w) {
                canvas.drawLine(x, 0f, x, h, patternPaint)
                x += step
            }
            var y = step
            while (y < h) {
                canvas.drawLine(0f, y, w, y, patternPaint)
                y += step
            }
        }
        else -> Unit
    }

    // 3. Optional imported worksheet background image (aspect-fit centered)
    val bmp = snapshot.backgroundBitmap
    if (bmp != null && !bmp.isRecycled) {
        val imgRatio = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
        val canvasRatio = w / h
        val destRect = if (imgRatio > canvasRatio) {
            val drawH = w / imgRatio
            val top = (h - drawH) / 2f
            RectF(0f, top, w, top + drawH)
        } else {
            val drawW = h * imgRatio
            val left = (w - drawW) / 2f
            RectF(left, 0f, left + drawW, h)
        }
        canvas.drawBitmap(bmp, null, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    // 4. Draw committed elements in an offscreen layer so eraser works cleanly without punching black holes
    val saveCount = canvas.saveLayer(0f, 0f, w, h, null)
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun drawStroke(s: StrokeElement) {
        if (s.points.isEmpty()) return
        val pxWidth = (s.widthRatio * minDim).coerceAtLeast(2f)
        strokePaint.strokeWidth = pxWidth
        when {
            s.isEraser -> {
                strokePaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                strokePaint.color = Color.TRANSPARENT
                strokePaint.alpha = 255
            }
            s.isHighlighter -> {
                strokePaint.xfermode = null
                strokePaint.color = s.color
                strokePaint.alpha = 95
                strokePaint.strokeWidth = pxWidth * 2.8f
            }
            else -> {
                strokePaint.xfermode = null
                strokePaint.color = s.color
                strokePaint.alpha = 255
            }
        }
        val pts = s.points
        if (pts.size == 1) {
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = strokePaint.color
                alpha = strokePaint.alpha
                xfermode = strokePaint.xfermode
            }
            canvas.drawCircle(pts[0].x * w, pts[0].y * h, strokePaint.strokeWidth / 2f, dotPaint)
        } else {
            val path = Path()
            path.moveTo(pts[0].x * w, pts[0].y * h)
            for (i in 1 until pts.size) {
                val prev = pts[i - 1]
                val curr = pts[i]
                val midX = ((prev.x + curr.x) * 0.5f) * w
                val midY = ((prev.y + curr.y) * 0.5f) * h
                path.quadTo(prev.x * w, prev.y * h, midX, midY)
            }
            val last = pts.last()
            path.lineTo(last.x * w, last.y * h)
            canvas.drawPath(path, strokePaint)
        }
        strokePaint.xfermode = null
    }

    fun drawShape(sh: ShapeElement) {
        val sx = sh.start.x * w
        val sy = sh.start.y * h
        val ex = sh.end.x * w
        val ey = sh.end.y * h
        strokePaint.xfermode = null
        strokePaint.color = sh.color
        strokePaint.alpha = 255
        strokePaint.strokeWidth = (sh.widthRatio * minDim).coerceAtLeast(2.5f)
        when (sh.tool) {
            WhiteboardTool.LINE -> canvas.drawLine(sx, sy, ex, ey, strokePaint)
            WhiteboardTool.RECTANGLE -> {
                val r = RectF(min(sx, ex), min(sy, ey), maxOf(sx, ex), maxOf(sy, ey))
                canvas.drawRoundRect(r, 8f, 8f, strokePaint)
            }
            WhiteboardTool.CIRCLE -> {
                val r = RectF(min(sx, ex), min(sy, ey), maxOf(sx, ex), maxOf(sy, ey))
                canvas.drawOval(r, strokePaint)
            }
            WhiteboardTool.ARROW -> {
                canvas.drawLine(sx, sy, ex, ey, strokePaint)
                val angle = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
                val headLen = (minDim * 0.045f).coerceAtLeast(18f)
                val x1 = ex - headLen * cos(angle - Math.PI / 6.0).toFloat()
                val y1 = ey - headLen * sin(angle - Math.PI / 6.0).toFloat()
                val x2 = ex - headLen * cos(angle + Math.PI / 6.0).toFloat()
                val y2 = ey - headLen * sin(angle + Math.PI / 6.0).toFloat()
                canvas.drawLine(ex, ey, x1, y1, strokePaint)
                canvas.drawLine(ex, ey, x2, y2, strokePaint)
            }
            else -> Unit
        }
    }

    fun drawText(t: TextElement) {
        val textPx = (t.textSizeRatio * minDim).coerceAtLeast(24f)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = t.color
            textSize = textPx
            isFakeBoldText = true
        }
        val padH = 18f
        val padV = 12f
        val x = (t.position.x * w).coerceIn(16f, (w - 80f).coerceAtLeast(16f))
        val y = (t.position.y * h).coerceIn(16f, (h - 60f).coerceAtLeast(16f))
        val maxLayoutWidth = (w - x - padH - 12f).toInt().coerceAtLeast(120)

        val rawText = t.text.ifBlank { return }
        val layout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(rawText, 0, rawText.length, textPaint, maxLayoutWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .setLineSpacing(4f, 1.15f)
                .setIncludePad(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            StaticLayout(rawText, textPaint, maxLayoutWidth, Layout.Alignment.ALIGN_NORMAL, 1.15f, 4f, true)
        }

        var widestLine = 0f
        for (i in 0 until layout.lineCount) {
            widestLine = maxOf(widestLine, layout.getLineWidth(i))
        }
        val boxW = (widestLine + padH * 2f).coerceAtMost(w - x - 8f)
        val boxH = layout.height.toFloat() + padV * 2f
        val safeTop = y.coerceAtMost((h - boxH - 8f).coerceAtLeast(8f))

        val bgRect = RectF(x, safeTop, (x + boxW).coerceAtMost(w - 8f), (safeTop + boxH).coerceAtMost(h - 8f))
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (bg.isDark) Color.argb(150, 15, 23, 42) else Color.argb(225, 255, 255, 255)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = if (bg.isDark) Color.argb(90, 255, 255, 255) else Color.argb(55, 15, 23, 42)
        }
        canvas.drawRoundRect(bgRect, 16f, 16f, badgePaint)
        canvas.drawRoundRect(bgRect, 16f, 16f, borderPaint)

        canvas.save()
        canvas.translate(x + padH, safeTop + padV)
        layout.draw(canvas)
        canvas.restore()
    }

    snapshot.slide.elements.forEach { elem ->
        when (elem) {
            is StrokeElement -> drawStroke(elem)
            is ShapeElement -> drawShape(elem)
            is TextElement -> drawText(elem)
        }
    }
    snapshot.activeStroke?.let { drawStroke(it) }
    snapshot.activeShape?.let { drawShape(it) }
    canvas.restoreToCount(saveCount)

    // 5. Fading animated laser pointer trail (drawn on top, not erased)
    val liveLaser = snapshot.laserPoints.filter { nowMs - it.timestampMs < 950L }
    if (liveLaser.isNotEmpty()) {
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.rgb(239, 68, 68)
        }
        liveLaser.forEachIndexed { idx, lp ->
            val ageRatio = 1f - ((nowMs - lp.timestampMs).toFloat() / 950f).coerceIn(0f, 1f)
            val radius = (minDim * 0.012f * ageRatio).coerceAtLeast(3f)
            glowPaint.alpha = (ageRatio * 180f).toInt()
            canvas.drawCircle(lp.point.x * w, lp.point.y * h, radius * 1.9f, glowPaint)
            if (idx == liveLaser.lastIndex) {
                glowPaint.color = Color.WHITE
                glowPaint.alpha = 240
                canvas.drawCircle(lp.point.x * w, lp.point.y * h, radius * 0.9f, glowPaint)
                glowPaint.color = Color.rgb(239, 68, 68)
            }
        }
    }

    // 6. Live glowing eraser cursor ring (only when actively erasing on screen)
    snapshot.eraserCursor?.let { cursor ->
        val cx = cursor.x * w
        val cy = cursor.y * h
        val r = (snapshot.eraserCursorRadiusRatio * minDim).coerceAtLeast(16f)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(46, 56, 189, 248)
        }
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(215, 56, 189, 248)
        }
        val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = Color.argb(180, 255, 255, 255)
        }
        canvas.drawCircle(cx, cy, r, fillPaint)
        canvas.drawCircle(cx, cy, r, ringPaint)
        canvas.drawCircle(cx, cy, r + 2.5f, outerPaint)
    }
}

fun renderStudioCompositeFrame(
    canvas: Canvas,
    width: Int,
    height: Int,
    snapshot: WhiteboardRenderSnapshot,
    captureFullStudio: Boolean,
    elapsedSec: Long,
    slideLabel: String,
    activeToolLabel: String,
    activeColor: Int,
    showSlideBadge: Boolean,
    showTimerBadge: Boolean,
    showBrandTag: Boolean,
    nowMs: Long = System.currentTimeMillis(),
) {
    val w = width.toFloat().coerceAtLeast(1f)
    val h = height.toFloat().coerceAtLeast(1f)
    val minDim = min(w, h)

    if (!captureFullStudio) {
        renderWhiteboardFrame(canvas, width, height, snapshot, nowMs)
        // Optional subtle floating pills on top of the board-only recording
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(175, 15, 23, 42) }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (minDim * 0.032f).coerceAtLeast(18f)
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val pad = (minDim * 0.025f).coerceAtLeast(14f)
        val pillH = (minDim * 0.062f).coerceAtLeast(36f)
        if (showTimerBadge) {
            val mins = elapsedSec / 60L
            val secs = elapsedSec % 60L
            val label = "%02d:%02d".format(mins, secs)
            val pillW = textPaint.measureText(label) + pillH * 1.1f
            val r = RectF(pad, pad, pad + pillW, pad + pillH)
            canvas.drawRoundRect(r, pillH / 2f, pillH / 2f, pillPaint)
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(239, 68, 68) }
            canvas.drawCircle(r.left + pillH * 0.36f, r.centerY(), pillH * 0.14f, dotPaint)
            canvas.drawText(label, r.centerX() + pillH * 0.12f, r.centerY() + textPaint.textSize * 0.35f, textPaint)
        }
        if (showSlideBadge) {
            val pillW = textPaint.measureText(slideLabel) + pillH * 0.9f
            val r = RectF(w - pad - pillW, pad, w - pad, pad + pillH)
            canvas.drawRoundRect(r, pillH / 2f, pillH / 2f, pillPaint)
            canvas.drawText(slideLabel, r.centerX(), r.centerY() + textPaint.textSize * 0.35f, textPaint)
        }
        if (showBrandTag) {
            val tag = "استوديو البكالوريا"
            val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (snapshot.slide.background.isDark) Color.argb(120, 255, 255, 255) else Color.argb(110, 15, 23, 42)
                textSize = (minDim * 0.025f).coerceAtLeast(14f)
                isFakeBoldText = true
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(tag, w - pad, h - pad, tPaint)
        }
        return
    }

    // Full-Studio frame: sleek dark outer chrome + top bar + framed rounded whiteboard + bottom tool dock
    canvas.drawColor(Color.rgb(9, 13, 24))
    val outerPad = (minDim * 0.024f).coerceAtLeast(12f)
    val topBarH = (h * 0.082f).coerceIn(48f, 88f)
    val bottomBarH = (h * 0.095f).coerceIn(54f, 102f)

    val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(17, 24, 39) }
    val barBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = Color.argb(42, 255, 255, 255)
    }

    // Top studio header bar
    val topRect = RectF(outerPad, outerPad, w - outerPad, outerPad + topBarH)
    canvas.drawRoundRect(topRect, topBarH * 0.36f, topBarH * 0.36f, barPaint)
    canvas.drawRoundRect(topRect, topBarH * 0.36f, topBarH * 0.36f, barBorder)

    val headerTextSize = (topBarH * 0.34f).coerceAtLeast(16f)
    val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = headerTextSize
        isFakeBoldText = true
    }

    var leftX = topRect.left + topBarH * 0.32f
    if (showTimerBadge) {
        val recBg = RectF(leftX, topRect.top + topBarH * 0.2f, leftX + topBarH * 2.2f, topRect.bottom - topBarH * 0.2f)
        val recPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(220, 38, 38) }
        canvas.drawRoundRect(recBg, recBg.height() / 2f, recBg.height() / 2f, recPaint)
        val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawCircle(recBg.left + recBg.height() * 0.38f, recBg.centerY(), recBg.height() * 0.14f, dotP)
        val timerStr = "%02d:%02d".format(elapsedSec / 60L, elapsedSec % 60L)
        headerPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(timerStr, recBg.centerX() + recBg.height() * 0.16f, recBg.centerY() + headerTextSize * 0.34f, headerPaint)
        leftX = recBg.right + topBarH * 0.24f
    }

    if (showSlideBadge) {
        val slideBg = RectF(leftX, topRect.top + topBarH * 0.22f, leftX + topBarH * 1.45f, topRect.bottom - topBarH * 0.22f)
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(38, 255, 255, 255) }
        canvas.drawRoundRect(slideBg, slideBg.height() / 2f, slideBg.height() / 2f, subPaint)
        headerPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(slideLabel, slideBg.centerX(), slideBg.centerY() + headerTextSize * 0.34f, headerPaint)
    }

    if (showBrandTag) {
        headerPaint.textAlign = Paint.Align.RIGHT
        headerPaint.color = Color.argb(200, 148, 163, 184)
        canvas.drawText("استوديو البكالوريا", topRect.right - topBarH * 0.36f, topRect.centerY() + headerTextSize * 0.34f, headerPaint)
        headerPaint.color = Color.WHITE
    } else {
        headerPaint.textAlign = Paint.Align.RIGHT
        headerPaint.color = Color.argb(220, 94, 234, 212)
        canvas.drawText(activeToolLabel, topRect.right - topBarH * 0.36f, topRect.centerY() + headerTextSize * 0.34f, headerPaint)
        headerPaint.color = Color.WHITE
    }

    // Framed board canvas area
    val boardTop = topRect.bottom + outerPad * 0.7f
    val boardBottom = h - outerPad - bottomBarH - outerPad * 0.7f
    val boardRect = RectF(outerPad, boardTop, w - outerPad, boardBottom.coerceAtLeast(boardTop + 120f))
    val boardRadius = (minDim * 0.032f).coerceAtLeast(16f)
    val boardClipPath = Path().apply { addRoundRect(boardRect, boardRadius, boardRadius, Path.Direction.CW) }

    canvas.save()
    canvas.clipPath(boardClipPath)
    canvas.translate(boardRect.left, boardRect.top)
    renderWhiteboardFrame(
        canvas = canvas,
        width = boardRect.width().toInt().coerceAtLeast(1),
        height = boardRect.height().toInt().coerceAtLeast(1),
        snapshot = snapshot,
        nowMs = nowMs,
    )
    canvas.restore()

    val boardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.argb(90, 56, 189, 248)
    }
    canvas.drawRoundRect(boardRect, boardRadius, boardRadius, boardBorder)

    // Bottom studio dock bar showing color palette + active tool pill
    val bottomRect = RectF(outerPad, h - outerPad - bottomBarH, w - outerPad, h - outerPad)
    canvas.drawRoundRect(bottomRect, bottomBarH * 0.34f, bottomBarH * 0.34f, barPaint)
    canvas.drawRoundRect(bottomRect, bottomBarH * 0.34f, bottomBarH * 0.34f, barBorder)

    val dotRadius = (bottomBarH * 0.2f).coerceIn(8f, 18f)
    val dotGap = dotRadius * 2.8f
    var cx = bottomRect.left + bottomBarH * 0.45f
    WHITEBOARD_COLORS.take(6).forEach { col ->
        if (cx + dotRadius < bottomRect.right - bottomBarH * 2.2f) {
            val dp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col }
            canvas.drawCircle(cx, bottomRect.centerY(), dotRadius, dp)
            if (col == activeColor) {
                val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 3.5f
                    color = Color.rgb(56, 189, 248)
                }
                canvas.drawCircle(cx, bottomRect.centerY(), dotRadius + 4.5f, ring)
            }
            cx += dotGap
        }
    }

    val toolPillW = (bottomBarH * 2.2f).coerceAtLeast(96f)
    val toolPill = RectF(
        bottomRect.right - bottomBarH * 0.32f - toolPillW,
        bottomRect.top + bottomBarH * 0.2f,
        bottomRect.right - bottomBarH * 0.32f,
        bottomRect.bottom - bottomBarH * 0.2f,
    )
    val toolBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 118, 110) }
    canvas.drawRoundRect(toolPill, toolPill.height() / 2f, toolPill.height() / 2f, toolBg)
    val toolTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = (bottomBarH * 0.31f).coerceAtLeast(15f)
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(activeToolLabel, toolPill.centerX(), toolPill.centerY() + toolTextPaint.textSize * 0.34f, toolTextPaint)
}

fun saveWhiteboardSnapshotPng(
    context: Context,
    snapshot: WhiteboardRenderSnapshot,
    width: Int = 1080,
    height: Int = 1920,
): Result<Uri> = runCatching {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    renderWhiteboardFrame(canvas, width, height, snapshot)

    val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val fileName = "Whiteboard_$timeStamp.png"

    val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/BaccalaureateWhiteboard")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("تعذر إنشاء ملف الصورة في المعرض.")
        resolver.openOutputStream(itemUri)?.use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        } ?: error("تعذر الكتابة إلى ملف الصورة.")
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(itemUri, values, null, null)
        itemUri
    } else {
        @Suppress("DEPRECATION")
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            "BaccalaureateWhiteboard",
        ).apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("image/png"), null)
        Uri.fromFile(file)
    }
    bmp.recycle()
    uri
}
