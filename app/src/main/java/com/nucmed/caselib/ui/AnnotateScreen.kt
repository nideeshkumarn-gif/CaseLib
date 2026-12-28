package com.nucmed.caselib.ui

import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Slider
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.heightIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.graphicsLayer
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Redo
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nucmed.caselib.LibraryViewModel
import com.nucmed.caselib.data.ImageEntity
import com.nucmed.caselib.data.ImageStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// ---------- Marks: kept as editable layers, in image-pixel coordinates ----------

sealed class Mark {
    abstract val color: Int
}

data class FreeMark(val pts: List<Offset>, override val color: Int) : Mark()
data class ArrowMark(val a: Offset, val b: Offset, override val color: Int) : Mark()
data class CircleMark(val a: Offset, val b: Offset, override val color: Int) : Mark()
data class HideMark(val a: Offset, val b: Offset) : Mark() {
    override val color: Int get() = android.graphics.Color.BLACK
}
/** Text label: may span several lines; [bg] is an optional box colour behind it. */
data class TextMark(
    val p: Offset, val text: String, override val color: Int,
    val scale: Float = 1f, val bg: Int? = null
) : Mark()

/** Image corrections, kept editable: brightness −1…1, contrast 0.5…2, saturation 0…2, invert, quarter turns. */
data class Adjust(
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val invert: Boolean = false,
    val rotation: Int = 0
) {
    val isNeutralColour: Boolean get() = brightness == 0f && contrast == 1f && saturation == 1f && !invert
    val isNeutral: Boolean get() = isNeutralColour && rotation == 0
}

/** 4×5 colour matrix (row-major) for [a]; used on screen and when saving, so both look the same. */
fun colorMatrixFor(a: Adjust): FloatArray {
    val s = a.saturation
    val lr = 0.2126f * (1 - s); val lg = 0.7152f * (1 - s); val lb = 0.0722f * (1 - s)
    val c = a.contrast
    val offset = 128f * (1 - c) + a.brightness * 128f
    val rows = arrayOf(
        floatArrayOf(lr + s, lg, lb), floatArrayOf(lr, lg + s, lb), floatArrayOf(lr, lg, lb + s)
    )
    val m = FloatArray(20)
    for (r in 0..2) {
        val sign = if (a.invert) -1f else 1f
        for (k in 0..2) m[r * 5 + k] = sign * c * rows[r][k]
        m[r * 5 + 4] = if (a.invert) 255f - offset else offset
    }
    m[18] = 1f
    return m
}

/** Quarter-turn clockwise of a point inside a w×h image (the image becomes h×w). */
private fun turn(p: Offset, h: Int) = Offset(h - p.y, p.x)

fun rotatedMark(m: Mark, h: Int): Mark = when (m) {
    is FreeMark -> m.copy(pts = m.pts.map { turn(it, h) })
    is ArrowMark -> m.copy(a = turn(m.a, h), b = turn(m.b, h))
    is CircleMark -> m.copy(a = turn(m.a, h), b = turn(m.b, h))
    is HideMark -> m.copy(a = turn(m.a, h), b = turn(m.b, h))
    is TextMark -> m.copy(p = turn(m.p, h))
}

fun rotateBitmap(b: Bitmap, quarterTurns: Int): Bitmap {
    val q = ((quarterTurns % 4) + 4) % 4
    if (q == 0) return b
    val m = android.graphics.Matrix().apply { postRotate(90f * q) }
    return Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
}

enum class Tool(val label: String, val hint: String) {
    MOVE("Move", "Tap or drag a mark to move it"),
    DRAW("Draw", "Draw freely"),
    ARROW("Arrow", "Drag to point an arrow"),
    CIRCLE("Circle", "Drag to circle a lesion"),
    TEXT("Text", "Tap where the label should go"),
    HIDE("Hide", "Drag a black box over names or IDs"),
    CROP("Crop", "Drag the corners or the frame"),
    ADJUST("Adjust", "Brightness, contrast and colour")
}

/** 12 colours in two rows: bright ones read well on dark scans, deep ones on light/inverted scans. */
private val PALETTE = listOf(
    Color(0xFF7FD6D2), Color(0xFFF7C56B), Color(0xFFF0766B), Color(0xFF7FB2F0), Color(0xFF8BE28B), Color(0xFFFFFFFF),
    Color(0xFFFF3B30), Color(0xFFFF9500), Color(0xFFFFE600), Color(0xFF00C853), Color(0xFFD500F9), Color(0xFF111111)
).map { it.toArgb() }

private fun textSizeFor(imgW: Int) = max(16f, imgW * 0.045f)

private fun span(a: Offset, b: Offset) = Rect(min(a.x, b.x), min(a.y, b.y), max(a.x, b.x), max(a.y, b.y))

/** Area a mark covers, in image pixels. */
fun markBounds(m: Mark, imgW: Int): Rect = when (m) {
    is FreeMark -> Rect(
        m.pts.minOf { it.x }, m.pts.minOf { it.y }, m.pts.maxOf { it.x }, m.pts.maxOf { it.y }
    )
    is ArrowMark -> span(m.a, m.b)
    is CircleMark -> span(m.a, m.b)
    is HideMark -> span(m.a, m.b)
    is TextMark -> {
        val ts = textSizeFor(imgW) * m.scale
        val paint = Paint().apply { textSize = ts; isFakeBoldText = true }
        val lines = m.text.split("\n")
        val w = lines.maxOf { paint.measureText(it) }
        val pad = if (m.bg != null) ts * 0.3f else 0f
        Rect(
            m.p.x - pad, m.p.y - ts * 0.85f - pad,
            m.p.x + w + pad, m.p.y + (lines.size - 1) * ts * 1.2f + ts * 0.25f + pad
        )
    }
}

private fun distToSegment(p: Offset, a: Offset, b: Offset): Float {
    val dx = b.x - a.x; val dy = b.y - a.y
    val len2 = dx * dx + dy * dy
    if (len2 == 0f) return hypot(p.x - a.x, p.y - a.y)
    val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / len2).coerceIn(0f, 1f)
    return hypot(p.x - (a.x + t * dx), p.y - (a.y + t * dy))
}

private fun hits(m: Mark, p: Offset, tol: Float, imgW: Int): Boolean = when (m) {
    is ArrowMark -> distToSegment(p, m.a, m.b) <= tol
    is FreeMark -> m.pts.zipWithNext().any { (a, b) -> distToSegment(p, a, b) <= tol } ||
        (m.pts.size == 1 && hypot(p.x - m.pts[0].x, p.y - m.pts[0].y) <= tol)
    else -> markBounds(m, imgW).inflate(tol).contains(p)
}

/** Resize handles of a mark (image pixels): arrow = both ends, text = one corner, others = four corners. */
private fun handlesOf(m: Mark, imgW: Int): List<Offset> = when (m) {
    is ArrowMark -> listOf(m.a, m.b)
    is TextMark -> listOf(markBounds(m, imgW).bottomRight)
    else -> markBounds(m, imgW).let { listOf(it.topLeft, it.topRight, it.bottomLeft, it.bottomRight) }
}

/** [orig] with handle [handle] dragged by [d]; the opposite corner stays put. */
private fun resized(orig: Mark, handle: Int, d: Offset, imgW: Int): Mark = when (orig) {
    is ArrowMark -> if (handle == 0) orig.copy(a = orig.a + d) else orig.copy(b = orig.b + d)
    is TextMark -> {
        val w = markBounds(orig, imgW).width.coerceAtLeast(1f)
        val nw = (w + d.x).coerceAtLeast(w * 0.2f)
        orig.copy(scale = (orig.scale * nw / w).coerceIn(0.3f, 6f))
    }
    else -> {
        val r = markBounds(orig, imgW)
        val corners = listOf(r.topLeft, r.topRight, r.bottomLeft, r.bottomRight)
        val nr = span(corners[3 - handle], corners[handle] + d)
        when (orig) {
            is CircleMark -> orig.copy(a = nr.topLeft, b = nr.bottomRight)
            is HideMark -> orig.copy(a = nr.topLeft, b = nr.bottomRight)
            is FreeMark -> {
                val sx = if (r.width > 0f) nr.width / r.width else 1f
                val sy = if (r.height > 0f) nr.height / r.height else 1f
                orig.copy(pts = orig.pts.map { Offset(nr.left + (it.x - r.left) * sx, nr.top + (it.y - r.top) * sy) })
            }
            else -> orig
        }
    }
}

private fun moved(m: Mark, d: Offset): Mark = when (m) {
    is FreeMark -> m.copy(pts = m.pts.map { it + d })
    is ArrowMark -> m.copy(a = m.a + d, b = m.b + d)
    is CircleMark -> m.copy(a = m.a + d, b = m.b + d)
    is HideMark -> m.copy(a = m.a + d, b = m.b + d)
    is TextMark -> m.copy(p = m.p + d)
}

/** Layers saved as JSON with coordinates relative to the image (0–1), plus an optional crop. */
object MarkCodec {
    fun encode(marks: List<Mark>, crop: Rect?, w: Int, h: Int, adjust: Adjust = Adjust()): String {
        fun pt(o: Offset) = JSONArray().put((o.x / w).toDouble()).put((o.y / h).toDouble())
        val arr = JSONArray()
        marks.forEach { m ->
            val j = JSONObject().put("c", m.color)
            when (m) {
                is FreeMark -> {
                    val ps = JSONArray()
                    m.pts.forEach { ps.put(pt(it)) }
                    j.put("t", "free").put("p", ps)
                }
                is ArrowMark -> j.put("t", "arrow").put("a", pt(m.a)).put("b", pt(m.b))
                is CircleMark -> j.put("t", "circle").put("a", pt(m.a)).put("b", pt(m.b))
                is HideMark -> j.put("t", "hide").put("a", pt(m.a)).put("b", pt(m.b))
                is TextMark -> {
                    j.put("t", "text").put("a", pt(m.p)).put("s", m.text).put("z", m.scale.toDouble())
                    if (m.bg != null) j.put("bg", m.bg)
                }
            }
            arr.put(j)
        }
        val root = JSONObject().put("v", 1).put("marks", arr)
        if (!adjust.isNeutral) {
            root.put(
                "adj", JSONObject()
                    .put("b", adjust.brightness.toDouble()).put("c", adjust.contrast.toDouble())
                    .put("s", adjust.saturation.toDouble()).put("i", adjust.invert).put("r", adjust.rotation)
            )
        }
        if (crop != null) {
            root.put(
                "crop", JSONArray()
                    .put((crop.left / w).toDouble()).put((crop.top / h).toDouble())
                    .put((crop.right / w).toDouble()).put((crop.bottom / h).toDouble())
            )
        }
        return root.toString()
    }

    fun decode(json: String?, w: Int, h: Int): List<Mark> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONObject(json).getJSONArray("marks")
            fun pt(a: JSONArray) = Offset((a.getDouble(0) * w).toFloat(), (a.getDouble(1) * h).toFloat())
            (0 until arr.length()).mapNotNull { i ->
                val j = arr.getJSONObject(i)
                val c = j.optInt("c", PALETTE[0])
                when (j.getString("t")) {
                    "free" -> {
                        val ps = j.getJSONArray("p")
                        val pts = (0 until ps.length()).map { pt(ps.getJSONArray(it)) }
                        if (pts.isEmpty()) null else FreeMark(pts, c)
                    }
                    "arrow" -> ArrowMark(pt(j.getJSONArray("a")), pt(j.getJSONArray("b")), c)
                    "circle" -> CircleMark(pt(j.getJSONArray("a")), pt(j.getJSONArray("b")), c)
                    "hide" -> HideMark(pt(j.getJSONArray("a")), pt(j.getJSONArray("b")))
                    "text" -> TextMark(
                        pt(j.getJSONArray("a")), j.optString("s"), c, j.optDouble("z", 1.0).toFloat(),
                        if (j.has("bg")) j.getInt("bg") else null
                    )
                    else -> null
                }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun decodeAdjust(json: String?): Adjust {
        if (json.isNullOrBlank()) return Adjust()
        return try {
            val a = JSONObject(json).optJSONObject("adj") ?: return Adjust()
            Adjust(
                a.optDouble("b", 0.0).toFloat(), a.optDouble("c", 1.0).toFloat(),
                a.optDouble("s", 1.0).toFloat(), a.optBoolean("i", false), a.optInt("r", 0)
            )
        } catch (e: Exception) {
            Adjust()
        }
    }

    fun decodeCrop(json: String?, w: Int, h: Int): Rect? {
        if (json.isNullOrBlank()) return null
        return try {
            val a = JSONObject(json).optJSONArray("crop") ?: return null
            Rect(
                (a.getDouble(0) * w).toFloat(), (a.getDouble(1) * h).toFloat(),
                (a.getDouble(2) * w).toFloat(), (a.getDouble(3) * h).toFloat()
            )
        } catch (e: Exception) {
            null
        }
    }
}

/** One renderer for both the live screen and the saved image. */
fun renderMarks(c: android.graphics.Canvas, marks: List<Mark>, imgW: Int) {
    val sw = max(3f, imgW * 0.006f)
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = sw
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = android.graphics.Color.BLACK }
    val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = textSizeFor(imgW)
        isFakeBoldText = true
        setShadowLayer(sw, 0f, 0f, android.graphics.Color.BLACK)
    }
    for (m in marks) {
        when (m) {
            is FreeMark -> {
                stroke.color = m.color
                val path = android.graphics.Path()
                m.pts.firstOrNull()?.let { path.moveTo(it.x, it.y) }
                m.pts.drop(1).forEach { path.lineTo(it.x, it.y) }
                c.drawPath(path, stroke)
            }
            is ArrowMark -> {
                stroke.color = m.color
                c.drawLine(m.a.x, m.a.y, m.b.x, m.b.y, stroke)
                val ang = atan2(m.b.y - m.a.y, m.b.x - m.a.x)
                val len = sw * 5f
                for (d in listOf(-0.5f, 0.5f)) {
                    c.drawLine(m.b.x, m.b.y, m.b.x - len * cos(ang + d), m.b.y - len * sin(ang + d), stroke)
                }
            }
            is CircleMark -> {
                stroke.color = m.color
                c.drawOval(RectF(min(m.a.x, m.b.x), min(m.a.y, m.b.y), max(m.a.x, m.b.x), max(m.a.y, m.b.y)), stroke)
            }
            is HideMark -> {
                c.drawRect(RectF(min(m.a.x, m.b.x), min(m.a.y, m.b.y), max(m.a.x, m.b.x), max(m.a.y, m.b.y)), fill)
            }
            is TextMark -> {
                val ts = textSizeFor(imgW) * m.scale
                text.color = m.color
                text.textSize = ts
                val lines = m.text.split("\n")
                if (m.bg != null) {
                    text.clearShadowLayer()
                    val pad = ts * 0.3f
                    val w = lines.maxOf { text.measureText(it) }
                    box.color = m.bg
                    c.drawRoundRect(
                        RectF(m.p.x - pad, m.p.y - ts * 0.85f - pad, m.p.x + w + pad, m.p.y + (lines.size - 1) * ts * 1.2f + ts * 0.25f + pad),
                        pad, pad, box
                    )
                } else {
                    text.setShadowLayer(sw, 0f, 0f, android.graphics.Color.BLACK)
                }
                lines.forEachIndexed { i, line -> c.drawText(line, m.p.x, m.p.y + i * ts * 1.2f, text) }
            }
        }
    }
}


private val BarText = Color(0xFFC5CCD8)
private val Toolbar = Color(0xFF161C26)
private val Disabled = Color(0xFF4A5363)

private data class Snap(val marks: List<Mark>, val crop: Rect?, val adjust: Adjust)

/** Text being written or edited in the dialog; [index] is the mark being edited, or -1 for a new one. */
private data class TextDraft(val pos: Offset, val index: Int, val text: String, val color: Int, val bg: Int?)

/** Box colours for text labels (null = no box). */
private val TEXT_BOXES: List<Int?> = listOf(
    null, 0xB3000000.toInt(), 0xE6FFFFFF.toInt(), 0xFFFFE600.toInt(), 0xFF0B6E6E.toInt(), 0xFFD32F2F.toInt()
)

private enum class CropDrag { NONE, MOVE, TL, TR, BL, BR, NEW }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnnotateScreen(
    vm: LibraryViewModel,
    imageId: Long,
    onDone: () -> Unit,
    onOpen: (Long) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var image by remember { mutableStateOf<ImageEntity?>(null) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    var siblings by remember { mutableStateOf(listOf<ImageEntity>()) }

    val marks = remember { mutableStateListOf<Mark>() }
    var crop by remember { mutableStateOf<Rect?>(null) }
    val history = remember { mutableStateListOf<Snap>() }
    val future = remember { mutableStateListOf<Snap>() }

    var current by remember { mutableStateOf<Mark?>(null) }
    var selected by remember { mutableIntStateOf(-1) }
    var tool by remember { mutableStateOf(Tool.ARROW) }
    var lastDrawTool by remember { mutableStateOf(Tool.ARROW) }
    var color by remember { mutableIntStateOf(PALETTE[0]) }
    var showPalette by remember { mutableStateOf(false) }
    var textDraft by remember { mutableStateOf<TextDraft?>(null) }
    var lastBox by remember { mutableStateOf<Int?>(null) }
    var adjust by remember { mutableStateOf(Adjust()) }
    var adjusting by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var dirty by remember { mutableStateOf(false) }
    var legacy by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var box by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(imageId) {
        val img = vm.getImage(imageId)
        image = img
        if (img == null) { failed = true; return@LaunchedEffect }
        siblings = vm.imagesFor(img.caseId)
        // Always edit on top of the clean original, so every mark and the crop stay changeable
        val base = img.originalPath ?: img.path
        val savedAdjust = MarkCodec.decodeAdjust(img.annotations)
        val bmp = withContext(Dispatchers.IO) {
            val raw = ImageStore.loadBitmap(base) ?: ImageStore.loadBitmap(img.path)
            raw?.let { rotateBitmap(it, savedAdjust.rotation) } // marks are stored on the turned image
        }
        bitmap = bmp
        if (bmp == null) { failed = true; return@LaunchedEffect }
        adjust = savedAdjust
        marks.clear(); history.clear(); future.clear()
        marks.addAll(MarkCodec.decode(img.annotations, bmp.width, bmp.height))
        crop = MarkCodec.decodeCrop(img.annotations, bmp.width, bmp.height)
        legacy = img.annotations == null && img.originalPath != null
        dirty = legacy
    }

    fun snap() = Snap(marks.toList(), crop, adjust)
    fun restore(s: Snap) {
        // Turn the picture back if the rotation differs; the saved marks already match that rotation
        val turns = ((s.adjust.rotation - adjust.rotation) % 4 + 4) % 4
        if (turns != 0) bitmap?.let { bitmap = rotateBitmap(it, turns) }
        marks.clear(); marks.addAll(s.marks); crop = s.crop; adjust = s.adjust; selected = -1
    }
    /** Call before every change, so it can be undone. */
    fun record() { history.add(snap()); future.clear(); dirty = true }
    fun undo() { if (history.isNotEmpty()) { future.add(snap()); restore(history.removeAt(history.lastIndex)); dirty = true } }
    fun redoLast() { if (future.isNotEmpty()) { history.add(snap()); restore(future.removeAt(future.lastIndex)); dirty = true } }
    // A newly drawn mark stays "current", so a colour picked right after recolours it
    fun commit(m: Mark) { record(); marks.add(m); selected = marks.lastIndex }
    fun clearAll() { if (marks.isNotEmpty()) { record(); marks.clear(); selected = -1 } }
    fun deleteSelected() {
        if (selected in marks.indices) { record(); marks.removeAt(selected); selected = -1 }
    }
    /** Start of a slider drag: remember the state once, so one Undo reverts the whole drag. */
    fun beginAdjust() { if (!adjusting) { record(); adjusting = true } }
    fun rotate() {
        val b = bitmap ?: return
        record()
        val h = b.height
        bitmap = rotateBitmap(b, 1)
        val turned = marks.map { rotatedMark(it, h) }
        marks.clear(); marks.addAll(turned)
        crop = crop?.let { span(turn(it.topLeft, h), turn(it.bottomRight, h)) }
        adjust = adjust.copy(rotation = (adjust.rotation + 1) % 4)
        selected = -1
    }
    fun openTextEditor(index: Int) {
        val m = marks.getOrNull(index) as? TextMark ?: return
        textDraft = TextDraft(m.p, index, m.text, m.color, m.bg)
    }
    fun pickTool(t: Tool) {
        tool = t; showPalette = false
        if (t == Tool.CROP) selected = -1
        if (t != Tool.MOVE && t != Tool.CROP) lastDrawTool = t
    }

    fun save(after: () -> Unit) {
        val img = image ?: return
        val bmp = bitmap ?: return
        if (!dirty) { after(); return }
        if (saving) return
        saving = true
        val snapshot = marks.toList()
        val cropNow = crop
        val adjustNow = adjust
        scope.launch {
            withContext(Dispatchers.IO) {
                val original = img.originalPath ?: img.path
                val oldAnnotated = if (img.originalPath != null && img.path != original) img.path else null
                if (snapshot.isEmpty() && cropNow == null && adjustNow.isNeutral) {
                    vm.updateImageNow(img.copy(path = original, originalPath = null, annotations = null))
                } else {
                    var out = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
                    // Picture with corrections first, then the marks on top (marks keep their true colours)
                    android.graphics.Canvas(out).drawBitmap(bmp, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply {
                        if (!adjustNow.isNeutralColour) colorFilter = android.graphics.ColorMatrixColorFilter(colorMatrixFor(adjustNow))
                    })
                    renderMarks(android.graphics.Canvas(out), snapshot, out.width)
                    if (cropNow != null) {
                        val l = cropNow.left.roundToInt().coerceIn(0, out.width - 1)
                        val t = cropNow.top.roundToInt().coerceIn(0, out.height - 1)
                        val r = cropNow.right.roundToInt().coerceIn(l + 1, out.width)
                        val b = cropNow.bottom.roundToInt().coerceIn(t + 1, out.height)
                        out = Bitmap.createBitmap(out, l, t, r - l, b - t)
                    }
                    val f = ImageStore.newFile(context)
                    FileOutputStream(f).use { out.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                    vm.updateImageNow(
                        img.copy(
                            path = f.path,
                            originalPath = original,
                            annotations = MarkCodec.encode(snapshot, cropNow, bmp.width, bmp.height, adjustNow)
                        )
                    )
                }
                oldAnnotated?.let { File(it).delete() }
            }
            saving = false
            dirty = false
            after()
        }
    }

    BackHandler(enabled = dirty) { confirmDiscard = true }

    val pos = siblings.indexOfFirst { it.id == imageId }

    Column(Modifier.fillMaxSize().background(Dark).systemBarsPadding()) {
        // ---------- Top bar ----------
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { if (dirty) confirmDiscard = true else onDone() }) {
                Icon(Icons.Outlined.Close, "Close", tint = Color.White)
            }
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    image?.studyLabel ?: "",
                    color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                val sub = listOfNotNull(
                    image?.let { fmtDate(it.studyDate) },
                    if (siblings.size > 1 && pos >= 0) "${pos + 1} of ${siblings.size}" else null
                ).joinToString("  ·  ")
                Text(sub, color = BarText, fontSize = 14.sp, maxLines = 1)
            }
            IconButton(onClick = { undo() }, enabled = history.isNotEmpty()) {
                Icon(Icons.Outlined.Undo, "Undo", tint = if (history.isNotEmpty()) Color.White else Disabled)
            }
            IconButton(onClick = { redoLast() }, enabled = future.isNotEmpty()) {
                Icon(Icons.Outlined.Redo, "Redo", tint = if (future.isNotEmpty()) Color.White else Disabled)
            }
            Button(
                onClick = { save(onDone) },
                enabled = !saving && bitmap != null,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ToolTeal),
                modifier = Modifier.padding(start = 4.dp, end = 6.dp).heightIn(min = 40.dp)
            ) { Text(if (saving) "Saving…" else "Done", fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
        }

        // ---------- Image ----------
        Box(
            Modifier.weight(1f).fillMaxWidth().onSizeChanged { box = it },
            contentAlignment = Alignment.Center
        ) {
            val bmp = bitmap
            if (bmp == null) {
                if (failed) Text("Could not open image", color = Color.White)
                else CircularProgressIndicator(color = ToolTealSoft)
            } else if (box.width > 0 && box.height > 0) {
                val full = Rect(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat())
                // While cropping we show the whole image; otherwise only the cropped part
                val view = if (tool == Tool.CROP) full else (crop ?: full)
                val s = min(box.width / view.width, box.height / view.height)
                val dx = (box.width - view.width * s) / 2f
                val dy = (box.height - view.height * s) / 2f
                val ox = dx - view.left * s
                val oy = dy - view.top * s
                fun toImg(p: Offset) = Offset((p.x - ox) / s, (p.y - oy) / s)
                fun toScreen(r: Rect) = Rect(r.left * s + ox, r.top * s + oy, r.right * s + ox, r.bottom * s + oy)
                val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
                val colorFilter = remember(adjust) {
                    if (adjust.isNeutralColour) null
                    else androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                        androidx.compose.ui.graphics.ColorMatrix(colorMatrixFor(adjust))
                    )
                }
                val tolImg = with(density) { 22.dp.toPx() } / s
                val handleImg = with(density) { 36.dp.toPx() } / s

                Canvas(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(tool, s, ox, oy) {
                            if (tool == Tool.TEXT) {
                                detectTapGestures { p ->
                                    val ip = toImg(p)
                                    // Tapping an existing label edits it; anywhere else starts a new one
                                    val hit = marks.indices.lastOrNull { marks[it] is TextMark && hits(marks[it], ip, tolImg, bmp.width) }
                                    if (hit != null) openTextEditor(hit)
                                    else textDraft = TextDraft(ip, -1, "", color, lastBox)
                                }
                            } else if (tool == Tool.MOVE) {
                                detectTapGestures { p ->
                                    val ip = toImg(p)
                                    selected = marks.indices.lastOrNull { hits(marks[it], ip, tolImg, bmp.width) } ?: -1
                                }
                            }
                        }
                        .pointerInput(tool, color, s, ox, oy) {
                            when (tool) {
                                Tool.TEXT, Tool.ADJUST -> Unit
                                Tool.MOVE -> {
                                    var idx = -1
                                    var handle = -1
                                    var orig: Mark? = null
                                    var acc = Offset.Zero
                                    var started = false
                                    detectDragGestures(
                                        onDragStart = { p ->
                                            val ip = toImg(p)
                                            // A handle of the selected mark resizes it; anywhere on a mark moves it
                                            handle = if (selected in marks.indices) {
                                                handlesOf(marks[selected], bmp.width).indexOfFirst {
                                                    hypot(ip.x - it.x, ip.y - it.y) <= handleImg
                                                }
                                            } else -1
                                            idx = if (handle >= 0) selected
                                            else marks.indices.lastOrNull { hits(marks[it], ip, tolImg, bmp.width) } ?: -1
                                            selected = idx
                                            orig = if (idx >= 0) marks[idx] else null
                                            acc = Offset.Zero
                                            started = false
                                        },
                                        onDragEnd = {},
                                        onDragCancel = {},
                                        onDrag = { change, delta ->
                                            val o = orig
                                            if (o != null && idx in marks.indices) {
                                                change.consume()
                                                if (!started) { record(); started = true }
                                                acc += delta / s
                                                marks[idx] = if (handle >= 0) resized(o, handle, acc, bmp.width) else moved(o, acc)
                                            }
                                        }
                                    )
                                }
                                Tool.CROP -> {
                                    var mode = CropDrag.NONE
                                    var startRect = full
                                    var anchor = Offset.Zero
                                    var acc = Offset.Zero
                                    var started = false
                                    val minW = full.width * 0.08f
                                    val minH = full.height * 0.08f
                                    detectDragGestures(
                                        onDragStart = { p ->
                                            val ip = toImg(p)
                                            val r = crop ?: full
                                            startRect = r
                                            anchor = ip
                                            acc = Offset.Zero
                                            started = false
                                            fun near(c: Offset) = hypot(ip.x - c.x, ip.y - c.y) <= handleImg
                                            mode = when {
                                                near(r.topLeft) -> CropDrag.TL
                                                near(r.topRight) -> CropDrag.TR
                                                near(r.bottomLeft) -> CropDrag.BL
                                                near(r.bottomRight) -> CropDrag.BR
                                                r.contains(ip) -> CropDrag.MOVE
                                                else -> CropDrag.NEW
                                            }
                                        },
                                        onDragEnd = {},
                                        onDragCancel = {},
                                        onDrag = { change, delta ->
                                            change.consume()
                                            if (!started) { record(); started = true }
                                            acc += delta / s
                                            val r = startRect
                                            val ax = acc.x; val ay = acc.y
                                            val next = when (mode) {
                                                CropDrag.MOVE -> {
                                                    val mx = ax.coerceIn(-r.left, full.right - r.right)
                                                    val my = ay.coerceIn(-r.top, full.bottom - r.bottom)
                                                    r.translate(mx, my)
                                                }
                                                CropDrag.TL -> Rect(
                                                    (r.left + ax).coerceIn(0f, r.right - minW),
                                                    (r.top + ay).coerceIn(0f, r.bottom - minH), r.right, r.bottom
                                                )
                                                CropDrag.TR -> Rect(
                                                    r.left, (r.top + ay).coerceIn(0f, r.bottom - minH),
                                                    (r.right + ax).coerceIn(r.left + minW, full.right), r.bottom
                                                )
                                                CropDrag.BL -> Rect(
                                                    (r.left + ax).coerceIn(0f, r.right - minW), r.top,
                                                    r.right, (r.bottom + ay).coerceIn(r.top + minH, full.bottom)
                                                )
                                                CropDrag.BR -> Rect(
                                                    r.left, r.top,
                                                    (r.right + ax).coerceIn(r.left + minW, full.right),
                                                    (r.bottom + ay).coerceIn(r.top + minH, full.bottom)
                                                )
                                                CropDrag.NEW -> {
                                                    val b = Offset(
                                                        (anchor.x + ax).coerceIn(0f, full.right),
                                                        (anchor.y + ay).coerceIn(0f, full.bottom)
                                                    )
                                                    val n = span(anchor, b)
                                                    if (n.width >= minW && n.height >= minH) n else crop
                                                }
                                                CropDrag.NONE -> crop
                                            }
                                            crop = next
                                        }
                                    )
                                }
                                else -> {
                                    detectDragGestures(
                                        onDragStart = { p ->
                                            showPalette = false
                                            val a = toImg(p)
                                            current = when (tool) {
                                                Tool.DRAW -> FreeMark(listOf(a), color)
                                                Tool.ARROW -> ArrowMark(a, a, color)
                                                Tool.CIRCLE -> CircleMark(a, a, color)
                                                else -> HideMark(a, a)
                                            }
                                        },
                                        onDragEnd = {
                                            current?.let { commit(it) }
                                            current = null
                                        },
                                        onDragCancel = { current = null },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val b = toImg(change.position)
                                            current = when (val m = current) {
                                                is FreeMark -> m.copy(pts = m.pts + b)
                                                is ArrowMark -> m.copy(b = b)
                                                is CircleMark -> m.copy(b = b)
                                                is HideMark -> m.copy(b = b)
                                                else -> m
                                            }
                                        }
                                    )
                                }
                            }
                        }
                ) {
                    val dstW = view.width * s
                    val dstH = view.height * s
                    drawImage(
                        imageBitmap,
                        srcOffset = IntOffset(view.left.roundToInt(), view.top.roundToInt()),
                        srcSize = IntSize(view.width.roundToInt(), view.height.roundToInt()),
                        dstOffset = IntOffset(dx.roundToInt(), dy.roundToInt()),
                        dstSize = IntSize(dstW.roundToInt(), dstH.roundToInt()),
                        colorFilter = colorFilter
                    )
                    val all = marks.toList() + listOfNotNull(current)
                    drawIntoCanvas { canvas ->
                        val nc = canvas.nativeCanvas
                        nc.save()
                        nc.clipRect(dx, dy, dx + dstW, dy + dstH)
                        nc.translate(ox, oy)
                        nc.scale(s, s)
                        renderMarks(nc, all, bmp.width)
                        nc.restore()
                    }
                    // Selected mark (Move tool)
                    if (tool == Tool.MOVE && selected in marks.indices) {
                        val m = marks[selected]
                        if (m !is ArrowMark) {
                            val r = toScreen(markBounds(m, bmp.width)).inflate(6.dp.toPx())
                            drawRect(
                                ToolTealSoft, topLeft = r.topLeft, size = r.size,
                                style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
                            )
                        }
                        handlesOf(m, bmp.width).forEach { h ->
                            val c = Offset(h.x * s + ox, h.y * s + oy)
                            drawCircle(Color.Black.copy(alpha = 0.35f), radius = 11.dp.toPx(), center = c)
                            drawCircle(Color.White, radius = 9.dp.toPx(), center = c)
                            drawCircle(ToolTeal, radius = 5.dp.toPx(), center = c)
                        }
                    }
                    // Crop frame
                    if (tool == Tool.CROP) {
                        val r = toScreen(crop ?: full)
                        val shade = Color.Black.copy(alpha = 0.55f)
                        val iL = dx; val iT = dy; val iR = dx + dstW; val iB = dy + dstH
                        drawRect(shade, Offset(iL, iT), Size(iR - iL, r.top - iT))
                        drawRect(shade, Offset(iL, r.bottom), Size(iR - iL, iB - r.bottom))
                        drawRect(shade, Offset(iL, r.top), Size(r.left - iL, r.height))
                        drawRect(shade, Offset(r.right, r.top), Size(iR - r.right, r.height))
                        val thin = Color.White.copy(alpha = 0.35f)
                        for (k in 1..2) {
                            val x = r.left + r.width * k / 3f
                            val y = r.top + r.height * k / 3f
                            drawLine(thin, Offset(x, r.top), Offset(x, r.bottom), 1.dp.toPx())
                            drawLine(thin, Offset(r.left, y), Offset(r.right, y), 1.dp.toPx())
                        }
                        drawRect(Color.White, r.topLeft, r.size, style = Stroke(2.dp.toPx()))
                        listOf(r.topLeft, r.topRight, r.bottomLeft, r.bottomRight).forEach { c ->
                            drawCircle(Color.White, radius = 9.dp.toPx(), center = c)
                            drawCircle(ToolTeal, radius = 5.dp.toPx(), center = c)
                        }
                    }
                }
            }

            // Previous / next image
            if (pos > 0) {
                SideButton(Icons.Outlined.ChevronLeft, "Previous image", Modifier.align(Alignment.CenterStart)) {
                    if (!saving) save { onOpen(siblings[pos - 1].id) }
                }
            }
            if (pos >= 0 && pos < siblings.lastIndex) {
                SideButton(Icons.Outlined.ChevronRight, "Next image", Modifier.align(Alignment.CenterEnd)) {
                    if (!saving) save { onOpen(siblings[pos + 1].id) }
                }
            }
            if (legacy) {
                Text(
                    "Older annotations were cleared so you can edit freely. Tap Done to keep it this way.",
                    color = Color.White, fontSize = 14.sp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(12.dp)
                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // ---------- Bottom controls ----------
        Column(
            Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedVisibility(
                visible = showPalette,
                enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(200))
            ) {
                Column(
                    Modifier
                        .background(Toolbar, RoundedCornerShape(22.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PALETTE.chunked(6).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            row.forEach { argb ->
                                val chosen = argb == color
                                Box(
                                    Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(
                                            if (chosen) 3.dp else 1.dp,
                                            if (chosen) Color.White else Color.White.copy(alpha = 0.25f),
                                            CircleShape
                                        )
                                        .clickable {
                                            color = argb
                                            showPalette = false
                                            // Recolour the selected mark too
                                            if (selected in marks.indices) {
                                                val m = marks[selected]
                                                if (m !is HideMark && m.color != argb) {
                                                    record()
                                                    marks[selected] = when (m) {
                                                        is FreeMark -> m.copy(color = argb)
                                                        is ArrowMark -> m.copy(color = argb)
                                                        is CircleMark -> m.copy(color = argb)
                                                        is TextMark -> m.copy(color = argb)
                                                        is HideMark -> m
                                                    }
                                                }
                                            }
                                        }
                                )
                            }
                        }
                    }
                }
            }

            // Corrections panel (Adjust tool)
            AnimatedVisibility(
                visible = tool == Tool.ADJUST,
                enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(200))
            ) {
                Column(
                    Modifier
                        .padding(horizontal = 14.dp)
                        .fillMaxWidth()
                        .background(Toolbar, RoundedCornerShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    AdjustSlider("Brightness", adjust.brightness, -1f..1f, { "%+d".format((it * 100).roundToInt()) },
                        onChange = { beginAdjust(); adjust = adjust.copy(brightness = it) }, onDone = { adjusting = false })
                    AdjustSlider("Contrast", adjust.contrast, 0.5f..2f, { "%d%%".format((it * 100).roundToInt()) },
                        onChange = { beginAdjust(); adjust = adjust.copy(contrast = it) }, onDone = { adjusting = false })
                    AdjustSlider("Saturation", adjust.saturation, 0f..2f, { "%d%%".format((it * 100).roundToInt()) },
                        onChange = { beginAdjust(); adjust = adjust.copy(saturation = it) }, onDone = { adjusting = false })
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        AdjustChip("Invert", adjust.invert) { record(); adjust = adjust.copy(invert = !adjust.invert) }
                        AdjustChip("Grayscale", adjust.saturation == 0f) {
                            record(); adjust = adjust.copy(saturation = if (adjust.saturation == 0f) 1f else 0f)
                        }
                        AdjustChip("Rotate ⟳", false) { rotate() }
                    }
                }
            }

            // One short line: what to do now, plus the actions that make sense for this tool
            FlowRow(
                horizontalArrangement = Arrangement.Center,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            ) {
                val hint = when {
                    tool == Tool.MOVE && selected in marks.indices -> "Drag to move · drag a ● to resize"
                    else -> tool.hint
                }
                AnimatedContent(
                    targetState = hint,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
                    label = "hint"
                ) { h -> Text(h, color = BarText, fontSize = 14.sp) }
                val actions = mutableListOf<Pair<String, () -> Unit>>()
                when (tool) {
                    Tool.MOVE -> if (selected in marks.indices) {
                        if (marks[selected] is TextMark) actions += "Edit text" to { openTextEditor(selected) }
                        actions += "Delete" to { deleteSelected() }
                    }
                    Tool.ADJUST -> if (!adjust.isNeutralColour) actions += "Reset" to {
                        record(); adjust = adjust.copy(brightness = 0f, contrast = 1f, saturation = 1f, invert = false)
                    }
                    Tool.CROP -> {
                        if (crop != null) actions += "Reset" to { record(); crop = null }
                        actions += "Apply" to { pickTool(lastDrawTool) }
                    }
                    else -> if (marks.isNotEmpty()) actions += "Clear all" to { clearAll() }
                }
                actions.forEach { (label, action) ->
                    Text("   ·   ", color = Disabled, fontSize = 14.sp)
                    Text(
                        label, color = if (label == "Apply" || label == "Edit text") ToolTealSoft else Amber,
                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { action() }
                    )
                }
            }

            Surface(shape = RoundedCornerShape(30.dp), color = Toolbar, modifier = Modifier.padding(horizontal = 12.dp)) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Tool.entries.forEach { t ->
                        if (t == Tool.CROP) Divider()
                        ToolButton(
                            icon = when (t) {
                                Tool.MOVE -> Icons.Outlined.OpenWith
                                Tool.DRAW -> Icons.Outlined.Edit
                                Tool.ARROW -> Icons.Outlined.NorthEast
                                Tool.CIRCLE -> Icons.Outlined.Circle
                                Tool.TEXT -> Icons.Outlined.TextFields
                                Tool.HIDE -> Icons.Outlined.CropSquare
                                Tool.CROP -> Icons.Outlined.Crop
                                Tool.ADJUST -> Icons.Outlined.Tune
                            },
                            label = t.label,
                            selected = t == tool
                        ) { pickTool(t) }
                    }
                    Divider()
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable { showPalette = !showPalette },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier
                                .size(22.dp)
                                .background(Color(color), CircleShape)
                                .border(2.dp, Color.White, CircleShape)
                        )
                    }
                }
            }
        }
    }

    textDraft?.let { draft ->
        TextEditorDialog(
            draft = draft,
            onDismiss = { textDraft = null },
            onConfirm = { text, textColor, bg ->
                textDraft = null
                lastBox = bg
                val clean = text.trimEnd()
                if (draft.index >= 0) {
                    val old = marks.getOrNull(draft.index) as? TextMark
                    if (old != null) {
                        record()
                        if (clean.isBlank()) { marks.removeAt(draft.index); selected = -1 }
                        else marks[draft.index] = old.copy(text = clean, color = textColor, bg = bg)
                    }
                } else if (clean.isNotBlank()) {
                    commit(TextMark(draft.pos, clean, textColor, 1f, bg))
                }
            }
        )
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Save changes?") },
            text = { Text("You have unsaved changes on this image.") },
            confirmButton = {
                TextButton(onClick = { confirmDiscard = false; save(onDone) }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false; onDone() }) { Text("Discard") }
            }
        )
    }
}

@Composable
private fun Divider() {
    Box(
        Modifier
            .padding(horizontal = 5.dp)
            .width(1.dp)
            .height(22.dp)
            .background(Color.White.copy(alpha = 0.12f))
    )
}

@Composable
private fun ToolButton(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) ToolTealSoft.copy(alpha = 0.18f) else Color.Transparent, tween(220), label = "toolBg")
    val tint by animateColorAsState(if (selected) ToolTealSoft else BarText, tween(220), label = "toolTint")
    val scale by animateFloatAsState(if (selected) 1.06f else 1f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "toolScale")
    // Icon with its name underneath, so every tool is clear at a glance
    Column(
        Modifier
            .widthIn(min = 60.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, color = tint, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun SideButton(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .padding(10.dp)
            .size(42.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun AdjustSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    format: (Float) -> String,
    onChange: (Float) -> Unit,
    onDone: () -> Unit
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(format(value), color = BarText, fontSize = 14.sp)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onDone,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = ToolTealSoft,
                inactiveTrackColor = Color.White.copy(alpha = 0.18f)
            )
        )
    }
}

@Composable
private fun AdjustChip(label: String, on: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (on) ToolTealSoft.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f), tween(200), label = "chip")
    Box(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, color = if (on) ToolTealSoft else Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Write or edit a label: several lines, text colour and an optional box behind it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextEditorDialog(
    draft: TextDraft,
    onDismiss: () -> Unit,
    onConfirm: (text: String, color: Int, bg: Int?) -> Unit
) {
    var value by remember(draft) { mutableStateOf(draft.text) }
    var textColor by remember(draft) { mutableIntStateOf(draft.color) }
    var bg by remember(draft) { mutableStateOf(draft.bg) }
    val editing = draft.index >= 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing) "Edit label" else "Add label") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = value, onValueChange = { value = it },
                    minLines = 3, maxLines = 6,
                    placeholder = { Text("e.g. SUVmax 6.1\nLeft adrenal") },
                    supportingText = { Text("Press Enter for a new line") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Text colour", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PALETTE.forEach { argb ->
                        val chosen = argb == textColor
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(if (chosen) 3.dp else 1.dp, if (chosen) ToolTeal else Color.Gray.copy(alpha = 0.4f), CircleShape)
                                .clickable { textColor = argb }
                        )
                    }
                }
                Text("Box behind text", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TEXT_BOXES.forEach { box ->
                        val chosen = box == bg
                        Box(
                            Modifier
                                .size(width = 44.dp, height = 30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (box == null) Color.Transparent else Color(box))
                                .border(if (chosen) 3.dp else 1.dp, if (chosen) ToolTeal else Color.Gray.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .clickable {
                                    bg = box
                                    // Keep the text readable on light boxes
                                    val light = box != null && Color(box).luminance() > 0.6f
                                    if (light && Color(textColor).luminance() > 0.6f) textColor = android.graphics.Color.BLACK
                                    if (box != null && !light && Color(textColor).luminance() < 0.2f) textColor = android.graphics.Color.WHITE
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (box == null) Text("None", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value, textColor, bg) }) { Text(if (editing) "Save" else "Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
