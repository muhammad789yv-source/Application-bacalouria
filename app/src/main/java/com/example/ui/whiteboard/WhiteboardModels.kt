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
    val backgroundImagePath: String? = null,
)

/** Thread-safe snapshot pushed from Compose UI to the background MP4 encoder thread. */
data class WhiteboardRenderSnapshot(
    val slide: WhiteboardSlide,
    val activeStroke: StrokeElement?,
    val activeShape: ShapeElement?,
    val laserPoints: List<LaserPoint>,
    val backgroundBitmap: Bitmap?,
)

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
}

fun saveWhiteboardSnapshotPng(context: Context, snapshot: WhiteboardRenderSnapshot): Result<Uri> = runCatching {
    val bmp = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    renderWhiteboardFrame(canvas, 1080, 1920, snapshot)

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
