package com.tools.app.pdf

import com.tools.app.ui.cardRim
import com.tools.app.ui.textBox

import androidx.compose.foundation.layout.heightIn

import androidx.compose.ui.focus.focusRequester

import com.tools.app.R
import com.tools.app.ui.t
import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tools.app.ui.CardMargin
import com.tools.app.ui.OneUiDialog
import com.tools.app.ui.OneUiIcons
import com.tools.app.ui.PillButton
import com.tools.app.ui.SegmentedControl
import com.tools.app.ui.ToolPage
import com.tools.app.ui.ToolbarIcon
import com.tools.app.ui.theme.OneUi

/** Plenty of colours: neutrals, then the rainbow, then earthy tones. */
private val PenColors = listOf(
    0xFF111111, 0xFF5F6368, 0xFFB0B3B8, 0xFFFFFFFF,
    0xFFE5392F, 0xFFF06292, 0xFFF08C1A, 0xFFFFC21A,
    0xFFFFEB3B, 0xFF8BC34A, 0xFF2E9E4F, 0xFF009688,
    0xFF00B8D4, 0xFF2457E6, 0xFF3F51B5, 0xFF8E44AD,
    0xFFBA68C8, 0xFF795548, 0xFFD7A86E, 0xFF263238,
).map { it.toInt() }
private val PenWidths = listOf(0.0025f, 0.005f, 0.009f, 0.015f, 0.025f)
private val TextSizes = listOf(0.025f, 0.035f, 0.045f, 0.06f, 0.08f)
/** Highlighter: wider and see-through. */
private const val MarkerWidth = 3.2f
private const val MarkerAlpha = 0x66

private enum class Tool(private val labelRes: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Pen(R.string.pdf_tool_pen, OneUiIcons.Pen), Marker(R.string.pdf_tool_marker, OneUiIcons.Marker), Eraser(R.string.pdf_tool_eraser, OneUiIcons.Eraser),
    Text(R.string.pdf_tool_text, OneUiIcons.TextT), Sign(R.string.pdf_tool_sign, OneUiIcons.Signature);
    val label get() = t(labelRes)
}

private fun norm(d: Int) = ((d % 360) + 360) % 360

@Composable
fun PdfAnnotateScreen(
    item: PageItem, pageNumber: Int, pageCount: Int,
    onCancel: () -> Unit, onDone: (List<Annot>) -> Unit,
    /** Saves this page and opens the one [delta] away (previous / next). */
    onGo: (List<Annot>, Int) -> Unit = { _, _ -> },
) {
    val c = OneUi.colors
    val d = norm(item.rot)
    val annots = remember { mutableStateListOf<Annot>().apply { addAll(item.annots) } }
    val undo = remember { mutableStateListOf<List<Annot>>() }
    val redo = remember { mutableStateListOf<List<Annot>>() }
    val current = remember { mutableStateListOf<Offset>() }
    var tool by remember { mutableStateOf(Tool.Pen) }
    var color by remember { mutableIntStateOf(PenColors[0]) }
    var sizeIdx by remember { mutableIntStateOf(1) }
    var erasingNow by remember { mutableStateOf(false) }
    var canvas by remember { mutableStateOf(IntSize.Zero) }
    var canvasPos by remember { mutableStateOf(Offset.Zero) }
    var askText by remember { mutableStateOf<Offset?>(null) }
    var padOpen by remember { mutableStateOf(false) }
    // Zoom (pinch with two fingers): canvas point p shows at canvasPos + p·z + t.
    var z by remember { mutableFloatStateOf(1f) }
    var t by remember { mutableStateOf(Offset.Zero) }

    val bitmap by produceState<Bitmap?>(null, item.id, d) {
        val b = item.src.render(item.index, 2000)
        value = if (b != null && d != 0) {
            val m = android.graphics.Matrix().apply { postRotate(d.toFloat()) }
            Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
        } else b
    }

    fun snapshot() { undo += annots.toList(); if (undo.size > 100) undo.removeAt(0); redo.clear() }
    fun toBase(px: Offset): Offset = rotNorm(Offset(px.x / canvas.width, px.y / canvas.height), 360 - d)
    fun baseWpx() = (if (d % 180 != 0) canvas.height else canvas.width).toFloat()
    fun vis(p: Offset) = rotNorm(p, d).let { Offset(it.x * canvas.width, it.y * canvas.height) }
    fun strokeColor() = if (tool == Tool.Marker) (color and 0x00FFFFFF) or (MarkerAlpha shl 24) else color
    fun strokeWidth() = PenWidths[sizeIdx] * if (tool == Tool.Marker) MarkerWidth else 1f

    fun commitStroke() {
        if (current.isNotEmpty()) { snapshot(); annots += Annot.Stroke(current.map(::toBase), strokeColor(), strokeWidth()) }
        current.clear()
    }

    /** Removes every mark within reach of [at] (canvas pixels). Returns whether anything went. */
    fun eraseAt(at: Offset, snapshotFirst: Boolean): Boolean {
        val bw = baseWpx()
        val reach = (PenWidths[sizeIdx] * bw * 2.5f).coerceAtLeast(14f)
        val hit = annots.filter { a ->
            when (a) {
                is Annot.Stroke -> {
                    val r = reach + a.width * bw / 2
                    val pts = a.pts.map(::vis)
                    pts.indices.any { i ->
                        val p = pts[i]; val q = if (i + 1 < pts.size) pts[i + 1] else p
                        distToSegment(at, p, q) <= r
                    }
                }
                is Annot.Label -> (vis(a.at) - at).getDistance() <= reach + a.size * bw
            }
        }
        if (hit.isEmpty()) return false
        if (snapshotFirst) snapshot()
        annots.removeAll(hit.toSet())
        return true
    }

    fun placeSignature(at: Offset) {
        val sig = PdfSession.signature ?: return
        val wPx = canvas.width * (if (d % 180 != 0) 0.3f else 0.4f).coerceAtMost(0.5f)
        val hPx = wPx / PdfSession.signatureAspect
        val x0 = (at.x - wPx / 2).coerceIn(0f, (canvas.width - wPx).coerceAtLeast(0f))
        val y0 = (at.y - hPx / 2).coerceIn(0f, (canvas.height - hPx).coerceAtLeast(0f))
        snapshot()
        for (s in sig) if (s.isNotEmpty()) annots += Annot.Stroke(s.map { toBase(Offset(x0 + it.x * wPx, y0 + it.y * hPx)) }, color, 0.006f)
    }

    fun clampT(v: Offset, zz: Float): Offset {
        if (zz <= 1f) return Offset.Zero
        return Offset(v.x.coerceIn(canvas.width - canvas.width * zz, 0f), v.y.coerceIn(canvas.height - canvas.height * zz, 0f))
    }
    /** Keeps the canvas point under [prev] under [now] while the zoom becomes [nz] (positions in the outer box). */
    fun transformBy(prev: Offset, now: Offset, nz0: Float) {
        val nz = nz0.coerceIn(1f, 6f)
        val p = (prev - canvasPos - t) / z
        t = clampT(now - canvasPos - p * nz, nz)
        z = nz
    }

    ToolPage(
        t(R.string.pdf_edit_page_2, pageNumber), onCancel, expandable = false, // the pens' drags would pull the title open
        actions = {
            // Gallery's editor: undo and redo at the top, so the buttons below keep room for their names.
            ToolbarIcon(OneUiIcons.Undo, t(R.string.reader_undo), 24.dp, undo.isNotEmpty()) {
                if (undo.isNotEmpty()) { redo += annots.toList(); val prev = undo.removeAt(undo.lastIndex); annots.clear(); annots.addAll(prev) }
            }
            ToolbarIcon(OneUiIcons.Redo, t(R.string.pdf_redo), 24.dp, redo.isNotEmpty()) {
                if (redo.isNotEmpty()) { undo += annots.toList(); val next = redo.removeAt(redo.lastIndex); annots.clear(); annots.addAll(next) }
            }
            // Done, as text beside undo / redo (Gallery's Save).
            Box(
                Modifier.height(48.dp).clip(CircleShape).clickable { commitStroke(); onDone(annots.toList()) }.padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) { Text(t(R.string.home_done), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.accent) }
        },
    ) {
        Box(
            Modifier
                .weight(1f).fillMaxWidth().clipToBounds().padding(12.dp)
                // Fingers never draw: two pinch-zoom and pan, one pans a zoomed page.
                .pointerInput(canvas) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var pinching = false
                        do {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val fingers = ev.changes.filter { it.pressed && it.type != PointerType.Stylus }
                            if (fingers.size >= 2) {
                                if (!pinching) current.clear()
                                pinching = true
                                val zc = ev.calculateZoom()
                                val prev = ev.calculateCentroid(useCurrent = false)
                                val now = ev.calculateCentroid()
                                if (prev.isSpecified && now.isSpecified) transformBy(prev, now, z * zc)
                                ev.changes.forEach { if (it.positionChanged()) it.consume() }
                            } else if (!pinching && fingers.size == 1 && ev.changes.none { it.type == PointerType.Stylus && it.pressed }) {
                                val ch = fingers[0]
                                val dd = ch.position - ch.previousPosition
                                if (dd != Offset.Zero && z > 1f) { t = clampT(t + dd, z); ch.consume() }
                            }
                        } while (ev.changes.any { it.pressed })
                        if (z < 1.04f) { z = 1f; t = Offset.Zero }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val bmp = bitmap
            if (bmp == null) Text(t(R.string.pdf_loading_page), color = c.textSecondary, fontSize = 15.sp)
            else {
                val img = remember(bmp) { bmp.asImageBitmap() }
                val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
                val drawing = tool == Tool.Pen || tool == Tool.Marker || tool == Tool.Eraser
                Canvas(
                    Modifier
                        .aspectRatio(bmp.width.toFloat() / bmp.height)
                        .onPlaced { canvasPos = it.positionInParent() }
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = z; scaleY = z
                            translationX = t.x; translationY = t.y
                        }
                        .clip(RoundedCornerShape(6.dp))
                        .onSizeChanged { canvas = it }
                        // Pen, marker and eraser: start right at the touch (no drag slop), so the S Pen feels immediate.
                        .pointerInput(drawing, tool, color, sizeIdx, canvas, d) {
                            if (!drawing) return@pointerInput
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                // S Pen only: fingers and palms pan and zoom instead.
                                if (down.type != PointerType.Stylus) return@awaitEachGesture
                                val pen = true
                                // The S Pen's side button erases while held.
                                var erasing = tool == Tool.Eraser || (pen && currentEvent.buttons.isSecondaryPressed)
                                var erased = false
                                erasingNow = erasing
                                current.clear()
                                if (erasing) erased = eraseAt(down.position, true) else current += down.position
                                down.consume()
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    if (ev.changes.count { it.pressed && it.type != PointerType.Stylus } >= 2) { current.clear(); break } // pinch
                                    // Follow whichever pointer is still down (the S Pen can change id between hover and touch).
                                    val ch = ev.changes.firstOrNull { it.pressed && (it.id == down.id || it.type == down.type) } ?: break
                                    if (pen && !erasing && ev.buttons.isSecondaryPressed) { commitStroke(); erasing = true; erasingNow = true }
                                    val pts = ch.historical.map { it.position } + ch.position
                                    for (p in pts) {
                                        if (erasing) { if (eraseAt(p, !erased)) erased = true } else current += p
                                    }
                                    ch.consume()
                                }
                                erasingNow = false
                                commitStroke()
                            }
                        }
                        .pointerInput(tool, color, sizeIdx, canvas, d) {
                            if (drawing) return@pointerInput
                            detectTapGestures { p ->
                                when (tool) {
                                    Tool.Text -> askText = p
                                    else -> if (PdfSession.signature == null) padOpen = true else placeSignature(p)
                                }
                            }
                        },
                ) {
                    drawImage(img, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
                    val bw = if (d % 180 != 0) size.height else size.width
                    fun visD(p: Offset) = rotNorm(p, d).let { Offset(it.x * size.width, it.y * size.height) }
                    fun drawStroke(pts: List<Offset>, col: Int, wPx: Float) {
                        if (pts.isEmpty()) return
                        val path = Path()
                        path.moveTo(pts[0].x, pts[0].y)
                        if (pts.size == 1) path.lineTo(pts[0].x + 0.1f, pts[0].y)
                        // Smooth: quadratic curves through the midpoints of the sampled points.
                        for (i in 1 until pts.size) {
                            val a = pts[i - 1]; val b = pts[i]
                            path.quadraticTo(a.x, a.y, (a.x + b.x) / 2, (a.y + b.y) / 2)
                        }
                        if (pts.size > 1) path.lineTo(pts.last().x, pts.last().y)
                        drawPath(path, Color(col), style = Stroke(wPx.coerceAtLeast(1f), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    for (a in annots) when (a) {
                        is Annot.Stroke -> drawStroke(a.pts.map(::visD), a.color, a.width * bw)
                        is Annot.Label -> {
                            val at = visD(a.at)
                            paint.color = a.color; paint.textSize = a.size * bw
                            val nc = drawContext.canvas.nativeCanvas
                            nc.save(); nc.rotate((d - a.rot).toFloat(), at.x, at.y)
                            a.text.lines().forEachIndexed { k, l -> nc.drawText(l, at.x, at.y + k * paint.textSize * 1.2f, paint) }
                            nc.restore()
                        }
                    }
                    if (!erasingNow) drawStroke(current.toList(), strokeColor(), strokeWidth() * bw)
                }
            }
        }

        // The chosen tool's options, in a card above the tools.
        Column(
            Modifier.padding(horizontal = CardMargin, vertical = 4.dp).fillMaxWidth().clip(OneUi.CardShape).background(c.card).cardRim(OneUi.CardShape).padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (tool != Tool.Eraser) Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                PenColors.forEach { col ->
                    val sel = col == color
                    // The colour stays full size; the chosen one gets a blue ring around it, a small gap out.
                    Box(
                        Modifier.size(40.dp).clip(CircleShape)
                            .then(if (sel) Modifier.border(2.dp, c.accent, CircleShape) else Modifier)
                            .clickable { color = col },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(32.dp).clip(CircleShape).background(Color(col)).border(1.dp, c.textSecondary.copy(alpha = 0.35f), CircleShape))
                    }
                }
            }
            if (tool != Tool.Sign) {
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when (tool) { Tool.Text -> t(R.string.pdf_text_size); Tool.Eraser -> t(R.string.pdf_eraser_size); else -> t(R.string.pdf_brush_size) },
                        fontSize = 15.sp, color = c.textSecondary, modifier = Modifier.weight(1f),
                    )
                    PenWidths.indices.forEach { i ->
                        val sel = i == sizeIdx
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(if (sel) c.accentContainer else Color.Transparent).clickable { sizeIdx = i },
                            contentAlignment = Alignment.Center,
                        ) {
                            val dot = (4 + i * 4).dp
                            Box(Modifier.size(dot).clip(CircleShape).background(if (sel) c.accent else c.text.copy(alpha = 0.75f)))
                        }
                    }
                }
            } else {
                Row(Modifier.padding(start = 16.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (PdfSession.signature == null) t(R.string.pdf_tap_the_page_to_draw_your_signature_th)
                        else t(R.string.pdf_tap_the_page_to_place_your_signature),
                        fontSize = 14.sp, color = c.textSecondary, modifier = Modifier.weight(1f).padding(end = 10.dp),
                    )
                    if (PdfSession.signature != null) PillButton(t(R.string.pdf_redraw), { padOpen = true }, tonal = true, height = 36.dp)
                }
            }
        }

        // The tools along the bottom, like Gallery's editor: icon over name, the chosen one in the accent colour.
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 10.dp)) {
            Tool.entries.forEach { tl ->
                val sel = tl == tool
                val tint = if (sel) c.accent else c.textSecondary
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { tool = tl }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    androidx.compose.material3.Icon(tl.icon, null, tint = tint, modifier = Modifier.size(24.dp))
                    Text(tl.label, fontSize = 12.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium, color = tint, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }

    askText?.let { at ->
        var text by remember { mutableStateOf("") }
        OneUiDialog(
            t(R.string.pdf_add_text), onDismiss = { askText = null },
            buttons = listOf(t(R.string.ui_cancel) to { askText = null }, t(R.string.pdf_add) to {
                if (text.isNotBlank()) {
                    val sz = TextSizes[sizeIdx]
                    val baseline = Offset(at.x, at.y + sz * baseWpx() * 0.85f)
                    snapshot()
                    annots += Annot.Label(toBase(baseline), text, color, sz, d)
                }
                askText = null
            }),
        ) { DialogField(text, { text = it }, t(R.string.pdf_type_something), singleLine = false) }
    }

    if (padOpen) SignaturePadDialog(onDismiss = { padOpen = false }, onSaved = { padOpen = false })
}

private fun distToSegment(p: Offset, a: Offset, b: Offset): Float {
    val ab = b - a
    val len2 = ab.x * ab.x + ab.y * ab.y
    if (len2 == 0f) return (p - a).getDistance()
    val tt = (((p.x - a.x) * ab.x + (p.y - a.y) * ab.y) / len2).coerceIn(0f, 1f)
    return (p - (a + ab * tt)).getDistance()
}

/** A text box inside a popup: outlined like the app's other popup fields, with the keyboard up straight away. */
@Composable
internal fun DialogField(
    value: String, onChange: (String) -> Unit, hint: String,
    password: Boolean = false, singleLine: Boolean = true, autoFocus: Boolean = true,
) {
    val c = OneUi.colors
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    if (autoFocus) androidx.compose.runtime.LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    // Print's, Counter's and Card balance's popup boxes: a 50 dp see-through capsule with the popups' hairline.
    val shape = RoundedCornerShape(25.dp)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 50.dp).textBox(shape, popup = true)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) Text(hint, fontSize = 16.sp, color = c.textSecondary, maxLines = 1)
        androidx.compose.foundation.text.BasicTextField(
            value, onChange,
            textStyle = androidx.compose.ui.text.TextStyle(color = c.text, fontSize = 16.sp, fontFamily = com.tools.app.ui.theme.SamsungFont),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent),
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else 5,
            visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = if (password) androidx.compose.ui.text.input.KeyboardType.Password else androidx.compose.ui.text.input.KeyboardType.Text,
                capitalization = if (password) androidx.compose.ui.text.input.KeyboardCapitalization.None else androidx.compose.ui.text.input.KeyboardCapitalization.Sentences,
            ),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
    }
}

@Composable
private fun SignaturePadDialog(onDismiss: () -> Unit, onSaved: () -> Unit) {
    val c = OneUi.colors
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    val cur = remember { mutableStateListOf<Offset>() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    OneUiDialog(
        t(R.string.pdf_your_signature), onDismiss,
        buttons = listOf(
            t(R.string.about_clear) to { strokes.clear(); cur.clear() },
            t(R.string.ui_cancel) to onDismiss,
            t(R.string.pdf_use) to {
                if (strokes.isNotEmpty() && size.width > 0) {
                    PdfSession.signature = strokes.map { s -> s.map { Offset((it.x / size.width).coerceIn(0f, 1f), (it.y / size.height).coerceIn(0f, 1f)) } }
                    PdfSession.signatureAspect = size.width.toFloat() / size.height
                    onSaved()
                }
            },
        ),
    ) {
        Canvas(
            // The popup text box's look: see-through with the same hairline; the pen is the text colour (white in dark mode).
            Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(25.dp))
                .background(com.tools.app.ui.popupFieldFill(c.isDark)).border(0.6.dp, com.tools.app.ui.popupFieldEdge(c.isDark), RoundedCornerShape(25.dp))
                .onSizeChanged { size = it }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { cur.clear(); cur += it },
                        onDrag = { ch, _ -> ch.consume(); cur += ch.position },
                        onDragEnd = { if (cur.isNotEmpty()) strokes += cur.toList(); cur.clear() },
                        onDragCancel = { if (cur.isNotEmpty()) strokes += cur.toList(); cur.clear() },
                    )
                },
        ) {
            val line = size.height * 0.78f
            drawLine(c.textSecondary.copy(alpha = 0.4f), Offset(24f, line), Offset(this.size.width - 24f, line), 2f)
            fun draw(pts: List<Offset>) {
                if (pts.isEmpty()) return
                val p = Path(); p.moveTo(pts[0].x, pts[0].y)
                if (pts.size == 1) p.lineTo(pts[0].x + 0.1f, pts[0].y)
                for (i in 1 until pts.size) p.lineTo(pts[i].x, pts[i].y)
                drawPath(p, c.text, style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            strokes.forEach { draw(it) }
            draw(cur.toList())
        }
        Text(t(R.string.pdf_sign_with_your_finger_it_s_kept_until), fontSize = 13.sp, color = c.textSecondary, modifier = Modifier.padding(top = 8.dp))
    }
}
