package com.tools.app.reader

import com.tools.app.ui.popupOption
import com.tools.app.ui.reachOut
import com.tools.app.ui.fadingEdges
import com.tools.app.ui.sharpTick
import com.tools.app.R
import com.tools.app.ui.t
import dev.chrisbanes.haze.hazeSource
import android.content.Intent
import android.graphics.RectF
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.tools.app.ui.OneUiDialog
import com.tools.app.ui.OverflowMenu
import com.tools.app.ui.OneUiIcons
import com.tools.app.ui.ToolbarIcon
import com.tools.app.ui.theme.OneUi
import com.tools.app.ui.theme.OneUiEasing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val MAX_ZOOM = 5f

private val InvertFilter = ColorFilter.colorMatrix(
    ColorMatrix(floatArrayOf(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f)),
)

private class Tile(val img: ImageBitmap, val left: Int, val top: Int, val w: Int, val h: Int)
private class Jump(val page: Int, val y: Float? = null)

private class Hit(val page: Int, val rects: List<RectF>)

private class SearchState {
    var active by mutableStateOf(false)
    var query by mutableStateOf("")
    var hits by mutableStateOf<List<Hit>>(emptyList())
    var current by mutableIntStateOf(-1)
    var running by mutableStateOf(false)
    val byPage by derivedStateOf { hits.withIndex().groupBy({ it.value.page }, { it.index to it.value.rects }) }
}

private class ZoomState(z: Float) {
    var z by mutableFloatStateOf(z)
    var tx by mutableFloatStateOf(0f)
}

/** Where we are, for saving. */
private class Where {
    var page by mutableIntStateOf(0)       // page under the middle of the screen (indicator)
    var first by mutableIntStateOf(0)      // first visible page (restore)
    var frac by mutableFloatStateOf(0f)
}

private enum class Dlg { GoTo, Contents, Info }

@OptIn(FlowPreview::class)
@Composable
internal fun PdfViewer(
    doc: PdfDoc,
    settings: ReaderStore.Settings,
    start: Position?,
    onPosition: (Position) -> Unit,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val c = OneUi.colors
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val view = LocalView.current
    val count = doc.pageCount

    var bars by remember { mutableStateOf(true) }
    val where = remember { Where().also { it.page = (start?.page ?: 0).coerceIn(0, count - 1); it.first = it.page; it.frac = start?.frac ?: 0f } }
    val zoom = remember { ZoomState((start?.zoom ?: 1f).coerceIn(1f, MAX_ZOOM)) }
    var jump by remember { mutableStateOf<Jump?>(null) }
    val search = remember { SearchState() }
    var dialog by remember { mutableStateOf<Dlg?>(null) }
    var outline by remember { mutableStateOf<List<OutlineEntry>>(emptyList()) }
    var meta by remember { mutableStateOf<PdfMeta?>(null) }
    var selection by remember { mutableStateOf<Selection?>(null) }
    // Dragging a selection handle: the fixed end and where the dragged one is (PDF points); the latest wins.
    var handleTarget by remember { mutableStateOf<HandleTarget?>(null) }
    var handleDrag by remember { mutableStateOf(false) }
    LaunchedEffect(doc) {
        snapshotFlow { handleTarget }.collectLatest { t ->
            if (t != null) doc.selectRange(t.page, t.fx, t.fy, t.x, t.y)?.let { selection = it }
        }
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = where.first)

    LaunchedEffect(doc) { outline = doc.outline() }

    // ---- remember position ----
    LaunchedEffect(doc) {
        snapshotFlow { Triple(where.first, where.frac, zoom.z) }.debounce(600).collect { (p, f, z) -> onPosition(Position(p, f, z)) }
    }
    DisposableEffect(doc) { onDispose { onPosition(Position(where.first, where.frac, zoom.z)) } }

    // ---- window: keep screen on, immersive ----
    DisposableEffect(settings.keepOn) { view.keepScreenOn = settings.keepOn; onDispose { view.keepScreenOn = false } }
    val window = ctx.findActivity()?.window
    LaunchedEffect(bars, search.active) {
        if (window != null) WindowCompat.getInsetsController(window, view).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (bars || search.active) show(WindowInsetsCompat.Type.systemBars()) else hide(WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(Unit) {
        onDispose { if (window != null) WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars()) }
    }

    BackHandler(search.active) { search.active = false }
    BackHandler(selection != null) { selection = null }

    // ---- search ----
    LaunchedEffect(search.active, search.query) {
        if (!search.active || search.query.isBlank()) { search.hits = emptyList(); search.current = -1; search.running = false; return@LaunchedEffect }
        delay(350)
        val q = search.query.trim()
        search.hits = emptyList(); search.current = -1; search.running = true
        try {
            // Start from the page you are on so the first result is close by, then wrap around.
            val order = (0 until count).map { (where.page + it) % count }
            val acc = ArrayList<Hit>()
            for (p in order) {
                ensureActive()
                if (advancedPdf) {
                    val found = doc.searchNative(p, q)
                    if (found.isNotEmpty()) found.forEach { acc.add(Hit(p, it)) }
                } else {
                    repeat(doc.searchText(p, q)) { acc.add(Hit(p, emptyList())) }
                }
                if (acc.size != search.hits.size) {
                    search.hits = acc.toList()
                    if (search.current < 0) { search.current = 0; jump = Jump(acc[0].page, acc[0].rects.firstOrNull()?.top) }
                }
            }
        } finally { search.running = false }
    }
    fun step(d: Int) {
        val n = search.hits.size
        if (n == 0) return
        search.current = (search.current + d + n) % n
        val h = search.hits[search.current]
        jump = Jump(h.page, h.rects.firstOrNull()?.top)
    }

    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    BoxWithConstraints(Modifier.fillMaxSize().background(c.background)) {
        // The page keeps its place when the bars hide: the status / navigation bar heights are remembered from while
        // they were showing (hiding them reports 0, which used to shift every page up by the status bar's height).
        val statusNow = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navNow = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        var statusTop by remember(landscape) { mutableStateOf(statusNow) }
        var navBottom by remember(landscape) { mutableStateOf(navNow) }
        if (bars || search.active) {
            if (statusNow > statusTop) statusTop = statusNow
            if (navNow > navBottom) navBottom = navNow
        }
        val topPad = statusTop + BarHeight
        val bottomPad = navBottom + 28.dp

        var scrolling by remember { mutableStateOf(false) }
        var dragging by remember { mutableStateOf(false) }
        var pill by remember { mutableStateOf(false) }
        LaunchedEffect(scrolling, dragging) {
            if (scrolling || dragging) pill = true else { delay(1100); pill = false }
        }

        val toggleBars = { selection = null; bars = !bars }
        var pressY by remember { mutableStateOf(0f) }
        var pressX by remember { mutableStateOf(0f) }
        var popupW by remember { mutableIntStateOf(0) }
        // The pages, captured so the top bar can blur them.
        val haze = remember { dev.chrisbanes.haze.HazeState() }
        Box(Modifier.fillMaxSize().hazeSource(haze)) {
        if (settings.continuous) {
            ContinuousPages(
                doc, zoom, listState, where, settings.night, search, selection, jump, topPad, bottomPad,
                onScrolling = { scrolling = it }, onTap = toggleBars,
                onHandle = { handleTarget = it }, onHandleDrag = { handleDrag = it },
                onLongPress = { p, x, y, sx, sy ->
                    pressX = sx; pressY = sy
                    scope.launch {
                        val s = doc.selectWord(p, x.roundToInt(), y.roundToInt())
                        if (s != null) { view.sharpTick(); selection = s }
                    }
                },
            )
        } else {
            SinglePages(doc, where, settings.night, search, jump, topPad, bottomPad, bars || search.active, onScrolling = { scrolling = it }, onTap = toggleBars)
        }
        }

        // ---- top bar ----
        AnimatedVisibility(
            visible = bars || search.active,
            modifier = Modifier.align(Alignment.TopStart),
            enter = fadeIn(tween(220, easing = OneUiEasing)) + slideInVertically(tween(300, easing = OneUiEasing)) { -it / 2 },
            exit = fadeOut(tween(180, easing = OneUiEasing)) + slideOutVertically(tween(260, easing = OneUiEasing)) { -it / 2 },
        ) {
            if (search.active) {
                SearchBar(
                    status = when {
                        search.query.isBlank() -> ""
                        search.hits.isEmpty() -> if (search.running) "…" else t(R.string.reader_no_results)
                        else -> t(R.string.reader_n_found, search.hits.size.toString() + if (search.running) "+" else "")
                    },
                    position = if (search.hits.isEmpty()) "" else t(R.string.reader_of, search.current + 1, search.hits.size),
                    onPrev = { step(-1) }, onNext = { step(1) }, onClose = { search.active = false },
                    haze = haze,
                )
            } else {
                ReaderBar(doc.info.name, onBack, haze = haze) {
                    ToolbarIcon(OneUiIcons.Search, t(R.string.home_search)) { search.active = true; bars = true }
                    val items = buildList<Pair<String, () -> Unit>> {
                        add(t(R.string.reader_go_to_page) to { dialog = Dlg.GoTo })
                        if (outline.isNotEmpty()) add(t(R.string.reader_contents) to { dialog = Dlg.Contents })
                        add((if (settings.night) t(R.string.reader_turn_off_night_mode) else t(R.string.reader_night_mode)) to { settings.changeNight(!settings.night) })
                        add((if (settings.keepOn) t(R.string.reader_allow_screen_to_turn_off) else t(R.string.reader_keep_screen_on)) to { settings.changeKeepOn(!settings.keepOn) })
                        add((if (settings.continuous) t(R.string.reader_single_page) else t(R.string.reader_continuous_scroll)) to { settings.changeContinuous(!settings.continuous) })
                        add((if (landscape) t(R.string.reader_rotate_to_portrait) else t(R.string.reader_rotate_to_landscape)) to {
                            // Only this screen: the phone's own auto-rotate setting is left alone.
                            ctx.findActivity()?.requestedOrientation =
                                if (landscape) android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        })
                        if (!advancedPdf) add(t(R.string.reader_copy_page_text) to {
                            scope.launch {
                                val t = doc.pageText(where.page).trim()
                                if (t.isEmpty()) Toast.makeText(ctx, t(R.string.reader_no_text_on_this_page), Toast.LENGTH_SHORT).show() else copyToClipboard(ctx, doc.info.name, t)
                            }
                        })
                    }
                    // Notes' icon row along the menu's bottom: what you do with the file itself.
                    val icons = listOf(
                        com.tools.app.ui.MenuIcon(com.tools.app.ui.OneUiIcons.Share, t(R.string.video_share)) { shareDocument(ctx, doc.info) },
                        com.tools.app.ui.MenuIcon(com.tools.app.ui.OneUiIcons.Print, t(R.string.home_print)) {
                            // Good Utilities' own One UI print tool instead of the system print screen.
                            ctx.startActivity(
                                Intent(ctx, com.tools.app.MainActivity::class.java).putExtra("route", "Print")
                                    .setData(contentUri(ctx, doc.localUri))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION),
                            )
                        },
                        com.tools.app.ui.MenuIcon(com.tools.app.ui.OneUiIcons.Edit, t(R.string.reader_edit_in_pdf_editor)) {
                            com.tools.app.pdf.PdfSession.open(ctx, listOf(doc.localUri), false)
                            runCatching {
                                ctx.startActivity(Intent(ctx, com.tools.app.MainActivity::class.java).putExtra("route", "PdfEditor").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                            Toast.makeText(ctx, t(R.string.reader_loaded_in_pdf_editor), Toast.LENGTH_SHORT).show()
                        },
                        com.tools.app.ui.MenuIcon(com.tools.app.ui.OneUiIcons.Info, t(R.string.reader_file_info)) { dialog = Dlg.Info; scope.launch { if (meta == null) meta = doc.meta() } },
                    )
                    OverflowMenu(items, icons)
                }
            }
        }

        // ---- search field, over the keyboard ----
        if (search.active) SearchPill(search.query, { search.query = it }, onClose = { search.active = false }, Modifier.align(Alignment.BottomCenter), haze = haze,
            onPrev = { step(-1) }, onNext = { step(1) }, hasResults = search.hits.isNotEmpty())

        // ---- selection popup ----
        AnimatedVisibility(
            visible = selection != null && !handleDrag,
            // Just above the pressed word, centred on it (kept on screen), or below it when that would hide under the toolbar.
            modifier = Modifier.align(Alignment.TopStart).offset {
                val above = pressY - 90.dp.toPx()
                val margin = 12.dp.toPx()
                val x = (pressX - popupW / 2f).coerceIn(margin, (constraints.maxWidth - popupW - margin).coerceAtLeast(margin))
                IntOffset(x.roundToInt(), (if (above > (topPad + 8.dp).toPx()) above else pressY + 40.dp.toPx()).roundToInt())
            }.onSizeChanged { popupW = it.width },
            enter = fadeIn(tween(160)) + scaleIn(tween(240, easing = OneUiEasing), 0.9f),
            exit = fadeOut(tween(120)) + scaleOut(tween(160), 0.95f),
        ) {
            val s = remember(selection) { selection } ?: return@AnimatedVisibility
            // The ⋮ menu's look, one row wide: frosted card, rounded corners, shadow; each item is a rounded pill just
            // as wide as its label, with the same small gap on both sides of the divider.
            // A little (7.5 %) smaller than the ⋮ menu's items (every size × 0.925), with the brighter 20 % press highlight.
            val shape = RoundedCornerShape(20.dp)
            val press = if (c.isDark) com.tools.app.ui.theme.PressHighlight.RowDark else com.tools.app.ui.theme.PressHighlight.RowLight
            Row(
                Modifier
                    .padding(10.dp)
                    .shadow(
                        12.dp, shape,
                        ambientColor = Color.Black.copy(alpha = if (c.isDark) 0.6f else 0.3f),
                        spotColor = Color.Black.copy(alpha = if (c.isDark) 0.8f else 0.35f),
                    )
                    .clip(shape)
                    .then(blurBehind(haze, c.background))
                    .background(c.popup.copy(alpha = com.tools.app.ui.MenuAlpha(c.isDark)))
                    .padding(3.7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val item = Modifier.heightIn(min = 41.dp).clip(RoundedCornerShape(16.5.dp))
                val copySource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                val allSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                Box(item.clickable(copySource, press) { copyToClipboard(ctx, doc.info.name, s.text); selection = null }.padding(horizontal = 16.5.dp), contentAlignment = Alignment.Center) {
                    Text(t(R.string.reader_copy), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c.text, maxLines = 1)
                }
                Box(Modifier.padding(horizontal = 3.7.dp).width(1.dp).height(15.dp).background(c.divider))
                Box(item.clickable(allSource, press) { scope.launch { selection = doc.allText(s.page).takeIf { it.text.isNotBlank() } ?: s } }.padding(horizontal = 16.5.dp), contentAlignment = Alignment.Center) {
                    Text(t(R.string.reader_select_all_on_page), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c.text, maxLines = 1)
                }
            }
        }

        // ---- page pill ----
        AnimatedVisibility(
            visible = pill && !search.active, // the search pill takes the bottom while searching
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = navBottom + 20.dp),
            enter = fadeIn(tween(160)) + scaleIn(tween(240, easing = OneUiEasing), 0.85f),
            exit = fadeOut(tween(260)) + scaleOut(tween(260), 0.9f),
        ) {
            Text(
                "${where.page + 1} / $count", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.text,
                // Same frost as the header: its grey, opacity and blur.
                modifier = Modifier.clip(CircleShape)
                    .then(blurBehind(haze, c.background))
                    .background(frostedBar(c.isDark)).padding(horizontal = 11.dp, vertical = 4.5.dp),
            )
        }

        // ---- fast scroll ----
        if (settings.continuous && count > 1) {
            FastScroller(
                listState, count, zoom, with(density) { topPad.toPx() }, with(density) { (maxHeight - navBottom - 16.dp).toPx() },
                show = (scrolling || dragging) && !search.active, onDragging = { dragging = it },
            )
        }

        // ---- dialogs ----
        when (dialog) {
            Dlg.GoTo -> {
                var text by remember { mutableStateOf("") }
                val go = {
                    text.toIntOrNull()?.let { n -> jump = Jump((n - 1).coerceIn(0, count - 1)); dialog = null }
                    Unit
                }
                OneUiDialog(t(R.string.reader_go_to_page), { dialog = null }, listOf(t(R.string.ui_cancel) to { dialog = null }, t(R.string.reader_go) to go)) {
                    OneUiField(text, { text = it.filter(Char::isDigit).take(6) }, t(R.string.reader_page_1, count), androidx.compose.ui.text.input.KeyboardType.Number, onDone = go)
                }
            }
            Dlg.Contents -> OneUiDialog(t(R.string.reader_contents), { dialog = null }, listOf(t(R.string.ui_close) to { dialog = null })) {
                val outlineList = androidx.compose.foundation.lazy.rememberLazyListState()
                androidx.compose.foundation.lazy.LazyColumn(
                    Modifier.reachOut(com.tools.app.ui.PopupOptionReach).heightIn(max = 420.dp).fadingEdges(outlineList), state = outlineList,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = com.tools.app.ui.PopupOptionReach),
                ) {
                    items(outline.size) { i ->
                        val e = outline[i]
                        Row(
                            Modifier.fillMaxWidth().popupOption { jump = Jump(e.page); dialog = null }
                                .padding(start = (8 + e.level * 16).dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(e.title, Modifier.weight(1f), fontSize = 15.5.sp, color = c.text, fontWeight = if (e.level == 0) FontWeight.SemiBold else FontWeight.Normal, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Text("${e.page + 1}", Modifier.padding(start = 12.dp), fontSize = 14.sp, color = c.textSecondary)
                        }
                    }
                }
            }
            Dlg.Info -> InfoDialog(doc.info, count, meta) { dialog = null }
            null -> {}
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Continuous scroll with pinch zoom
// ---------------------------------------------------------------------------------------------

@OptIn(FlowPreview::class)
@Composable
private fun ContinuousPages(
    doc: PdfDoc, zs: ZoomState, listState: LazyListState, where: Where, night: Boolean,
    search: SearchState, selection: Selection?, jump: Jump?,
    topPad: androidx.compose.ui.unit.Dp, bottomPad: androidx.compose.ui.unit.Dp,
    onScrolling: (Boolean) -> Unit, onTap: () -> Unit, onLongPress: (page: Int, x: Float, y: Float, screenX: Float, screenY: Float) -> Unit,
    onHandle: (HandleTarget) -> Unit = {}, onHandleDrag: (Boolean) -> Unit = {},
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    // A finger on a selection handle: the page doesn't pan under it.
    val grabbing = remember { booleanArrayOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wPx = constraints.maxWidth
        val hPx = constraints.maxHeight
        val tiles = remember { mutableStateMapOf<Int, Tile>() }
        var pinchActive by remember { mutableStateOf(false) }

        fun clampTx(tx: Float, z: Float) = if (z <= 1f) 0f else tx.coerceIn(-(z - 1f) * wPx, 0f)

        /** Keeps the content point that was under [prev] under [now] while the zoom becomes [newZoom]. */
        fun transformBy(prev: Offset, now: Offset, newZoom: Float) {
            val old = zs.z
            val nz = newZoom.coerceIn(1f, MAX_ZOOM)
            val lx = (prev.x - zs.tx) / old
            zs.tx = clampTx(now.x - lx * nz, nz)
            listState.dispatchRawDelta(prev.y / old - now.y / nz)
            zs.z = nz
        }

        // restore zoom centring and scroll offset within the first page
        LaunchedEffect(Unit) {
            if (zs.z > 1f) zs.tx = clampTx(-(zs.z - 1f) * wPx / 2f, zs.z)
            if (where.frac > 0f) {
                val h = wPx * doc.pageH(where.first) / doc.pageW(where.first)
                listState.scrollToItem(where.first, (where.frac * h).toInt())
            }
        }

        LaunchedEffect(jump) {
            val j = jump ?: return@LaunchedEffect
            val ph = wPx * doc.pageH(j.page) / doc.pageW(j.page)
            val off = if (j.y != null) (j.y / doc.pageH(j.page) * ph - hPx / zs.z / 3f).toInt().coerceIn(0, max(0, ph.toInt() - 1)) else 0
            listState.scrollToItem(j.page, off)
        }

        LaunchedEffect(listState) {
            snapshotFlow { listState.isScrollInProgress }.collect { onScrolling(it) }
        }
        LaunchedEffect(listState) {
            snapshotFlow {
                val info = listState.layoutInfo
                val mid = info.viewportSize.height / 2 + info.viewportStartOffset
                info.visibleItemsInfo.firstOrNull { it.offset + it.size > mid }?.index ?: listState.firstVisibleItemIndex
            }.collect { where.page = it }
        }
        LaunchedEffect(listState) {
            snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }.collect { (i, o) ->
                val size = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: 0
                where.first = i
                where.frac = if (size > 0) (o / size.toFloat()).coerceIn(0f, 0.98f) else 0f
            }
        }

        // Sharp text: once zoom / scroll settle, render the visible part of each visible page at full zoom.
        LaunchedEffect(doc, wPx, hPx) {
            snapshotFlow { listOf(zs.z, zs.tx, listState.firstVisibleItemIndex.toFloat(), listState.firstVisibleItemScrollOffset.toFloat()) }
                .debounce(170)
                .collectLatest {
                    val z = zs.z
                    if (z < 1.15f) { tiles.clear(); return@collectLatest }
                    val tx = zs.tx
                    val info = listState.layoutInfo
                    val vpH = info.viewportSize.height
                    val x0 = (-tx / z).coerceIn(0f, wPx.toFloat())
                    val x1 = ((wPx - tx) / z).coerceIn(0f, wPx.toFloat())
                    val visible = HashSet<Int>()
                    for (item in info.visibleItemsInfo) {
                        val y = item.offset - info.viewportStartOffset // item top in the list's own layout
                        val top = max(0, -y)
                        val bottom = min(item.size, vpH - y)
                        if (bottom - top < 8 || x1 - x0 < 8f) continue
                        visible.add(item.index)
                        val l = max(0f, x0 - (x1 - x0) * 0.05f).toInt()
                        val r = min(wPx.toFloat(), x1 + (x1 - x0) * 0.05f).let { ceil(it).toInt() }
                        val t = max(0, top - ((bottom - top) * 0.05f).toInt())
                        val b = min(item.size, bottom + ((bottom - top) * 0.05f).toInt() + 1)
                        val rw = r - l; val rh = b - t
                        if (rw <= 0 || rh <= 0) continue
                        var f = 1f
                        val px = rw * z * rh * z
                        if (px > 14_000_000f) f = sqrt(14_000_000f / px)
                        val sc = z * f
                        val bmp = doc.tile(
                            item.index, wPx * sc / doc.pageW(item.index),
                            (l * sc).roundToInt(), (t * sc).roundToInt(), (rw * sc).roundToInt(), (rh * sc).roundToInt(),
                        ) ?: continue
                        ensureActive()
                        tiles[item.index] = Tile(bmp.asImageBitmap(), l, t, rw, rh)
                    }
                    tiles.keys.retainAll(visible)
                }
        }

        Box(
            Modifier
                .fillMaxSize()
                .clipToBounds()
                // pinch zoom + horizontal pan, observed before the list so it can claim two-finger gestures
                .pointerInput(wPx) {
                    val slop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var pinching = false
                        var panning = false
                        var tx = 0f; var ty = 0f
                        do {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val down = ev.changes.count { it.pressed }
                            if (down >= 2) {
                                if (!pinching) { pinchActive = true; scope.launch { listState.stopScroll() } }
                                pinching = true
                                val zc = ev.calculateZoom()
                                val prev = ev.calculateCentroid(useCurrent = false)
                                val now = ev.calculateCentroid()
                                if (prev.isSpecified && now.isSpecified) transformBy(prev, now, zs.z * zc)
                                ev.changes.forEach { if (it.positionChanged()) it.consume() }
                            } else if (!pinching && down == 1 && zs.z > 1f && !grabbing[0]) {
                                val ch = ev.changes.first { it.pressed }
                                val dx = ch.position.x - ch.previousPosition.x
                                val dy = ch.position.y - ch.previousPosition.y
                                tx += dx; ty += dy
                                if (!panning && abs(tx) > slop && abs(ty) < 2f * abs(tx)) panning = true
                                if (panning) zs.tx = clampTx(zs.tx + dx, zs.z)
                            }
                        } while (ev.changes.any { it.pressed })
                        pinchActive = false
                        if (zs.z < 1.03f && zs.z != 1f) transformBy(Offset(wPx / 2f, hPx / 2f), Offset(wPx / 2f, hPx / 2f), 1f)
                    }
                }
                .pointerInput(wPx, hPx) {
                    detectTapGestures(
                        onTap = { onTap() },
                        onDoubleTap = { off ->
                            scope.launch {
                                val from = zs.z
                                val to = if (from > 1.3f) 1f else 2.5f
                                Animatable(0f).animateTo(1f, tween(300, easing = OneUiEasing)) {
                                    transformBy(off, off, from + (to - from) * value)
                                }
                            }
                        },
                        onLongPress = { off ->
                            if (!advancedPdf) return@detectTapGestures
                            val lx = (off.x - zs.tx) / zs.z
                            val ly = off.y / zs.z
                            // Item offsets don't include the top content padding (viewportStartOffset is minus that padding).
                            val info = listState.layoutInfo
                            val item = info.visibleItemsInfo.firstOrNull {
                                val y = it.offset - info.viewportStartOffset
                                ly >= y && ly < y + it.size
                            } ?: return@detectTapGestures
                            val top = item.offset - info.viewportStartOffset
                            onLongPress(item.index, lx / wPx * doc.pageW(item.index), (ly - top) / item.size * doc.pageH(item.index), off.x, off.y)
                        },
                    )
                },
        ) {
            Box(
                Modifier
                    .layout { m, c ->
                        val p = m.measure(Constraints.fixed(c.maxWidth, (c.maxHeight / zs.z).roundToInt().coerceAtLeast(1)))
                        layout(c.maxWidth, c.maxHeight) { p.place(0, 0) }
                    }
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = zs.z; scaleY = zs.z
                        translationX = zs.tx
                    },
            ) {
                LazyColumn(
                    state = listState,
                    // Off while pinching, so the first finger's drag can't turn into a fling that throws the page.
                    userScrollEnabled = !pinchActive,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = topPad, bottom = bottomPad),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(doc.pageCount, key = { it }) { i ->
                        val pw = doc.pageW(i); val ph = doc.pageH(i)
                        val hh = (wPx * ph / pw).roundToInt().coerceAtLeast(1)
                        Box(Modifier.fillMaxWidth().height(with(density) { hh.toDp() })) {
                            val sel = selection?.takeIf { it.page == i }
                            PageCanvas(doc, i, wPx, hh, night, tiles[i], search.byPage[i], search.current, sel, Modifier.fillMaxSize())
                            if (sel != null && sel.rects.isNotEmpty()) SelectionHandles(sel, wPx / pw, zs.z, grabbing, onHandle, onHandleDrag)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Single page (horizontal pager)
// ---------------------------------------------------------------------------------------------

@OptIn(FlowPreview::class)
@Composable
private fun SinglePages(
    doc: PdfDoc, where: Where, night: Boolean, search: SearchState, jump: Jump?,
    topPad: androidx.compose.ui.unit.Dp, bottomPad: androidx.compose.ui.unit.Dp,
    /** The top / bottom bars are showing: a page zoomed in past the room between them keeps its edges off them. */
    barsShown: Boolean,
    onScrolling: (Boolean) -> Unit, onTap: () -> Unit,
) {
    val shift = androidx.compose.animation.core.animateFloatAsState(if (barsShown) 1f else 0f, tween(300, easing = OneUiEasing), label = "pageCentre")
    val pager = rememberPagerState(initialPage = where.first.coerceIn(0, doc.pageCount - 1)) { doc.pageCount }
    val density = LocalDensity.current
    // Swiping to the next page pauses while the current one is zoomed in (one finger pans it instead).
    var zoomed by remember { mutableStateOf(false) }
    LaunchedEffect(jump) { jump?.let { pager.scrollToPage(it.page) } }
    LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.collect { where.page = it; where.first = it; where.frac = 0f } }
    LaunchedEffect(pager) { snapshotFlow { pager.isScrollInProgress }.collect { onScrolling(it) } }
    HorizontalPager(
        pager, Modifier.fillMaxSize(),
        pageSpacing = 12.dp, beyondViewportPageCount = 1, userScrollEnabled = !zoomed,
    ) { i ->
        // The whole screen, so a zoomed page is drawn (and sharpened) behind the bars too. It's sized to the whole screen
        // as well (in landscape a page fills the height; the bars lie over its edges while they show).
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val availH = maxHeight
            val ar = doc.pageW(i) / doc.pageH(i)
            val fitWidth = maxWidth / availH < ar
            val w = if (fitWidth) maxWidth else availH * ar
            val wPx = with(density) { w.roundToPx() }
            val hPx = (wPx / ar).roundToInt()
            val bw = constraints.maxWidth.toFloat()
            val bh = constraints.maxHeight.toFloat()
            val topPx = with(density) { topPad.toPx() }
            val botPx = with(density) { bottomPad.toPx() }
            // The page's rectangle inside this box before zooming (laid out in the middle of the screen).
            val px0 = (bw - wPx) / 2f
            val py0 = (bh - hPx) / 2f
            val zs = remember(i) { ZoomState(1f) }
            var tile by remember(i) { mutableStateOf<Tile?>(null) }
            val scope = rememberCoroutineScope()

            /** Centres the page while it's smaller than the screen, otherwise keeps its edges on screen. */
            fun clampAxis(t: Float, z: Float, start: Float, len: Float, box: Float): Float {
                val scaled = len * z
                return if (scaled <= box) (box - scaled) / 2f - start * z
                else t.coerceIn(box - (start + len) * z, -start * z)
            }
            /**
             * Vertically: centred on the whole screen whether or not the bars show (they lie over it). Zoomed in past the
             * room between the bars: kept on screen and over that room; taller than the screen: its edges stop at the bars.
             */
            fun clampY(t: Float, z: Float): Float {
                val k = shift.value
                val areaTop = k * topPx
                val areaH = bh - k * (topPx + botPx)
                val scaled = hPx * z
                val top = t + py0 * z // the page's top edge on screen
                val newTop = when {
                    scaled <= bh && (z <= 1.001f || scaled <= areaH) -> (bh - scaled) / 2f
                    scaled <= bh -> {
                        val lo = max(0f, areaTop + areaH - scaled)
                        val hi = min(areaTop, bh - scaled)
                        top.coerceIn(min(lo, hi), max(lo, hi))
                    }
                    else -> top.coerceIn(areaTop + areaH - scaled, areaTop)
                }
                return newTop - py0 * z
            }
            var ty by remember(i) { mutableFloatStateOf(clampY(0f, 1f)) }
            fun set(z: Float, tx: Float, tyNew: Float) {
                zs.z = z
                zs.tx = clampAxis(tx, z, px0, wPx.toFloat(), bw)
                ty = clampY(tyNew, z)
            }
            // The bars showing or hiding moves an unzoomed page with them.
            LaunchedEffect(i, hPx, bh) { snapshotFlow { shift.value }.collect { ty = clampY(ty, zs.z) } }

            /** Keeps the page point under [prev] under [now] while the zoom becomes [newZoom]. */
            fun transformBy(prev: Offset, now: Offset, newZoom: Float) {
                val old = zs.z
                val nz = newZoom.coerceIn(1f, MAX_ZOOM)
                val lx = (prev.x - zs.tx) / old
                val ly = (prev.y - ty) / old
                set(nz, now.x - lx * nz, now.y - ly * nz)
            }

            // Leaving the page resets its zoom.
            LaunchedEffect(pager, i) {
                snapshotFlow { pager.currentPage }.collect { if (it != i && zs.z != 1f) { set(1f, 0f, 0f); tile = null } }
            }
            LaunchedEffect(pager, i) {
                snapshotFlow { pager.currentPage == i && zs.z > 1.01f }.collect { if (pager.currentPage == i) zoomed = it }
            }
            // Sharp text: once the zoom settles, render the visible part of the page at full zoom.
            LaunchedEffect(doc, i, wPx) {
                snapshotFlow { Triple(zs.z, zs.tx, ty) }.debounce(170).collectLatest { (z, tx, tyv) ->
                    if (z < 1.15f) { tile = null; return@collectLatest }
                    // Visible screen area in page-canvas pixels.
                    val l0 = ((0f - tx) / z - px0).coerceIn(0f, wPx.toFloat())
                    val r0 = ((bw - tx) / z - px0).coerceIn(0f, wPx.toFloat())
                    val t0 = ((0f - tyv) / z - py0).coerceIn(0f, hPx.toFloat())
                    val b0 = ((bh - tyv) / z - py0).coerceIn(0f, hPx.toFloat())
                    if (r0 - l0 < 8f || b0 - t0 < 8f) return@collectLatest
                    val l = l0.toInt(); val t = t0.toInt()
                    val rw = ceil(r0).toInt() - l; val rh = ceil(b0).toInt() - t
                    var f = 1f
                    val px = rw * z * rh * z
                    if (px > 14_000_000f) f = sqrt(14_000_000f / px)
                    val sc = z * f
                    val bmp = doc.tile(i, wPx * sc / doc.pageW(i), (l * sc).roundToInt(), (t * sc).roundToInt(), (rw * sc).roundToInt(), (rh * sc).roundToInt())
                        ?: return@collectLatest
                    ensureActive()
                    tile = Tile(bmp.asImageBitmap(), l, t, rw, rh)
                }
            }

            Box(
                Modifier
                    .fillMaxSize()
                    // Pinch zoom, and one-finger pan while zoomed; seen before the pager so it can't turn pages meanwhile.
                    .pointerInput(wPx, hPx) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            var pinching = false
                            do {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                val down = ev.changes.count { it.pressed }
                                if (down >= 2) {
                                    pinching = true
                                    val zc = ev.calculateZoom()
                                    val prev = ev.calculateCentroid(useCurrent = false)
                                    val now = ev.calculateCentroid()
                                    if (prev.isSpecified && now.isSpecified) transformBy(prev, now, zs.z * zc)
                                    ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                } else if (!pinching && down == 1 && zs.z > 1.01f) {
                                    val ch = ev.changes.first { it.pressed }
                                    val d = ch.position - ch.previousPosition
                                    if (d != Offset.Zero) { set(zs.z, zs.tx + d.x, ty + d.y); ch.consume() }
                                }
                            } while (ev.changes.any { it.pressed })
                            if (zs.z < 1.03f && zs.z != 1f) set(1f, 0f, 0f)
                        }
                    }
                    .pointerInput(wPx, hPx) {
                        detectTapGestures(
                            onTap = { onTap() },
                            onDoubleTap = { off ->
                                scope.launch {
                                    val from = zs.z
                                    val to = if (from > 1.3f) 1f else 2.5f
                                    Animatable(0f).animateTo(1f, tween(300, easing = OneUiEasing)) {
                                        transformBy(off, off, from + (to - from) * value)
                                    }
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                PageCanvas(
                    doc, i, wPx, hPx, night, tile, search.byPage[i], search.current, null,
                    Modifier
                        .size(w, with(density) { hPx.toDp() })
                        .graphicsLayer {
                            // Scale about the box's top-left: move the page so its own corner sits at (px0, py0)·z + t.
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = zs.z; scaleY = zs.z
                            translationX = zs.tx + px0 * zs.z - px0
                            translationY = ty + py0 * zs.z - py0
                        },
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------

/** A handle being dragged: the selection runs from the fixed point (fx, fy) to (x, y), in PDF points on [page]. */
class HandleTarget(val page: Int, val fx: Float, val fy: Float, val x: Float, val y: Float)

/**
 * One UI's two selection handles, accent teardrops under the start and end of the selected text. Dragging one
 * moves that end of the selection (the other stays put), so it can grow past the long-pressed word.
 */
@Composable
private fun BoxScope.SelectionHandles(sel: Selection, scale: Float, zoom: Float, grabbing: BooleanArray, onHandle: (HandleTarget) -> Unit, onDragging: (Boolean) -> Unit) {
    val c = OneUi.colors
    val density = LocalDensity.current
    // The rectangles don't come in reading order: the start is the left end of the top line, the end the right end
    // of the bottom one.
    val first = remember(sel) {
        val top = sel.rects.minBy { it.centerY() }
        sel.rects.filter { kotlin.math.abs(it.centerY() - top.centerY()) < top.height() / 2 }.minBy { it.left }
    }
    val last = remember(sel) {
        val bottom = sel.rects.maxBy { it.centerY() }
        sel.rects.filter { kotlin.math.abs(it.centerY() - bottom.centerY()) < bottom.height() / 2 }.maxBy { it.right }
    }
    // Drawn inside the zoomed page, so divided by the zoom to stay the same size on screen.
    val touch = 40.dp / zoom
    val touchPx = with(density) { touch.toPx() }
    for (isStart in listOf(true, false)) {
        val r = if (isStart) first else last
        // The end stays where it is; the dragged handle aims at the middle of the line it was under.
        val fixed = if (isStart) last else first
        val fx = if (isStart) fixed.right - 0.5f else fixed.left + 0.5f
        val fy = fixed.centerY()
        val hx = (if (isStart) r.left else r.right) * scale
        val hy = r.bottom * scale
        val latest = androidx.compose.runtime.rememberUpdatedState(Triple(fx, fy, r))
        Box(
            Modifier
                .offset { IntOffset((hx - touchPx / 2f).roundToInt(), hy.roundToInt()) }
                .size(touch)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false); grabbing[0] = true
                        do { val e = awaitPointerEvent() } while (e.changes.any { it.pressed })
                        grabbing[0] = false
                    }
                }
                .pointerInput(isStart, sel.page) {
                    var px = 0f; var py = 0f
                    detectDragGestures(
                        onDragStart = {
                            val (_, _, rr) = latest.value
                            px = if (isStart) rr.left else rr.right; py = rr.centerY()
                            onDragging(true)
                        },
                        onDragEnd = { onDragging(false) },
                        onDragCancel = { onDragging(false) },
                    ) { ch, d ->
                        ch.consume()
                        px += d.x / scale; py += d.y / scale
                        val (ffx, ffy, _) = latest.value
                        onHandle(HandleTarget(sel.page, ffx, ffy, px, py))
                    }
                },
        ) {
            androidx.compose.foundation.Canvas(Modifier.align(Alignment.TopCenter).size(20.dp / zoom)) {
                val rad = size.width / 2f
                drawCircle(c.accent, rad, Offset(rad, rad))
                // the corner that points at the text: top-right for the start handle, top-left for the end
                drawRect(c.accent, if (isStart) Offset(rad, 0f) else Offset(0f, 0f), Size(rad, rad))
            }
        }
    }
}

@Composable
private fun PageCanvas(
    doc: PdfDoc, index: Int, wPx: Int, hPx: Int, night: Boolean, tile: Tile?,
    hits: List<Pair<Int, List<RectF>>>?, current: Int, selection: Selection?, modifier: Modifier,
) {
    val c = OneUi.colors
    val bmp by produceState(doc.cached(index, wPx), doc, index, wPx) { if (value == null) value = doc.page(index, wPx, hPx) }
    val img = remember(bmp) { bmp?.asImageBitmap() }
    val pw = doc.pageW(index)
    val accent = c.accent
    Canvas(modifier) {
        drawRect(if (night) Color(0xFF1A1A1A) else Color.White)
        img?.let { drawImage(it, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), colorFilter = if (night) InvertFilter else null) }
        tile?.let { drawImage(it.img, dstOffset = IntOffset(it.left, it.top), dstSize = IntSize(it.w, it.h), colorFilter = if (night) InvertFilter else null) }
        val sx = size.width / pw
        if (hits != null) for ((hi, rects) in hits) {
            val col = if (hi == current) Color(0x99FF8A00) else Color(0x66FFE600)
            for (r in rects) drawRect(col, Offset(r.left * sx, r.top * sx), Size(r.width() * sx, r.height() * sx))
        }
        if (selection != null) for (r in selection.rects) drawRect(accent.copy(alpha = 0.35f), Offset(r.left * sx, r.top * sx), Size(r.width() * sx, r.height() * sx))
    }
}

@Composable
private fun FastScroller(
    listState: LazyListState, count: Int, zs: ZoomState, trackTop: Float, trackBottom: Float,
    show: Boolean, onDragging: (Boolean) -> Unit,
) {
    val c = OneUi.colors
    val scope = rememberCoroutineScope()
    val thumbH = with(LocalDensity.current) { 56.dp.toPx() }
    var dragFrac by remember { mutableStateOf<Float?>(null) }
    val maxPos by remember {
        derivedStateOf {
            val i = listState.layoutInfo.visibleItemsInfo.firstOrNull()
            val vp = listState.layoutInfo.viewportSize.height
            if (i == null) 1f else (count - vp / (i.size + 6f)).coerceAtLeast(1f)
        }
    }
    val frac by remember {
        derivedStateOf {
            val i = listState.layoutInfo.visibleItemsInfo.firstOrNull()
            if (i == null) 0f else ((listState.firstVisibleItemIndex + listState.firstVisibleItemScrollOffset / i.size.toFloat()) / maxPos).coerceIn(0f, 1f)
        }
    }
    val shown = show || dragFrac != null
    AnimatedVisibility(shown, enter = fadeIn(tween(150)), exit = fadeOut(tween(300))) {
        val f = dragFrac ?: frac
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(0, (trackTop + f * (trackBottom - trackTop - thumbH)).roundToInt()) }
                    .size(width = 34.dp, height = 56.dp)
                    .pointerInput(count) {
                        detectVerticalDragGestures(
                            onDragStart = { dragFrac = frac; onDragging(true) },
                            onDragEnd = { dragFrac = null; onDragging(false) },
                            onDragCancel = { dragFrac = null; onDragging(false) },
                        ) { change, dy ->
                            change.consume()
                            val nf = ((dragFrac ?: 0f) + dy / (trackBottom - trackTop - thumbH)).coerceIn(0f, 1f)
                            dragFrac = nf
                            val pos = nf * maxPos
                            val idx = pos.toInt().coerceIn(0, count - 1)
                            val size = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: 0
                            scope.launch { listState.scrollToItem(idx, ((pos - idx) * size).toInt()) }
                        }
                    },
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    Modifier.padding(end = 4.dp).size(width = if (dragFrac != null) 8.dp else 5.dp, height = 56.dp)
                        .clip(CircleShape).background(if (dragFrac != null) c.accent else Color(0xAA8E8E93)),
                )
            }
        }
    }
}
