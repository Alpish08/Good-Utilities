package com.tools.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.tools.app.ui.theme.OneUi
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Corner crop, like the camera's document scan after the fact: four corners (top-left, top-right, bottom-right,
 * bottom-left, in image pixels) are pulled onto a page's or card's edges, and the picture is straightened so that
 * shape becomes a flat rectangle.
 */
object Perspective {
    /** ID-1 cards (driver's licences, bank cards): 85.6 × 54 mm. */
    const val CARD_ASPECT = 85.6f / 54f

    /** The whole picture, inset a little so the handles don't sit on the screen's edge. */
    fun whole(w: Int, h: Int, inset: Float = 0f): List<Offset> {
        val dx = w * inset; val dy = h * inset
        return listOf(Offset(dx, dy), Offset(w - dx, dy), Offset(w - dx, h - dy), Offset(dx, h - dy))
    }

    /**
     * Finds a page or card lying on a different-looking background (a desk, a table): the background colour is
     * taken from the picture's border, everything clearly different from it is the page, and its four corners are
     * the page's most extreme points along the diagonals. Falls back to the whole picture when nothing stands out.
     */
    fun detect(src: Bitmap): List<Offset> {
        val scale = 220f / max(src.width, src.height)
        val w = (src.width * scale).roundToInt().coerceAtLeast(8)
        val h = (src.height * scale).roundToInt().coerceAtLeast(8)
        val small = Bitmap.createScaledBitmap(src, w, h, true)
        val px = IntArray(w * h).also { small.getPixels(it, 0, w, 0, 0, w, h) }
        if (small != src) small.recycle()
        fun r(c: Int) = (c shr 16) and 0xFF
        fun g(c: Int) = (c shr 8) and 0xFF
        fun b(c: Int) = c and 0xFF
        // Background: the median of the border pixels.
        val border = buildList {
            for (x in 0 until w) { add(px[x]); add(px[(h - 1) * w + x]) }
            for (y in 0 until h) { add(px[y * w]); add(px[y * w + w - 1]) }
        }
        fun median(f: (Int) -> Int) = border.map(f).sorted()[border.size / 2]
        val br = median(::r); val bg = median(::g); val bb = median(::b)
        val mask = BooleanArray(w * h) { i ->
            val c = px[i]
            val d = hypot(hypot((r(c) - br).toFloat(), (g(c) - bg).toFloat()), (b(c) - bb).toFloat())
            d > 60f
        }
        // Erode once so specks and noise don't count as corners.
        val solid = BooleanArray(w * h)
        var count = 0
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            if (mask[i] && mask[i - 1] && mask[i + 1] && mask[i - w] && mask[i + w]) { solid[i] = true; count++ }
        }
        val fraction = count / (w * h).toFloat()
        // Nothing stands out from the border (the photo is already just the page): the whole picture, edge to edge.
        if (fraction < 0.08f || fraction > 0.97f) return whole(src.width, src.height)
        var tl = Offset.Zero; var tr = Offset.Zero; var brc = Offset.Zero; var bl = Offset.Zero
        var mTl = Float.MAX_VALUE; var mTr = -Float.MAX_VALUE; var mBr = -Float.MAX_VALUE; var mBl = Float.MAX_VALUE
        for (y in 0 until h) for (x in 0 until w) {
            if (!solid[y * w + x]) continue
            val s = (x + y).toFloat(); val d = (x - y).toFloat()
            val p = Offset(x.toFloat(), y.toFloat())
            if (s < mTl) { mTl = s; tl = p }
            if (s > mBr) { mBr = s; brc = p }
            if (d > mTr) { mTr = d; tr = p }
            if (d < mBl) { mBl = d; bl = p }
        }
        // A page lying on a desk fills its own outline; the text lines of a photo that's already just the page (its
        // border is the paper itself) only cover a fraction of theirs. Then the page is the whole picture.
        val small4 = listOf(tl, tr, brc, bl)
        var inside = 0; var filled = 0
        for (y in 0 until h) for (x in 0 until w) {
            if (!contains(small4, x + 0.5f, y + 0.5f)) continue
            inside++
            if (solid[y * w + x]) filled++
        }
        if (inside == 0 || filled < 0.6f * inside) return whole(src.width, src.height)
        val quad = small4.map { Offset((it.x + 0.5f) / scale, (it.y + 0.5f) / scale) }
        // Too small or degenerate to be the page: start from the whole picture instead.
        if (area(quad) < 0.12f * src.width * src.height) return whole(src.width, src.height)
        return quad.map { Offset(it.x.coerceIn(0f, src.width.toFloat()), it.y.coerceIn(0f, src.height.toFloat())) }
    }

    /** Whether (x, y) is inside the convex quad [q] (corners in order). */
    private fun contains(q: List<Offset>, x: Float, y: Float): Boolean {
        var sign = 0
        for (i in q.indices) {
            val a = q[i]; val b = q[(i + 1) % q.size]
            val cross = (b.x - a.x) * (y - a.y) - (b.y - a.y) * (x - a.x)
            val s = if (cross > 0) 1 else if (cross < 0) -1 else 0
            if (s != 0) { if (sign == 0) sign = s else if (s != sign) return false }
        }
        return true
    }

    fun area(q: List<Offset>): Float {
        var a = 0f
        for (i in q.indices) { val p = q[i]; val n = q[(i + 1) % q.size]; a += p.x * n.y - n.x * p.y }
        return kotlin.math.abs(a) / 2f
    }

    /**
     * Straightens the picture so [corners] become a flat rectangle. Its size follows the corners' own edge lengths,
     * or [aspect] (long side : short side, kept in the corners' orientation) for cards. At most [maxSide] pixels.
     */
    fun warp(src: Bitmap, corners: List<Offset>, aspect: Float? = null, maxSide: Int = 4096): Bitmap {
        val (tl, tr, br, bl) = corners
        fun d(a: Offset, b: Offset) = hypot(a.x - b.x, a.y - b.y)
        var w = max(d(tl, tr), d(bl, br))
        var h = max(d(tl, bl), d(tr, br))
        if (aspect != null) {
            if (w >= h) h = w / aspect else w = h / aspect
        }
        val s = min(1f, maxSide / max(w, h))
        val outW = (w * s).roundToInt().coerceAtLeast(1)
        val outH = (h * s).roundToInt().coerceAtLeast(1)
        val m = Matrix()
        m.setPolyToPoly(
            floatArrayOf(tl.x, tl.y, tr.x, tr.y, br.x, br.y, bl.x, bl.y), 0,
            floatArrayOf(0f, 0f, outW.toFloat(), 0f, outW.toFloat(), outH.toFloat(), 0f, outH.toFloat()), 0, 4,
        )
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    /** Turns the result a quarter turn clockwise by naming a different corner as the top-left. */
    fun rotate(corners: List<Offset>): List<Offset> = listOf(corners[3], corners[0], corners[1], corners[2])
}

/** Which corner is being dragged (-1: none) and the picture's on-screen scale, shared with [CornerMagnifier]. */
class CornerDrag {
    var index by mutableIntStateOf(-1)
    var scale by androidx.compose.runtime.mutableFloatStateOf(1f)
}

/**
 * The corner editor: the picture fitted to the space, everything outside the four corners dimmed, and white dots to
 * drag (the one you're holding turns blue). With [magnifier], a magnifier rides just above your finger while you drag,
 * like One UI's text-selection magnifier; otherwise show [CornerMagnifier] somewhere else (landscape).
 */
@Composable
fun CornerCropEditor(
    image: ImageBitmap,
    corners: SnapshotStateList<Offset>,
    modifier: Modifier = Modifier,
    drag: CornerDrag = remember { CornerDrag() },
    magnifier: Boolean = true,
) {
    val accent = OneUi.colors.accent
    ComposeCanvas(
        modifier.pointerInput(image) {
            val margin = 22.dp.toPx()
            val grab = 44.dp.toPx()
            awaitEachGesture {
                val down = awaitFirstDown()
                val r = fit(image, size.width.toFloat(), size.height.toFloat(), margin)
                val k = r.width / image.width
                fun toScreen(p: Offset) = Offset(r.left + p.x * k, r.top + p.y * k)
                val i = corners.indices.minByOrNull { (toScreen(corners[it]) - down.position).getDistance() } ?: return@awaitEachGesture
                if ((toScreen(corners[i]) - down.position).getDistance() > grab) return@awaitEachGesture
                down.consume()
                drag.index = i
                val start = corners[i]; val origin = down.position
                drag(down.id) { change ->
                    change.consume()
                    val p = start + (change.position - origin) / k
                    corners[i] = Offset(p.x.coerceIn(0f, image.width.toFloat()), p.y.coerceIn(0f, image.height.toFloat()))
                }
                drag.index = -1
            }
        },
    ) {
        val r = fit(image, size.width, size.height, 22.dp.toPx())
        val k = r.width / image.width
        drag.scale = k
        val pts = corners.map { Offset(r.left + it.x * k, r.top + it.y * k) }
        drawPicture(image, r, pts, accent, drag.index)
        val i = drag.index
        if (!magnifier || i < 0) return@ComposeCanvas
        // Just above the corner, clear of the finger. Where that would leave the screen (a corner near the top), it
        // moves beside the corner instead, on the side with more room; it never covers the dot itself.
        val radius = LoupeRadius.toPx()
        val edge = 4.dp.toPx()
        val p = pts[i]
        val above = p.y - 40.dp.toPx() - radius
        val center = if (above - radius >= edge) {
            Offset(p.x.coerceIn(radius + edge, size.width - radius - edge), above)
        } else {
            val side = 36.dp.toPx() + radius
            val x = if (p.x + side + radius <= size.width - edge && (p.x < size.width / 2f || p.x - side - radius < edge)) p.x + side else p.x - side
            Offset(x.coerceIn(radius + edge, size.width - radius - edge), p.y.coerceIn(radius + edge, size.height - radius - edge))
        }
        drawLoupe(image, corners, i, k, center, radius, accent)
    }
}

/** The magnifier on its own (landscape: above Save image). Empty while no corner is being dragged. */
@Composable
fun CornerMagnifier(image: ImageBitmap, corners: SnapshotStateList<Offset>, drag: CornerDrag, modifier: Modifier = Modifier) {
    val accent = OneUi.colors.accent
    ComposeCanvas(modifier) {
        val i = drag.index
        if (i < 0) return@ComposeCanvas
        val radius = min(size.width, size.height) / 2f - 3.dp.toPx()
        drawLoupe(image, corners, i, drag.scale, Offset(size.width / 2f, size.height / 2f), radius, accent)
    }
}

/** How big the magnifier is (radius). */
val LoupeRadius = 52.dp

/**
 * 2.5× around corner [i] (image pixels), in a circle at [center]: the whole picture, square-cornered, with the cut-away
 * part dimmed, the outline, and a blue cross on the corner's exact spot (white vanishes over white pages).
 */
private fun DrawScope.drawLoupe(image: ImageBitmap, corners: List<Offset>, i: Int, k: Float, center: Offset, radius: Float, accent: Color) {
    val zoom = 2.5f * k
    val p = corners[i]
    drawCircle(Color.Black.copy(alpha = 0.35f), radius + 3.dp.toPx(), center)
    clipPath(Path().apply { addOval(Rect(center, radius)) }) {
        drawRect(Color.Black, Offset(center.x - radius, center.y - radius), Size(radius * 2, radius * 2))
        withTransform({ translate(center.x - p.x * zoom, center.y - p.y * zoom); scale(zoom, zoom, Offset.Zero) }) {
            drawPicture(image, Rect(0f, 0f, image.width.toFloat(), image.height.toFloat()), corners, accent, -1, handles = false, line = 2.dp.toPx() / zoom, rounded = false)
        }
        val arm = 10.dp.toPx(); val w = 2.dp.toPx()
        drawLine(accent, center - Offset(arm, 0f), center + Offset(arm, 0f), w)
        drawLine(accent, center - Offset(0f, arm), center + Offset(0f, arm), w)
    }
    drawCircle(Color.White, radius, center, style = Stroke(2.dp.toPx()))
}

private fun DrawScope.drawPicture(image: ImageBitmap, r: Rect, pts: List<Offset>, accent: Color, active: Int, handles: Boolean = true, line: Float = 2.dp.toPx(), rounded: Boolean = true) {
    val quad = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) }; close() }
    // Rounded like the other editors' pictures (square in the magnifier); what will be cut away is dimmed.
    clipPath(if (rounded) roundedImage(r) else Path().apply { addRect(r) }) {
        drawImage(
            image, srcSize = IntSize(image.width, image.height),
            dstOffset = IntOffset(r.left.roundToInt(), r.top.roundToInt()), dstSize = IntSize(r.width.roundToInt(), r.height.roundToInt()),
            filterQuality = FilterQuality.Medium,
        )
        val outside = Path().apply { fillType = PathFillType.EvenOdd; addRect(r); addPath(quad) }
        drawPath(outside, Color.Black.copy(alpha = 0.5f))
    }
    drawPath(quad, Color.White, style = Stroke(line))
    if (!handles) return
    // Plain white dots (a soft shadow keeps them visible on white paper); the one you're dragging turns blue.
    pts.forEachIndexed { i, p ->
        drawCircle(Color.Black.copy(alpha = 0.28f), 10.dp.toPx(), p + Offset(0f, 1.dp.toPx()))
        drawCircle(if (i == active) accent else Color.White, 9.dp.toPx(), p)
    }
}

/** The picture's place on screen, leaving [margin] around it so the handles at its edges stay reachable. */
private fun fit(image: ImageBitmap, w: Float, h: Float, margin: Float): Rect {
    val aw = (w - margin * 2).coerceAtLeast(1f); val ah = (h - margin * 2).coerceAtLeast(1f)
    val s = min(aw / image.width, ah / image.height)
    val dw = image.width * s; val dh = image.height * s
    return Rect(Offset((w - dw) / 2f, (h - dh) / 2f), Size(dw, dh))
}
