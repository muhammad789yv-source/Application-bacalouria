package com.example.utils

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import kotlin.math.hypot

/**
 * Interactive drawing/navigation modes inside the in-app PDF reader.
 */
enum class PdfTool(val labelAr: String) {
    PAN("تحريك"),
    PEN("قلم"),
    HIGHLIGHTER("تلوين"),
    ERASER("ممحاة"),
    RECT("مستطيل"),
    CIRCLE("دايرة"),
    ARROW("سهم"),
    LINE("خط"),
}

/**
 * Point normalized in `[0f..1f]` relative to the rendered PDF page bounds so strokes align cleanly
 * across screen sizes, orientations, and zoom levels.
 */
data class PdfPoint(val x: Float, val y: Float)

data class PdfStroke(
    val tool: PdfTool,
    val colorArgb: Int,
    /** Stroke thickness as a fraction of the rendered page width so lines scale consistently. */
    val widthRatio: Float,
    val points: List<PdfPoint>,
)

data class FittedPageBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

/**
 * Computes the exact on-screen rectangle where a bitmap of size [bitmapW] x [bitmapH] renders
 * with ContentScale.Fit inside a container of [containerW] x [containerH].
 */
fun computeFittedPageBounds(
    containerW: Float,
    containerH: Float,
    bitmapW: Int,
    bitmapH: Int,
): FittedPageBounds {
    if (containerW <= 0f || containerH <= 0f || bitmapW <= 0 || bitmapH <= 0) {
        return FittedPageBounds(0f, 0f, containerW.coerceAtLeast(1f), containerH.coerceAtLeast(1f))
    }
    val bmpAspect = bitmapW.toFloat() / bitmapH.toFloat()
    val boxAspect = containerW / containerH
    return if (bmpAspect > boxAspect) {
        val w = containerW
        val h = w / bmpAspect
        FittedPageBounds(0f, (containerH - h) / 2f, w, h)
    } else {
        val h = containerH
        val w = h * bmpAspect
        FittedPageBounds((containerW - w) / 2f, 0f, w, h)
    }
}

/**
 * Returns true if normalized point ([nx], [ny]) comes within [hitRadius] of any segment in [stroke].
 */
fun strokeContainsNormalizedPoint(
    stroke: PdfStroke,
    nx: Float,
    ny: Float,
    hitRadius: Float = 0.032f,
): Boolean {
    val pts = stroke.points
    if (pts.isEmpty()) return false
    if (pts.size == 1) {
        return hypot(nx - pts[0].x, ny - pts[0].y) <= hitRadius
    }
    val r = hitRadius + (stroke.widthRatio * 0.5f)
    for (i in 0 until pts.size - 1) {
        val a = pts[i]
        val b = pts[i + 1]
        val dx = b.x - a.x
        val dy = b.y - a.y
        val lenSq = dx * dx + dy * dy
        val dist = if (lenSq <= 0.000001f) {
            hypot(nx - a.x, ny - a.y)
        } else {
            val t = (((nx - a.x) * dx + (ny - a.y) * dy) / lenSq).coerceIn(0f, 1f)
            val projX = a.x + t * dx
            val projY = a.y + t * dy
            hypot(nx - projX, ny - projY)
        }
        if (dist <= r) return true
    }
    return false
}

/**
 * Lightweight local JSON persistence for per-page PDF pen & highlighter strokes.
 * Stored under app-private `filesDir/pdf_annotations/` so annotations survive closing/reopening.
 */
object PdfAnnotationStore {

    fun documentKey(uri: Uri, title: String): String {
        val seed = "${uri.lastPathSegment.orEmpty()}|${title.trim()}|${uri.scheme.orEmpty()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun pageFile(context: Context, docKey: String, pageIndex: Int): File {
        val dir = File(context.filesDir, "pdf_annotations").apply { mkdirs() }
        val safeKey = docKey.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32)
        return File(dir, "${safeKey}_p${pageIndex.coerceAtLeast(0)}.json")
    }

    suspend fun loadPageStrokes(
        context: Context,
        docKey: String,
        pageIndex: Int,
    ): List<PdfStroke> = withContext(Dispatchers.IO) {
        runCatching {
            val file = pageFile(context, docKey, pageIndex)
            if (!file.exists() || file.length() <= 0L) return@withContext emptyList()
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val toolName = obj.optString("tool", PdfTool.PEN.name)
                    val tool = runCatching { PdfTool.valueOf(toolName) }.getOrDefault(PdfTool.PEN)
                    if (tool == PdfTool.PAN || tool == PdfTool.ERASER) continue
                    val colorArgb = obj.optInt("color", android.graphics.Color.RED)
                    val widthRatio = obj.optDouble("widthRatio", 0.006).toFloat().coerceIn(0.001f, 0.12f)
                    val ptsArr = obj.optJSONArray("points") ?: continue
                    val points = buildList {
                        for (j in 0 until ptsArr.length()) {
                            val pair = ptsArr.optJSONArray(j) ?: continue
                            if (pair.length() < 2) continue
                            add(PdfPoint(pair.optDouble(0).toFloat(), pair.optDouble(1).toFloat()))
                        }
                    }
                    if (points.isNotEmpty()) {
                        add(PdfStroke(tool = tool, colorArgb = colorArgb, widthRatio = widthRatio, points = points))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun savePageStrokes(
        context: Context,
        docKey: String,
        pageIndex: Int,
        strokes: List<PdfStroke>,
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val file = pageFile(context, docKey, pageIndex)
            if (strokes.isEmpty()) {
                if (file.exists()) file.delete()
                return@withContext
            }
            val arr = JSONArray()
            strokes.forEach { stroke ->
                val ptsArr = JSONArray()
                stroke.points.forEach { p ->
                    ptsArr.put(JSONArray().put(p.x.toDouble()).put(p.y.toDouble()))
                }
                arr.put(
                    JSONObject()
                        .put("tool", stroke.tool.name)
                        .put("color", stroke.colorArgb)
                        .put("widthRatio", stroke.widthRatio.toDouble())
                        .put("points", ptsArr),
                )
            }
            file.writeText(arr.toString(), Charsets.UTF_8)
        }
    }

    fun annotatedPageIndices(context: Context, docKey: String): Set<Int> {
        val dir = File(context.filesDir, "pdf_annotations")
        if (!dir.exists()) return emptySet()
        val prefix = "${docKey.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32)}_p"
        return dir.listFiles().orEmpty()
            .mapNotNull { file ->
                if (file.isFile && file.name.startsWith(prefix) && file.name.endsWith(".json") && file.length() > 2L) {
                    file.name.removePrefix(prefix).removeSuffix(".json").toIntOrNull()
                } else {
                    null
                }
            }
            .toSet()
    }
}
