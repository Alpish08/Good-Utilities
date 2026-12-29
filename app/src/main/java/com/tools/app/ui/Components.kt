package com.tools.app.ui

import com.tools.app.R
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.animation.core.animateFloat
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.blur.hazeBlur
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.gestures.draggable
import androidx.compose.animation.core.animate
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.blur
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.indication
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.State
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tools.app.ui.theme.OneUi
import androidx.compose.runtime.SideEffect
import com.tools.app.ui.theme.OneUiEasing
import com.tools.app.ui.theme.pageBackground
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.collectIsPressedAsState
import kotlinx.coroutines.flow.filter
import androidx.compose.foundation.gestures.animateScrollBy
import kotlin.math.roundToInt

internal val ToolbarHeight = 64.dp

/**
 * One UI 8.5: once the list scrolls under the pinned toolbar buttons, each gets a round chip behind it.
 * 0 = no chip (nothing underneath), 1 = full chip. Read lazily so scrolling doesn't recompose.
 */
private val LocalToolbarChip = androidx.compose.runtime.compositionLocalOf<() -> Float> { { 0f } }

/** The round chip behind a toolbar button, shown while content scrolls under it. */
private fun Modifier.toolbarChip(chip: () -> Float, color: Color, radius: Dp): Modifier = drawBehind {
    val a = chip()
    if (a > 0f) drawCircle(color, radius = radius.toPx(), alpha = a)
}

/** A soft drop shadow under a floating chip, fading in and out with it ([chip] 0..1). [shape] is the chip's outline. */
private fun Modifier.chipShadow(chip: () -> Float, shape: Shape, dark: Boolean): Modifier = graphicsLayer {
    val a = chip()
    shadowElevation = 8.dp.toPx() * a
    this.shape = shape
    clip = false
    ambientShadowColor = if (dark) Color(0x99000000) else Color(0x33000000)
    spotShadowColor = if (dark) Color(0xCC000000) else Color(0x40000000)
}

/** A circle of [radius] centred in the box (the chip drawn by [toolbarChip]). */
private fun centredCircle(radius: Dp) = object : Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { radius.toPx() }
        val c = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
        return Outline.Rounded(androidx.compose.ui.geometry.RoundRect(androidx.compose.ui.geometry.Rect(c, r), androidx.compose.ui.geometry.CornerRadius(r)))
    }
}

/** The ⋮ menu's frosted look, shared by floating buttons, popups and the PDF page indicator. */
val MenuBlurRadius = 28.dp
/** Popups' base colour: a step darker than their text boxes ([pillColor]). */
fun popupBase(dark: Boolean) = if (dark) Color(0xFF282828) else Color(0xFFF6F6F8)

/** How opaque the ⋮ menus' grey is over the blurred page (the rest shows through as frost). */
fun MenuAlpha(dark: Boolean) = if (dark) 0.84f else 0.88f

fun menuTint(popup: Color, dark: Boolean) = popup.copy(alpha = if (dark) 0.74f else 0.8f)

/**
 * A frosted background like the ⋮ menu's: live blur of the page list behind it ([LocalHazeState]) under the menu's
 * grey; plain chip grey where nothing is captured. [alpha] fades it (the floating chips appear as content scrolls).
 */
@Composable
fun FrostBackground(modifier: Modifier, shape: Shape, alpha: () -> Float = { 1f }) {
    val c = OneUi.colors
    val haze = LocalHazeState.current
    Box(
        modifier
            .graphicsLayer { this.alpha = alpha() }
            .clip(shape)
            .then(
                haze?.let {
                    Modifier.hazeBlur(
                        dev.chrisbanes.haze.HazeInput.Sources(it),
                        dev.chrisbanes.haze.blur.HazeBlurStyle { blurRadius(MenuBlurRadius); noiseFactor(0f); backgroundColor(c.background) },
                    )
                } ?: Modifier,
            )
            .background(if (haze != null) menuTint(c.popup, c.isDark) else chipColor(c.isDark))
            .hairline(shape),
    )
}

/** Home's tab bar and search bar outline (0.5 dp, 5 % white on dark, 5 % black on light), on floating things only: popups, ⋮ menus, floating buttons (flat cards stay edgeless, as One UI's). */
fun hairlineColor(dark: Boolean) = if (dark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.05f)
fun Modifier.hairline(shape: Shape): Modifier = composed {
    if (FloatingRims) border(0.86.dp, if (OneUi.colors.isDark) topLitRim else topLitRimLight, shape)
    else border(0.5.dp, hairlineColor(OneUi.colors.isDark), shape)
}

/**
 * One UI 9.5 style (from Galaxy Wearable): floating things (tab bars, search pills, ⋮ menus, floating buttons,
 * popups) lit from above. Dark: white 10 % along the top, 3.5 % at mid-height, nothing at the bottom. Light: white
 * 70 % along the top, 30 % at mid-height. Off (One UI 8.5) = the flat hairline. Cards follow [CardRims].
 */
val FloatingRims: Boolean get() = com.tools.app.ui.theme.UiStyle.nineFive
private val topLitRimLight = Brush.verticalGradient(
    0f to Color.White.copy(alpha = 0.7f),
    0.5f to Color.White.copy(alpha = 0.3f),
    1f to Color.Transparent,
)
private val topLitRim = Brush.verticalGradient(
    0f to Color.White.copy(alpha = 0.10f),
    0.5f to Color.White.copy(alpha = 0.035f),
    1f to Color.Transparent,
)

/** #222222, as opaque as the search pill. */
fun chipColor(dark: Boolean) = if (dark) Color(0xFF222222) else Color(0xFFE6E6EB)
val CardMargin = 10.dp
/** How far lists fade out at the top and bottom edges. */
val FadeLength = 38.dp
private val RowPadding = 18.dp
/**
 * Press highlight styles, each switchable on its own (true = Samsung's, false = ours).
 * Samsung's (Settings, Clock): the row fills edge to edge, clipped by its card's or menu's own corners, at 20 % white
 * (measured: a 23 grey row turns 69, Clock's 38 menu turns 81). Ours: an inset rounded capsule at 12 %.
 * Cards (rows, master switch pills) use Samsung's; ⋮ menus keep our inset capsule but with Samsung's brightness (so a
 * pressed menu item matches a pressed card).
 */
const val SamsungCardPress = true
const val SamsungMenuPress = false
private val RowHighlightInset = if (SamsungCardPress) 0.dp else 5.dp
/** The highlight those rows and menu items use: Samsung's brighter fill, or the app's usual one. */
@Composable
internal fun rowIndication(samsung: Boolean = SamsungCardPress): androidx.compose.foundation.Indication =
    if (samsung) (if (OneUi.colors.isDark) com.tools.app.ui.theme.PressHighlight.RowDark else com.tools.app.ui.theme.PressHighlight.RowLight)
    else LocalIndication.current
/** Gap between card groups (each card contributes half). */
internal val CardGap = 20.dp
private val DividerInset = 16.dp

/**
 * One UI page with a list body.
 * Pages get One UI's tall expanded app bar: a large title centred in the top third that shrinks
 * and glides into the toolbar as you scroll, snapping fully open or closed (like Settings). Sub
 * pages keep the back chevron in the toolbar. [expandedTitle] = false gives the compact bar only.
 * Lists fade out under the toolbar and above the bottom edge.
 */
@Composable
fun OneUiScaffold(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: (@Composable () -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    /** true: open with the big title showing. Pages start folded (the big title is a pull-down away); Home opens it. */
    expandedTitle: Boolean = false,
    /** Extra room at the end of the list (e.g. for a floating tab bar the list scrolls under). */
    bottomInset: Dp = 0.dp,
    /**
     * One UI 8.5 sub-page behaviour: past the folded title, the title scrolls away and the buttons float on
     * chips. false (Home) keeps the classic pinned toolbar: title and buttons stay, the list fades under them.
     */
    floatingToolbar: Boolean = true,
    /** false: no fade under the floating bottom bar (rows stay fully visible beside it). */
    fadeUnderBottomBar: Boolean = true,
    /** Multi-select mode (My Files / Reminder): "N selected" title, an "All" check in place of back, and Cancel. */
    selection: Selection? = null,
    /** false: no big title at all, not even by pulling down (About); the compact bar only, as in landscape. */
    expandable: Boolean = true,
    /**
     * true (Home): the big title slides and shrinks into the toolbar. Otherwise Samsung's own: the big title fades where
     * it is while a small one fades in on the button row above the first card.
     */
    morphTitle: Boolean = false,
    /** true (Virtual cards): the big title always shows and never folds; only the list under it scrolls. */
    titleLocked: Boolean = false,
    content: LazyListScope.() -> Unit,
) {
    // Every page's list is captured for live blur: the floating buttons (and Home's tab pill) frost what scrolls under them.
    if (LocalHazeState.current == null) {
        val haze = remember { dev.chrisbanes.haze.HazeState() }
        androidx.compose.runtime.CompositionLocalProvider(LocalHazeState provides haze) {
            OneUiScaffold(
                title, subtitle, onBack, actions, bottomBar, listState, expandedTitle, bottomInset,
                floatingToolbar, fadeUnderBottomBar, selection, expandable, morphTitle, titleLocked, content,
            )
        }
        return
    }
    val c = OneUi.colors
    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val shownTitle = selection?.let { if (it.count == 0) t(R.string.ui_select_items) else t(R.string.ui_selected, it.count) } ?: title
    // Every page can show the big title; expandedTitle = false only means it starts collapsed
    // (pull down at the top to expand it, like Samsung apps, for one-handed use).
    val expanded = true

    BoxWithConstraints(Modifier.fillMaxSize().pageBackground().landscapeSafe()) {
        // A short window (a phone in landscape) gets the compact bar only: no big title (One UI guidelines).
        val headerHeight = if (maxHeight < CompactHeight || !expandable) ToolbarHeight else (maxHeight * 0.36f).coerceAtLeast(190.dp)
        val rangePx = with(density) { (headerHeight - ToolbarHeight).toPx() }
        val statusTopPx = with(density) { statusTop.toPx() }
        // Landscape has less than half the height, so the edge fades shrink with it (as in Samsung's apps).
        val fadePx = with(density) { FadeLength.toPx() } * (if (maxHeight < CompactHeight) 0.5f else 1f)
        val shortWindow = maxHeight < CompactHeight
        // Where the list starts fading at the top: right under the status bar (floating) or the toolbar (pinned).
        val locked = titleLocked && rangePx > 0f
        val fadeTopPx = if (locked) 0f else with(density) { (if (floatingToolbar) statusTop else statusTop + ToolbarHeight).toPx() }
        SideEffect { headerRanges[listState] = rangePx.roundToInt() }
        if (!expandedTitle && !locked) remember(listState) {
            if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0)
                listState.requestScrollToItem(0, rangePx.roundToInt())
        }

        /** How far the expanded header has scrolled away, 0..rangePx. */
        val headerScroll by remember(rangePx, expanded) {
            derivedStateOf {
                when {
                    locked -> 0f
                    !expanded -> rangePx
                    listState.firstVisibleItemIndex > 0 -> rangePx
                    else -> listState.firstVisibleItemScrollOffset.toFloat().coerceAtMost(rangePx)
                }
            }
        }
        // One UI 8.5: after the big title has folded away, the small title keeps scrolling up with the list
        // (instead of pinning) and the buttons stay, each on a round chip. How far past that point we are:
        val pastPx by remember(rangePx, floatingToolbar) {
            derivedStateOf {
                if (!floatingToolbar || locked) 0f
                else if (listState.firstVisibleItemIndex > 0) Float.MAX_VALUE
                else (listState.firstVisibleItemScrollOffset - rangePx).coerceAtLeast(0f)
            }
        }
        val chipFadePx = with(density) { 24.dp.toPx() }
        val chip = { (pastPx / chipFadePx).coerceIn(0f, 1f) }
        // Snap the header fully open or fully collapsed, but never fight the user at the end of a short list.
        if (expanded && !locked) LaunchedEffect(listState, rangePx) {
            // Also when the list changes under a still header (e.g. search results replacing a long list).
            snapshotFlow {
                val off = listState.firstVisibleItemScrollOffset
                // canScrollForward too, so a header left half-way while a short list had no bottom room yet still
                // snaps once that room comes back.
                !listState.isScrollInProgress && listState.firstVisibleItemIndex == 0 && off > 0 && off < rangePx && listState.canScrollForward
            }.collect { mid ->
                if (!mid) return@collect
                kotlinx.coroutines.delay(16) // one frame, so a list that just changed can lay out its bottom filler
                val off = listState.firstVisibleItemScrollOffset
                if (!listState.isScrollInProgress && listState.firstVisibleItemIndex == 0 && off > 0 && off < rangePx && listState.canScrollForward) {
                    // Glide the rest of the way with One UI's curve (animateScrollToItem's default spring is abrupt).
                    val target = if (off > rangePx / 2) rangePx else 0f
                    // A touch or a list change can interrupt the glide: that only ends this glide. Letting the
                    // cancellation escape would end the whole snapping loop, and the page would never snap again.
                    try {
                        listState.animateScrollBy(target - off, tween(300, easing = OneUiEasing))
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        if (!kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]!!.isActive) throw e
                    }
                }
            }
        }
        // 0..1 strength of the top / bottom fades (only when there is content to fade).
        val topFade by remember(rangePx, expanded) {
            derivedStateOf {
                val past = if (listState.firstVisibleItemIndex > 0) Float.MAX_VALUE
                else listState.firstVisibleItemScrollOffset - (if (expanded && !locked) rangePx else 0f)
                (past / fadePx).coerceIn(0f, 1f)
            }
        }
        val bottomFade by animateFloatAsState(if (listState.canScrollForward) 1f else 0f, label = "bottomFade")

        var bottomBarPx by remember { mutableIntStateOf(0) }
        val bottomPad = (if (bottomBar != null) with(density) { bottomBarPx.toDp() } else navBottom) + bottomInset
        // Short lists get invisible bottom room so the header can always collapse all the way.
        val viewportPx = constraints.maxHeight.toFloat()
        var contentEndPx by remember { mutableStateOf<Float?>(null) }
        // Worked out from the bottom bar's current height, not the one when the list was measured: a bottom button
        // measured a frame later (Music downloader's Fetch link) would otherwise add its height on top, and a list
        // with nothing to scroll could slide on past the folded title.
        // A page that fits gets a screen's worth of spare room on top of that, which nobody can scroll into (pinClamp
        // and the fling stop at the folded title): when it gets shorter (File converter dropping its Quality card) the
        // list has room to stay folded in the very frame it shrinks, instead of flashing a half-open title.
        val fillerPx = if (locked) 0f else contentEndPx?.let { end ->
            val need = viewportPx + rangePx - end - with(density) { (bottomPad + 20.dp).toPx() }
            if (need > 0f) need + viewportPx else 0f
        } ?: 0f
        // Measures where the content ends while everything fits (first and last item both on screen), which sizes the
        // filler. When the contents change and the end is no longer on screen (search results → full list), the filler
        // is dropped, so a long list can't keep a short list's extra room. When a short page gets shorter (File
        // converter switching to a format without a Quality card), the list can't stay folded for the one frame before
        // the filler grows, so it's put straight back where it was instead of half-opening the title and springing back.
        if (expanded && !locked) LaunchedEffect(listState, rangePx, viewportPx) {
            var lastCount = -1
            var wasFolded = false
            val foldAt = rangePx.roundToInt()
            snapshotFlow {
                val info = listState.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()
                val end = if (listState.firstVisibleItemIndex == 0 && last != null && last.index == info.totalItemsCount - 1)
                    (last.offset + last.size + listState.firstVisibleItemScrollOffset).toFloat() else null
                val folded = listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset >= foldAt - 1
                Triple(info.totalItemsCount, end, folded)
            }.collect { (count, end, folded) ->
                if (end != null) contentEndPx = end
                else if (lastCount != -1 && count != lastCount) contentEndPx = null
                if (wasFolded && !folded && end != null && foldAt > 0 && !listState.isScrollInProgress) {
                    listState.scrollToItem(0, foldAt) // stays folded; the next frame reports folded again
                } else wasFolded = folded
                lastCount = count
            }
        }
        // A page that starts folded but is too short to scroll that far on its first frame (the bottom room above is
        // only added once it has been measured): fold it as soon as the room is there, unless you've already scrolled.
        // It stays pending until you touch the list: on a cold start the contents can still change (Music downloader's
        // engine card), which briefly drops that room and pushes the list back to a half-folded header with neither
        // title showing, so every new filler folds it again.
        if (!expandedTitle && !locked) {
            var foldPending by remember(listState) { mutableStateOf(true) }
            LaunchedEffect(listState) {
                listState.interactionSource.interactions.collect {
                    if (it is androidx.compose.foundation.interaction.DragInteraction.Start) foldPending = false
                }
            }
            LaunchedEffect(listState, fillerPx, rangePx, foldPending) {
                if (!foldPending || rangePx <= 0f) return@LaunchedEffect
                if (listState.firstVisibleItemIndex != 0) { foldPending = false; return@LaunchedEffect }
                if (listState.firstVisibleItemScrollOffset < rangePx.roundToInt()) listState.scrollToItem(0, rangePx.roundToInt())
            }
        }
        // When everything fits below the folded title, the list stops right there instead of sliding on under the title
        // (into the spare room above).
        val pinClamp = remember(listState, rangePx, viewportPx) {
            object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): Offset {
                    if (locked || available.y >= 0f || listState.firstVisibleItemIndex != 0) return Offset.Zero
                    val end = contentEndPx ?: return Offset.Zero
                    val basePad = with(density) { (bottomPad + 20.dp).toPx() }
                    if (end - rangePx > viewportPx - basePad) return Offset.Zero // genuinely longer than the screen
                    val room = (rangePx - listState.firstVisibleItemScrollOffset).coerceAtLeast(0f)
                    return if (-available.y > room) Offset(0f, available.y + room) else Offset.Zero
                }
            }
        }
        // Fade at the screen edge, not above the inset: the list keeps going under a floating bar.
        val bottomCutPx = with(density) { (bottomPad - bottomInset).toPx() }
        // Samsung's fling: scrolled down past the folded title, a fling up stops right at the folded title; another
        // swipe (or keeping your finger on the screen) opens the big one.
        val baseFling = androidx.compose.foundation.gestures.ScrollableDefaults.flingBehavior()
        val fling = remember(baseFling, listState, rangePx, locked) { if (locked) baseFling else StopAtFoldedTitle(baseFling, listState, rangePx.roundToInt()) }
        androidx.compose.runtime.CompositionLocalProvider(LocalScaffoldList provides listState) {
        LazyColumn(
            state = listState,
            flingBehavior = fling,
            modifier = Modifier
                .fillMaxSize()
                // Locked title: the list lives under the header instead of scrolling it away.
                .then(if (locked) Modifier.padding(top = statusTop + headerHeight) else Modifier)
                // Home: what scrolls under the tab pill is what the pill blurs.
                .then(LocalHazeState.current?.let { Modifier.hazeSource(it) } ?: Modifier)
                .nestedScroll(pinClamp)
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    val h = size.height
                    fun f(y: Float) = (y / h).coerceIn(0f, 1f)
                    val solid = Color.Black
                    drawRect(
                        Brush.verticalGradient(
                            *(if (floatingToolbar) arrayOf(
                                // Like Samsung's (measured in Settings), the list shows through the status bar, fading
                                // evenly to full about 80 dp down; it's fully gone over the status bar's top third.
                                0f to solid.copy(alpha = 1f - topFade),
                                f(fadeTopPx / 3f) to solid.copy(alpha = 1f - topFade),
                                f(fadeTopPx + fadePx * 1.3f) to solid,
                            ) else arrayOf(
                                // Pinned title (Home): the list fades out just under it.
                                0f to Color.Transparent,
                                f(fadeTopPx) to solid.copy(alpha = 1f - topFade),
                                f(fadeTopPx + fadePx) to solid,
                            )),
                            // Under a floating bar (search pill etc.) the list keeps going, like Reminder and My Files:
                            // rows stay visible beside and below the pill, fading out slowly toward the bottom edge.
                            *(if (bottomBar != null && !fadeUnderBottomBar) arrayOf(
                                1f to solid,
                            ) else if (bottomBar != null && shortWindow) arrayOf(
                                // Landscape: the screen is short, so the fade toward the bottom edge is the same length
                                // as the one under the status bar, instead of the long portrait fade over many rows.
                                f(h - fadePx * (if (floatingToolbar) 1.6f else 1f)) to solid,
                                1f to solid.copy(alpha = 0f),
                            ) else if (bottomBar != null) arrayOf(
                                f(h - bottomCutPx - fadePx * 3.5f) to solid,
                                f(h - bottomCutPx - fadePx * 1.5f) to solid.copy(alpha = 0.85f),
                                f(h - bottomCutPx) to solid.copy(alpha = 0.6f),
                                f(h - bottomCutPx * 0.5f) to solid.copy(alpha = 0.3f),
                                1f to solid.copy(alpha = 0f),
                            ) else arrayOf(
                                f(h - bottomCutPx - fadePx * 1.4f) to solid,
                                f(h - bottomCutPx) to solid.copy(alpha = 1f - bottomFade),
                                1f to solid.copy(alpha = 1f - bottomFade),
                            )),
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
            contentPadding = PaddingValues(
                top = if (expanded) 0.dp else statusTop + ToolbarHeight,
                bottom = bottomPad + 20.dp + with(density) { fillerPx.toDp() },
            ),
        ) {
            if (expanded && !locked) item(key = "__header") {
                Spacer(Modifier.fillMaxWidth().height(statusTop + headerHeight))
            }
            content()
        }
        }

        // Like Samsung apps: while the title is expanded, the back / action buttons sit at the bottom of the
        // header, just above the first card, and ride up with the list until they pin to the top.
        androidx.compose.runtime.CompositionLocalProvider(LocalToolbarChip provides chip) {
            Toolbar(
                title = if (expanded) "" else shownTitle, onBack = onBack,
                actions = if (selection != null) ({ SelectionCancel(selection.onCancel) }) else actions,
                leading = selection?.let { s -> { SelectAllCheck(s.allSelected, s.count, s.onToggleAll) } },
                // Placed with a layout offset, not a layer translation: on a short page that folds itself the toolbar's layer
                // could keep its last-drawn spot (back button left at the open position under a folded title).
                modifier = if (expanded) Modifier.offset { androidx.compose.ui.unit.IntOffset(0, (rangePx - headerScroll).roundToInt()) } else Modifier,
            )
        }

        val widthPx = constraints.maxWidth.toFloat()
        val toolbarHalfPx = with(density) { ToolbarHeight.toPx() } / 2f
        // Past the folded title: Home's title scrolls away with the list, fading before it reaches the status bar;
        // other pages' small title fades out where it is, like Samsung's.
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val p = pastPx.coerceAtMost(toolbarHalfPx * 4f)
                translationY = if (morphTitle) -p else 0f
                alpha = (1f - p / toolbarHalfPx).coerceIn(0f, 1f)
            },
        ) {
            val fold = { if (rangePx > 0f) headerScroll / rangePx else 1f }
            val expandedY = statusTopPx + rangePx / 2f + toolbarHalfPx * 0.35f
            if (morphTitle) ExpandingTitle(
                shownTitle, if (selection != null) null else subtitle, hasBack = onBack != null || selection != null, widthPx = widthPx,
                // "N selected" sits a little further from the All check than a title from the back arrow.
                startExtra = if (selection != null) 8.dp else 0.dp,
                t = fold,
                // Expanded: centred in the space above the buttons. Collapsed: on the toolbar's centre line.
                centerY = { lerpF(expandedY, statusTopPx + toolbarHalfPx, fold()) },
            ) else FadingTitles(
                shownTitle, if (selection != null) null else subtitle, hasBack = onBack != null || selection != null, widthPx = widthPx,
                startExtra = if (selection != null) 8.dp else 0.dp,
                t = fold,
                // Recorded from Settings: the big title drifts up with a good part of the scroll as it fades.
                bigCenterY = { expandedY - headerScroll * 0.6f },
                // The small title sits on the button row, which rides up with the list until it pins at the top.
                smallCenterY = { statusTopPx + toolbarHalfPx + (rangePx - headerScroll) },
            )
        }

        if (bottomBar != null) BottomBarHost(Modifier.align(Alignment.BottomCenter).onSizeChanged { bottomBarPx = it.height }, bottomBar)
    }
}

private val headerRanges = java.util.WeakHashMap<LazyListState, Int>()

/** Scrolls a [OneUiScaffold] list to the point where its big title has just folded into the toolbar. */
suspend fun LazyListState.collapseHeader() {
    val range = headerRanges[this] ?: return
    animateScrollToItem(0, range)
}

/**
 * One UI page whose body is not a list (image editors etc.). It opens with the compact toolbar; drag the
 * toolbar down (or pull past the top of scrolling content) to expand the big title for one-handed use.
 * It snaps fully open or closed.
 */
@Composable
fun ToolPage(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    /** false keeps the title folded (e.g. a tool still waiting for you to pick a file). */
    expandable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = OneUi.colors
    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    BoxWithConstraints(Modifier.fillMaxSize().pageBackground().landscapeSafe()) {
        // Short windows (landscape) keep the compact bar: there's no room for the big title.
        val short = maxHeight < CompactHeight
        val rangePx = with(density) { ((maxHeight * 0.36f).coerceAtLeast(190.dp) - ToolbarHeight).toPx() }
        val statusTopPx = with(density) { statusTop.toPx() }
        val toolbarHalfPx = with(density) { ToolbarHeight.toPx() } / 2f
        var extra by remember { mutableFloatStateOf(0f) } // 0 = collapsed … rangePx = expanded
        val canExpandNow by androidx.compose.runtime.rememberUpdatedState(title.isNotEmpty() && expandable && !short)
        val scope = rememberCoroutineScope()
        fun settle(velocity: Float) {
            val target = when {
                !canExpandNow -> 0f
                velocity > 900f -> rangePx
                velocity < -900f -> 0f
                else -> if (extra > rangePx / 2f) rangePx else 0f
            }
            scope.launch { animate(extra, target, animationSpec = tween(300, easing = OneUiEasing)) { v, _ -> extra = v } }
        }
        // A page without a title (About), or one asked not to, has nothing to expand.
        val canExpand = title.isNotEmpty() && expandable && !short
        LaunchedEffect(canExpand) { if (!canExpand) extra = 0f }
        val nested = remember(rangePx, canExpand) {
            object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): Offset {
                    // Scrolling content up first folds the header away.
                    if (available.y < 0f && extra > 0f) { val used = maxOf(available.y, -extra); extra += used; return Offset(0f, used) }
                    return Offset.Zero
                }
                override fun onPostScroll(consumed: Offset, available: Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): Offset {
                    // Pulling past the top of the content opens it.
                    if (canExpand && available.y > 0f && source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput) {
                        val used = minOf(available.y, rangePx - extra); extra += used; return Offset(0f, used)
                    }
                    return Offset.Zero
                }
                override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                    if (extra > 0.5f && extra < rangePx - 0.5f) { settle(available.y); return available }
                    return androidx.compose.ui.unit.Velocity.Zero
                }
            }
        }
        val drag = androidx.compose.foundation.gestures.rememberDraggableState { d -> if (canExpand) extra = (extra + d).coerceIn(0f, rangePx) }
        // A drag anywhere on the page that nothing inside claims (sliders, canvases and scroll areas
        // consume their own) pulls the header open or closed.
        Column(Modifier.fillMaxSize().draggable(drag, androidx.compose.foundation.gestures.Orientation.Vertical, onDragStopped = { v -> settle(v) })) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(statusTop + ToolbarHeight + with(density) { extra.toDp() }),
            ) {
                Toolbar("", onBack, actions, Modifier.align(Alignment.BottomStart))
            }
            // While expanded, the page keeps its normal height and slides down (running off the bottom)
            // instead of being squeezed into the space that's left.
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clipToBounds()
                    .layout { m, cs ->
                        val h = cs.maxHeight + extra.roundToInt()
                        val p = m.measure(cs.copy(minHeight = h, maxHeight = h))
                        layout(cs.maxWidth, cs.maxHeight) { p.place(0, 0) }
                    }
                    .navigationBarsPadding()
                    .nestedScroll(nested),
                content = content,
            )
        }
        // The same fold as the list pages (Samsung's): the big title fades as it drifts up, the small one fades in
        // beside the back arrow, which rides at the bottom of the header.
        val expandedY = statusTopPx + rangePx / 2f + toolbarHalfPx * 0.35f
        FadingTitles(
            title, null, hasBack = true, widthPx = constraints.maxWidth.toFloat(),
            t = { 1f - extra / rangePx },
            bigCenterY = { expandedY - (rangePx - extra) * 0.6f },
            smallCenterY = { statusTopPx + toolbarHalfPx + extra },
        )
    }
}

private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * The page title that travels from the centre of the expanded header ([t] = 0) to the toolbar's
 * top-left ([t] = 1), shrinking as it goes. Long titles shrink to fit.
 */
@Composable
private fun ExpandingTitle(title: String, subtitle: String?, hasBack: Boolean, widthPx: Float, t: () -> Float, centerY: () -> Float, startExtra: Dp = 0.dp) {
    val c = OneUi.colors
    val density = LocalDensity.current
    val subtitleGapPx = with(density) { 18.dp.toPx() }
    var titleH by remember { mutableIntStateOf(0) }
    val lift = { if (subtitle != null) subtitleGapPx * (1f - t()) else 0f }
    MovingTitle(title, hasBack, widthPx, t, { centerY() - lift() }, startExtra = startExtra) { titleH = it }
    if (subtitle != null) Text(
        subtitle, fontSize = 15.sp, color = c.textSecondary, maxLines = 1,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = (1f - t() * 3f).coerceIn(0f, 1f)
                translationY = centerY() + titleH / 2f - subtitleGapPx + 6.dp.toPx()
            },
    )
}

/**
 * Samsung's page title (recorded from Settings, One UI 8.5): the big title stays centred and full size, drifting up a
 * little and fading out over the first ~45% of the fold; a separate small title fades in beside the back arrow from
 * just after that (50–85%), on the button row just above the first card. Nothing slides sideways or resizes.
 */
@Composable
private fun FadingTitles(
    title: String, subtitle: String?, hasBack: Boolean, widthPx: Float, t: () -> Float,
    bigCenterY: () -> Float, smallCenterY: () -> Float, startExtra: Dp = 0.dp,
) {
    val c = OneUi.colors
    val density = LocalDensity.current
    val subtitleGapPx = with(density) { 18.dp.toPx() }
    val bigAlpha = { (1f - t() / 0.45f).coerceIn(0f, 1f) }
    // Starts right after the big one is gone (a short dark moment, not a long one) and is fully in before the end.
    val smallAlpha = { ((t() - 0.5f) / 0.35f).coerceIn(0f, 1f) }
    var titleH by remember { mutableIntStateOf(0) }
    val lift = { if (subtitle != null) subtitleGapPx else 0f }
    // Each fades on its own layer (a shared fading layer would clip them to its own small bounds).
    MovingTitle(title, hasBack, widthPx, { 0f }, { bigCenterY() - lift() }, startExtra = startExtra, alpha = bigAlpha) { titleH = it }
    if (subtitle != null) Text(
        subtitle, fontSize = 15.sp, color = c.textSecondary, maxLines = 1,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = bigAlpha(); translationY = bigCenterY() - lift() + titleH / 2f + 6.dp.toPx() },
    )
    MovingTitle(title, hasBack, widthPx, { 1f }, smallCenterY, startExtra = startExtra, alpha = smallAlpha)
}

@Composable
private fun MovingTitle(
    text: String, hasBack: Boolean, widthPx: Float, t: () -> Float, centerY: () -> Float, startExtra: Dp = 0.dp,
    alpha: () -> Float = { 1f }, onHeight: (Int) -> Unit = {},
) {
    val c = OneUi.colors
    val density = LocalDensity.current
    // Collapsed, the title sits where the toolbar title would: after the back arrow if there is one.
    val startPx = with(density) { ((if (hasBack) 58.dp else 26.dp) + startExtra).toPx() }
    val collapsedScale = 21f / 35f
    var size by remember { mutableStateOf(IntSize.Zero) }
    Text(
        text, fontSize = 35.sp, lineHeight = 41.sp, fontWeight = FontWeight.ExtraBold, color = c.text,
        maxLines = 1,
        modifier = Modifier
            .wrapContentSize(unbounded = true, align = Alignment.TopStart)
            .onSizeChanged { size = it; onHeight(it.height) }
            .graphicsLayer {
                val tt = t()
                val w = size.width.coerceAtLeast(1).toFloat()
                val fitExpanded = ((widthPx - 48.dp.toPx()) / w).coerceAtMost(1f)
                val fitCollapsed = ((widthPx - startPx - 64.dp.toPx()) / w).coerceAtMost(collapsedScale)
                val scale = lerpF(fitExpanded, fitCollapsed, tt)
                val cx = lerpF(widthPx / 2f, startPx + size.width * fitCollapsed / 2f, tt)
                scaleX = scale; scaleY = scale
                this.alpha = alpha()
                translationX = cx - size.width / 2f
                translationY = centerY() - size.height / 2f
            },
    )
}

@Composable
private fun Toolbar(
    title: String,
    onBack: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    /** Replaces the back button (selection mode's "All" check). */
    leading: (@Composable () -> Unit)? = null,
) {
    val c = OneUi.colors
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = statusTop)
            .height(ToolbarHeight)
            .padding(start = 4.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) leading()
        else if (onBack != null) {
            val backSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            var backLabel by remember { mutableStateOf(false) }
            val backView = LocalView.current
            Box(
                Modifier.size(52.dp).chipShadow(LocalToolbarChip.current, centredCircle(23.dp), c.isDark)
                    .combinedClickable(backSource, indication = null, onClick = onBack, hapticFeedbackEnabled = false, onLongClick = {
                        backView.sharpTick(); backLabel = true
                    }),
                contentAlignment = Alignment.Center,
            ) {
                if (backLabel) IconLabel(t(R.string.ui_navigate_up)) { backLabel = false }
                FrostBackground(Modifier.size(46.dp), CircleShape, LocalToolbarChip.current)
                // Press highlight the same 46 dp circle as the floating chip.
                Box(Modifier.size(46.dp).clip(CircleShape).indication(backSource, LocalIndication.current), contentAlignment = Alignment.Center) {
                    Icon(OneUiIcons.ArrowBack, t(R.string.ui_navigate_up), tint = c.text, modifier = Modifier.size(24.dp))
                }
            }
        } else Spacer(Modifier.width(20.dp))
        Text(
            title,
            fontSize = 21.sp, fontWeight = FontWeight.Bold, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 2.dp),
        )
        // One UI 8.5 (Reminder): the action buttons share one capsule chip once content scrolls under them.
        val chip = LocalToolbarChip.current
        var hasActions by remember { mutableStateOf(false) }
        val emptyRowPx = with(LocalDensity.current) { 12.dp.toPx() }
        Box(Modifier.height(48.dp).chipShadow({ if (hasActions) chip() else 0f }, CircleShape, c.isDark)) {
            // Only when there is at least one button (the row is just its 10 dp padding when empty).
            if (hasActions) FrostBackground(Modifier.matchParentSize(), CircleShape, chip)
            Row(
                Modifier
                    .height(48.dp)
                    .onSizeChanged { hasActions = it.width > emptyRowPx }
                    .padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.runtime.CompositionLocalProvider(LocalToolbarChip provides { 0f }, LocalToolbarSlot provides 38.dp) {
                    actions()
                }
            }
        }
    }
}

/** Width of a toolbar button: narrower inside the shared actions capsule. */
private val LocalToolbarSlot = androidx.compose.runtime.compositionLocalOf { 48.dp }

@Composable
fun BottomBarHost(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = OneUi.colors
    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        // In landscape a full-width button would stretch across the screen: keep bottom bars phone-width, centred.
        Box(Modifier.widthIn(max = 480.dp)) { content() }
    }
}

/**
 * One UI 9.5 style, our own addition (Wearable's cards stay flat; only its floating things are lit): every card lit
 * from above. A 0.86 dp rim (3 px at 560 dpi, as Wearable's floating pills): white 10 % along the top, fading to 3.5 %
 * down the sides within 24 dp and out to nothing over the last 24 dp. Dark mode only (a white rim vanishes on a
 * white card). Off (One UI 8.5) = flat, edgeless cards.
 */
val CardRims: Boolean get() = com.tools.app.ui.theme.UiStyle.nineFive
private val RimFade = 24.dp

/**
 * The trial rim on a card ([CardRims]), drawn over it inside its clip. For one row of a card made of several
 * ([cardList]): [first] and [last] say which of the card's edges this row has, so the rim only runs along those
 * and the sides join up from row to row.
 */
fun Modifier.cardRim(shape: Shape, first: Boolean = true, last: Boolean = true): Modifier = composed {
    if (!CardRims || !OneUi.colors.isDark) this else drawWithContent {
        drawContent()
        val w = 0.86.dp.toPx()
        // A row without the card's top or bottom edge draws its outline taller, so that edge falls outside its clip.
        val ext = 40.dp.toPx()
        val top = if (first) 0f else -ext
        val h = size.height + (if (first) 0f else ext) + (if (last) 0f else ext)
        val fade = (RimFade.toPx() / h).coerceAtMost(0.5f)
        val lit = Color.White.copy(alpha = 0.10f); val side = Color.White.copy(alpha = 0.035f)
        val stops = buildList {
            add(0f to if (first) lit else side)
            if (first) add(fade to side)
            if (last) { add(1f - fade to side); add(1f to Color.Transparent) } else add(1f to side)
        }.toTypedArray()
        val outline = shape.createOutline(androidx.compose.ui.geometry.Size(size.width - w, h - w), layoutDirection, this)
        translate(w / 2f, top + w / 2f) {
            drawOutline(outline, Brush.verticalGradient(*stops, startY = 0f, endY = h), style = androidx.compose.ui.graphics.drawscope.Stroke(w))
        }
    }
}

@Composable
fun RoundCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .padding(horizontal = CardMargin, vertical = CardGap / 2)
            .fillMaxWidth()
            .clip(OneUi.CardShape)
            .background(OneUi.colors.card)
            .cardRim(OneUi.CardShape),
        content = content,
    )
}

fun LazyListScope.card(key: Any, content: @Composable ColumnScope.() -> Unit) =
    item(key = key) { RoundCard(content = content) }

/**
 * Samsung's section labels sit close to their card (about 10 dp from the label's baseline to the card, Samsung Music
 * settings): the label takes 8 dp less room below, so the card's own top margin brings it that much nearer.
 */
fun Modifier.labelHugsCard(): Modifier = layout { m, cs ->
    val p = m.measure(cs)
    layout(p.width, (p.height - SectionLabelPull.roundToPx()).coerceAtLeast(0)) { p.placeRelative(0, 0) }
}
private val SectionLabelPull = 8.dp

fun LazyListScope.sectionLabel(text: String, key: Any = "label-$text", trailing: (@Composable () -> Unit)? = null) =
    item(key = key) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 20.dp, top = 14.dp, bottom = 0.dp).labelHugsCard(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = OneUi.colors.textSecondary, modifier = Modifier.weight(1f))
            // A trailing button (Select all) is taller than the label; it overhangs instead of pushing the card away,
            // so every label sits the same distance from its card.
            if (trailing != null) Box(Modifier.height(18.dp), contentAlignment = Alignment.CenterEnd) {
                Box(Modifier.wrapContentHeight(unbounded = true)) { trailing() }
            }
        }
    }

/** Explanatory text placed between cards, as Samsung does under its master switches. */
fun LazyListScope.description(text: String, key: Any = "desc-${text.hashCode()}") = item(key = key) {
    Text(
        text, fontSize = 14.sp, lineHeight = 20.sp, color = OneUi.colors.textSecondary,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
    )
}

/** A list of rows rendered as one rounded card with inset dividers: the One UI grouped list. */
fun <T> LazyListScope.cardList(
    items: List<T>,
    key: (T) -> Any,
    dividerStart: Dp = DividerInset,
    row: @Composable (item: T) -> Unit,
) = itemsIndexed(items, key = { _, it -> key(it) }) { i, item ->
    val first = i == 0
    val last = i == items.lastIndex
    val r = OneUi.CardRadius
    val shape = RoundedCornerShape(
        topStart = if (first) r else 0.dp, topEnd = if (first) r else 0.dp,
        bottomStart = if (last) r else 0.dp, bottomEnd = if (last) r else 0.dp,
    )
    Column(
        Modifier
            .padding(start = CardMargin, end = CardMargin, top = if (first) CardGap / 2 else 0.dp, bottom = if (last) CardGap / 2 else 0.dp)
            .clip(shape)
            .background(OneUi.colors.card)
            .cardRim(shape, first, last),
    ) {
        row(item)
        if (!last) HorizontalDivider(Modifier.padding(start = dividerStart, end = DividerInset), 1.dp, OneUi.colors.divider)
    }
}

/** Samsung's row divider, for rows placed by hand inside one [card] (cardList adds these itself). */
@Composable
fun CardDivider(start: Dp = 16.dp) =
    HorizontalDivider(Modifier.padding(start = start, end = 16.dp), 1.dp, OneUi.colors.divider)

/** Divider start for rows that have a 28dp icon circle. */
val IconRowDivider = 62.dp

@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    summaryColor: Color? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    dimmed: Boolean = false,
    /** Long press (e.g. to start selecting). */
    onLongClick: (() -> Unit)? = null,
    /** false: [leading] brings its own gap (e.g. a selection check that slides in). */
    leadingGap: Boolean = true,
    /** Settings' press: the row's icon and text shrink slightly while the highlight fills the row. */
    shrinkOnPress: Boolean = true,
    /** [leading] is a cover or thumbnail: the row's top and bottom gaps match its left one, so it sits evenly inset. */
    leadingMedia: Boolean = false,
) {
    val c = OneUi.colors
    val source = remember { MutableInteractionSource() }
    val scale by pressScale(source, shrinkOnPress)
    Row(
        modifier
            .fillMaxWidth()
            // The press highlight is a rounded card of its own, 5 dp inside the row (like the ⋮ menu's items), with
            // corners concentric with the card's; the padding inside shrinks by the same 5 dp so nothing moves.
            .padding(RowHighlightInset)
            .then(if (SamsungCardPress) Modifier else Modifier.clip(RoundedCornerShape(OneUi.CardRadius - RowHighlightInset)))
            .then(
                if (onLongClick != null) Modifier.combinedClickable(source, rowIndication(), enabled = enabled, onClick = { onClick?.invoke() }, onLongClick = onLongClick)
                else if (onClick != null) Modifier.clickable(source, rowIndication(), enabled = enabled, onClick = onClick) else Modifier,
            )
            .heightIn(min = 56.dp - RowHighlightInset * 2)
            .padding(horizontal = RowPadding - RowHighlightInset, vertical = (if (leadingMedia) RowPadding else 15.dp) - RowHighlightInset)
            // After clickable, so only the content scales and the press highlight keeps the row's full size.
            .graphicsLayer { alpha = if (dimmed || !enabled) 0.45f else 1f; scaleX = scale; scaleY = scale },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            if (leadingGap) Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            // One line, as the One UI guidelines ask of list titles; the summary below may run longer.
            Text(title, fontSize = 15.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (summary != null) {
                Text(
                    summary, fontSize = 13.sp, lineHeight = 17.sp, color = summaryColor ?: c.textSecondary,
                    maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            CompositionLocalProvider(LocalRowToggle provides if (enabled) onClick else null) { trailing() }
        }
    }
}

/**
 * Samsung Settings' press: while a row is held its content eases to 99.2 % around the row's centre (measured: the
 * icon moves 5 px and the text 3 px inwards on the S24 Ultra), in about 200 ms, and back over 250 ms on release.
 * A ⋮ menu's items shrink further ([to] 0.961: Clock's "Edit preset timers" goes from 461 to 443 px wide).
 */
@Composable
internal fun pressScale(source: androidx.compose.foundation.interaction.InteractionSource, enabled: Boolean = true, to: Float = 0.992f): State<Float> {
    val pressed by source.collectIsPressedAsState()
    val on = pressed && enabled
    return animateFloatAsState(if (on) to else 1f, tween(if (on) 200 else 250, easing = OneUiEasing), label = "pressScale")
}

/** Filled circle with a white glyph, as in Samsung Settings' main list. */
@Composable
fun ColorIcon(icon: ImageVector, color: Color, size: Dp = 28.dp, glyph: Float = 0.62f) {
    Box(Modifier.size(size).background(color, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * glyph))
    }
}

@Composable
fun IconBadge(icon: ImageVector) {
    val c = OneUi.colors
    Box(Modifier.size(40.dp).background(c.accentContainer, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = c.accent, modifier = Modifier.size(22.dp))
    }
}

/** The "On / Off" card at the top of Samsung feature pages (e.g. Battery protection). */
@Composable
fun MasterSwitchCard(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true, onText: String = t(R.string.ui_on), offText: String = t(R.string.ui_off)) {
    val c = OneUi.colors
    val source = remember { MutableInteractionSource() }
    val scale by pressScale(source, enabled)
    Box(
        Modifier
            .padding(horizontal = CardMargin, vertical = CardGap / 2)
            .fillMaxWidth()
            // One UI 8.5 (Settings › All files access): a 56 dp pill, not a card.
            .clip(CircleShape)
            .background(c.card)
            .cardRim(CircleShape),
    ) {
        // Like a Settings row: the highlight is the same pill 5 dp inside, and the text and switch shrink a touch.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(RowHighlightInset)
                .clip(CircleShape)
                .toggleable(checked, source, rowIndication(), enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
                .heightIn(min = 56.dp - RowHighlightInset * 2)
                .padding(start = RowPadding - RowHighlightInset, end = 18.dp - RowHighlightInset, top = 8.dp - RowHighlightInset, bottom = 8.dp - RowHighlightInset)
                .graphicsLayer { alpha = if (enabled) 1f else 0.45f; scaleX = scale; scaleY = scale },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (checked) onText else offText,
                fontSize = 18.sp, fontWeight = FontWeight.Bold,
                color = if (checked) c.accent else c.text, modifier = Modifier.weight(1f),
            )
            CompositionLocalProvider(LocalRowToggle provides if (enabled) ({ onCheckedChange(!checked) }) else null) { OneUiSwitch(checked) }
        }
    }
}

/**
 * A row's own click, for a [OneUiSwitch] inside it that has no handler of its own: pressing the switch itself then
 * gets Samsung's switch press (halo, smaller thumb) instead of the row's highlight, and does the same thing.
 */
val LocalRowToggle = androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
fun OneUiSwitch(checked: Boolean, modifier: Modifier = Modifier, onCheckedChange: ((Boolean) -> Unit)? = null) {
    val c = OneUi.colors
    // Samsung: 32 x 20 dp track, 16 dp white thumb inset 2 dp.
    val pos = animateFloatAsState(if (checked) 1f else 0f, tween(240, easing = OneUiEasing), label = "switch")
    val track by animateColorAsState(if (checked) c.accent else c.switchOff, tween(200), label = "track")
    // One UI Settings' switch vibration on every flip, whether the switch or its row was tapped. Not when the page
    // first shows or its saved state is still loading in.
    val view = LocalView.current
    val since = remember { android.os.SystemClock.elapsedRealtime() }
    var last by remember { mutableStateOf(checked) }
    LaunchedEffect(checked) {
        if (checked != last && android.os.SystemClock.elapsedRealtime() - since > 600) view.switchTick()
        last = checked
    }
    // Settings' switch press (recorded on the NFC switch): while held, the thumb shrinks to about 80 %; on release it
    // slides over and grows back, ringed by Samsung's halo (a 28 dp disc behind the thumb) while held.
    val rowToggle = LocalRowToggle.current
    val toggle: ((Boolean) -> Unit)? = onCheckedChange ?: rowToggle?.let { r -> { _: Boolean -> r() } }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 150 else 250, easing = OneUiEasing), label = "switchPress")
    val halo = if (c.isDark) Color.White.copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.1f)
    Box(
        modifier
            .size(width = 32.dp, height = 20.dp)
            .then(
                if (toggle != null) Modifier.toggleable(checked, source, indication = null, role = Role.Switch, onValueChange = toggle)
                else Modifier
            )
            .drawBehind {
                val r = size.height / 2f
                drawRoundRect(track, cornerRadius = androidx.compose.ui.geometry.CornerRadius(r))
                val inset = 2.dp.toPx()
                val thumbR = (size.height - inset * 2) / 2f
                val cx = inset + thumbR + (size.width - inset * 2 - thumbR * 2) * pos.value
                val center = androidx.compose.ui.geometry.Offset(cx, size.height / 2f)
                if (press > 0f) drawCircle(halo.copy(alpha = halo.alpha * press), radius = 14.dp.toPx(), center = center)
                drawCircle(Color.White, radius = thumbR * (1f - 0.2f * press), center = center)
            },
    )
}

/**
 * One UI's selection check, measured from Reminder (120 fps recording): the outline gives way to a blue disc that
 * fades in within ~50 ms while growing from 85 %, and the grey tick draws itself left to right in ~190 ms, short arm
 * first. Unchecking retracts the tick right to left
 * (~100 ms), then the disc fades back into the outline.
 */
@Composable
fun RoundCheck(
    checked: Boolean,
    modifier: Modifier = Modifier,
    /** Draw the tick as if the disc were this size (the toolbar's bigger All check keeps the rows' tick size). */
    tickFor: Dp? = null,
) {
    val c = OneUi.colors
    val fill = remember { androidx.compose.animation.core.Animatable(if (checked) 1f else 0f) }
    val grow = remember { androidx.compose.animation.core.Animatable(1f) }
    val tick = remember { androidx.compose.animation.core.Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked) {
        if (checked) {
            if (fill.value == 0f) grow.snapTo(0.85f)
            launch { fill.animateTo(1f, tween(60)) }
            launch { grow.animateTo(1f, tween(260, easing = OneUiEasing)) }
            tick.animateTo(1f, tween(190, delayMillis = 15, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
        } else {
            tick.animateTo(0f, tween(100, easing = androidx.compose.animation.core.FastOutLinearInEasing))
            fill.animateTo(0f, tween(80))
        }
    }
    val ring = c.textSecondary.copy(alpha = 0.7f)
    // Solid, in the card's own resting grey (what the card shows unpressed; white in light mode): our cards are
    // see-through, so a cutout showed the dark page behind them instead.
    val tickColor = c.card.compositeOver(c.background)
    Box(
        modifier
            .size(20.dp)
            .drawBehind {
                val d = size.minDimension
                val r = d / 2f
                val stroke = 1.3.dp.toPx()
                val f = fill.value
                // The outline is gone by the time the disc is half in (Reminder drops it at once when checking).
                val ringA = if (checked) (1f - f * 2f).coerceAtLeast(0f) else 1f - f
                if (ringA > 0f) drawCircle(ring.copy(alpha = ring.alpha * ringA), r - stroke / 2f, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                if (f <= 0f) return@drawBehind
                drawCircle(c.accent.copy(alpha = c.accent.alpha * f), r * grow.value)
                val k = tick.value
                if (k <= 0f) return@drawBehind
                // Reminder's tick, as fractions of the disc's diameter from its centre.
                val s = (tickFor?.toPx() ?: d) * grow.value
                val o = center
                fun pt(x: Float, y: Float) = Offset(o.x + x * s, o.y + y * s)
                val start = pt(-0.256f, -0.05f); val corner = pt(-0.05f, 0.147f); val end = pt(0.254f, -0.139f)
                val a = (corner - start).getDistance(); val b = (end - corner).getDistance()
                val drawn = k * (a + b)
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(start.x, start.y)
                    if (drawn <= a) {
                        val q = start + (corner - start) * (drawn / a); lineTo(q.x, q.y)
                    } else {
                        lineTo(corner.x, corner.y)
                        val q = corner + (end - corner) * ((drawn - a) / b); lineTo(q.x, q.y)
                    }
                }
                drawPath(
                    path, tickColor,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = s * 0.089f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round,
                    ),
                )
            },
    )
}

@Composable
fun RadioDot(selected: Boolean, tinted: Boolean = false) {
    val c = OneUi.colors
    // tinted: the ring keeps the accent when not selected too (the Color palette popup shows every choice's colour).
    val ring by animateColorAsState(if (selected || tinted) c.accent else c.textSecondary.copy(alpha = 0.7f), tween(180), label = "radioRing")
    Box(
        Modifier.size(20.dp).border(if (selected) 1.6.dp else 1.3.dp, ring, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(11.dp).background(c.accent, CircleShape))
    }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tonal: Boolean = false,
    icon: ImageVector? = null,
    // One UI's buttons are compact: 44 dp, not Material's tall 52.
    height: Dp = 44.dp,
) {
    val c = OneUi.colors
    val bg by animateColorAsState(if (tonal) c.tonal else c.accent, label = "pillBg")
    val fg = if (tonal) c.text else c.onAccent
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, tween(if (pressed) 90 else 260, easing = OneUiEasing), label = "pillScale")
    Row(
        modifier
            .height(height)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(bg)
            .clickable(source, LocalIndication.current, enabled = enabled, onClick = onClick)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .padding(horizontal = 22.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1)
    }
}

/** Small rounded chip, like Samsung's date / filter pills. */
@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, horizontalPadding: Dp = 16.dp, popup: Boolean = false) {
    val c = OneUi.colors
    // In popups the unselected grey is the search pill's (tonal looks purple on the frosted card).
    val bg by animateColorAsState(if (selected) c.accent else if (popup) pillColor(c.isDark) else c.tonal, tween(220), label = "chip")
    Box(
        modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (selected) c.onAccent else c.text, maxLines = 1, softWrap = false)
    }
}

/**
 * A choice between a few options that changes nothing else on the page: File converter's resolution buttons, in a row
 * that scrolls sideways if it runs out of room. (Tabs are kept for choices that switch what's shown under them.)
 */
@Composable
fun ChoiceChips(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, popup: Boolean = false) {
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, o -> Chip(o, i == selected, { onSelect(i) }, popup = popup) }
    }
}

/**
 * The ✕ beside a chosen file (File converter's): removes it from the list. Holding it says what it does.
 * The one remove button for lists of picked files across the tools.
 */
@Composable
fun RemoveButton(description: String, onClick: () -> Unit) {
    var label by remember { mutableStateOf(false) }
    val view = LocalView.current
    Box(
        Modifier.size(36.dp).clip(CircleShape).combinedClickable(onClick = onClick, hapticFeedbackEnabled = false, onLongClick = {
            view.sharpTick(); label = true
        }),
        contentAlignment = Alignment.Center,
    ) {
        if (label) IconLabel(description) { label = false }
        Icon(OneUiIcons.Close, description, tint = OneUi.colors.textSecondary, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun ToolbarIcon(icon: ImageVector, description: String, onClick: () -> Unit) = ToolbarIcon(icon, description, 24.dp, onClick)

/** [ToolbarIcon] with the glyph drawn at [iconSize] (About's slightly smaller ⓘ). */
@Composable
fun ToolbarIcon(icon: ImageVector, description: String, iconSize: Dp, onClick: () -> Unit) = ToolbarIcon(icon, description, iconSize, true, onClick)

/** [ToolbarIcon] that greys out (and ignores taps) while [enabled] is false, like Gallery's undo / redo. */
@Composable
fun ToolbarIcon(icon: ImageVector, description: String, iconSize: Dp, enabled: Boolean, onClick: () -> Unit) {
    val slot = LocalToolbarSlot.current
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    var label by remember { mutableStateOf(false) }
    val view = LocalView.current
    Box(
        Modifier.size(width = slot, height = 48.dp).chipShadow(LocalToolbarChip.current, centredCircle(23.dp), OneUi.colors.isDark)
            .toolbarChip(LocalToolbarChip.current, chipColor(OneUi.colors.isDark), 23.dp)
            .combinedClickable(source, indication = null, onClick = { if (enabled) onClick() }, hapticFeedbackEnabled = false, onLongClick = {
                view.sharpTick(); label = true
            }),
        contentAlignment = Alignment.Center,
    ) {
        if (label) IconLabel(description) { label = false }
        // The press highlight matches the floating chip: inside the shared capsule, a circle as tall as the capsule
        // (48 dp, wider than the 38 dp slot, so the end buttons reach the capsule's ends); on its own, the 46 dp chip.
        Box(
            Modifier.requiredSize(if (slot < 48.dp) 48.dp else 46.dp).clip(CircleShape).indication(source, LocalIndication.current),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, description, tint = OneUi.colors.text.copy(alpha = if (enabled) 1f else 0.35f), modifier = Modifier.size(iconSize))
        }
    }
}

@Composable
fun ThinProgress(progress: Float, modifier: Modifier = Modifier, color: Color = OneUi.colors.accent, height: Dp = 4.dp) {
    val c = OneUi.colors
    val p by animateFloatAsState(progress, label = "progress")
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(c.sliderTrack)) {
        Box(Modifier.fillMaxWidth(p.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(color))
    }
}

/** A thin bar with a short segment gliding across it, for waits with no known progress. */
@Composable
fun ThinProgressIndeterminate(modifier: Modifier = Modifier, color: Color = OneUi.colors.accent, height: Dp = 4.dp) {
    val c = OneUi.colors
    val t by androidx.compose.animation.core.rememberInfiniteTransition(label = "thinIndeterminate").animateFloat(
        0f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(1300, easing = OneUiEasing)), label = "slide",
    )
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(c.sliderTrack).drawBehind {
        val seg = size.width * 0.32f
        val x = -seg + (size.width + seg) * t
        drawRoundRect(color, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Size(seg, size.height),
            androidx.compose.ui.geometry.CornerRadius(size.height / 2f))
    })
}

/**
 * One UI's loading animation (Samsung's sesl_progress, rebuilt from its own timings and curves): four gradient dots on a
 * circle, spinning two turns every 2 s. Each cycle they draw in to the centre while the group swells to twice its size
 * and fades to 45 %, then spring back out and rest. With [progress] it's a ring filling clockwise from the top instead.
 */
@Composable
fun OneUiSpinner(
    modifier: Modifier = Modifier,
    color: Color = OneUi.colors.accent,
    strokeWidth: Dp = 3.dp,
    trackColor: Color = color.copy(alpha = 0.16f),
    progress: (() -> Float)? = null,
) {
    if (progress != null) {
        androidx.compose.foundation.Canvas(modifier.size(40.dp)) {
            val w = strokeWidth.toPx()
            val box = androidx.compose.ui.geometry.Size(size.minDimension - w, size.minDimension - w)
            val tl = androidx.compose.ui.geometry.Offset((size.width - box.width) / 2f, (size.height - box.height) / 2f)
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawArc(trackColor, 0f, 360f, false, tl, box, style = stroke)
            drawArc(color, -90f, 360f * progress().coerceIn(0f, 1f), false, tl, box, style = stroke)
        }
        return
    }
    val time = androidx.compose.animation.core.rememberInfiniteTransition(label = "seslProgress").animateFloat(
        0f, 2000f, androidx.compose.animation.core.infiniteRepeatable(tween(2000, easing = androidx.compose.animation.core.LinearEasing)), label = "t",
    )
    androidx.compose.foundation.Canvas(modifier.size(40.dp)) {
        val t = time.value
        val f = SeslDots.frame(t)
        // Samsung's art is 240 units across (shown at 0.4 × in a 96-unit box); scale that to this canvas.
        val unit = size.minDimension / 240f
        val c = center
        rotate(720f * t / 2000f, c) {
            SeslDots.dots.forEachIndexed { i, colours ->
                val angle = Math.toRadians(180.0 + 90.0 * i)   // left, top, right, bottom
                val dist = f.distance * f.scale * unit
                val dot = androidx.compose.ui.geometry.Offset(c.x + dist * kotlin.math.cos(angle).toFloat(), c.y + dist * kotlin.math.sin(angle).toFloat())
                val r = 28f * 0.95f * f.scale * unit
                drawCircle(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        *colours, start = dot - androidx.compose.ui.geometry.Offset(r, r), end = dot + androidx.compose.ui.geometry.Offset(r, r),
                    ),
                    radius = r, center = dot, alpha = f.alpha,
                )
            }
        }
    }
}

/** Timings, curves and colours from Samsung's sesl_progress animated vector. */
private object SeslDots {
    class Frame(val distance: Float, val scale: Float, val alpha: Float)

    private val inward = androidx.compose.animation.core.CubicBezierEasing(0.497f, 0f, 0.833f, 0.571f)
    private val gather = androidx.compose.animation.core.CubicBezierEasing(0.344f, 0.83f, 0.605f, 1f)
    private val outward = androidx.compose.animation.core.CubicBezierEasing(0.117f, 0.126f, 0.312f, 1f)
    private val swell = androidx.compose.animation.core.CubicBezierEasing(0.499f, 0f, 0.765f, 1f)
    private val shrink = androidx.compose.animation.core.CubicBezierEasing(0.091f, 0f, 0f, 1f)
    private val fade = androidx.compose.animation.core.CubicBezierEasing(0.497f, 0.763f, 0.605f, 1f)

    private fun bez(p0: Float, p1: Float, p2: Float, p3: Float, u: Float): Float {
        val v = 1 - u
        return v * v * v * p0 + 3 * v * v * u * p1 + 3 * v * u * u * p2 + u * u * u * p3
    }

    /** A dot's left edge along its path (Samsung's x for the left dot); its centre is 28.25 further, the middle at 120. */
    fun frame(t: Float): Frame {
        val edge: Float; val scale: Float; val alpha: Float
        when {
            t < 633f -> { edge = bez(7.75f, 15.083f, 38.583f, 51.75f, inward.transform(t / 633f)); scale = 1f; alpha = 1f }
            t < 1099f -> {
                val u = (t - 633f) / 466f
                edge = bez(51.75f, 64.917f, 94.083f, 86.75f, gather.transform(u))
                scale = 1f + swell.transform(u); alpha = 1f - 0.55f * fade.transform(u)
            }
            t < 1799f -> {
                val u = (t - 1099f) / 700f
                edge = bez(86.75f, 79.417f, 20.917f, 7.75f, outward.transform(u))
                scale = 2f - shrink.transform(u); alpha = 0.45f + 0.55f * fade.transform(u)
            }
            else -> { edge = 7.75f; scale = 1f; alpha = 1f }
        }
        return Frame(120f - (edge + 28.25f), scale, alpha)
    }

    /** Each dot's gradient (left, top, right, bottom), Samsung's green-teal-blue. */
    val dots: List<Array<Pair<Float, Color>>> = listOf(
        arrayOf(0f to Color(0xE63DCC87), 0.25f to Color(0xE63BA3C3), 0.5f to Color(0xE6387AFF), 0.806f to Color(0xB7398AE8), 1f to Color(0x993BA3C3)),
        arrayOf(0f to Color(0x993BA3C3), 0.612f to Color(0x993CB3AC), 1f to Color(0x993DCC87)),
        arrayOf(0f to Color(0x99387AFF), 0.612f to Color(0xC83A92DB), 1f to Color(0xE63CB9A2)),
        arrayOf(0f to Color(0xE63DCC87), 0.612f to Color(0xE63DC591), 1f to Color(0xE63CB9A2)),
    )
}

private val SliderIdleTrack = 14.dp
private val SliderHeldTrack = 22.dp
private val SliderThumb = 22.dp
private val SliderRing = 2.dp
private val SliderTouchHeight = 40.dp

/** Draws the morphing One UI 8 track: [fillStart]..[fillEnd] (px) accent fill clipped to the rounded track. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSeekTrack(
    trackH: Float, trackColor: Color, fillColor: Color, fillStart: Float, fillEnd: Float,
) {
    val top = (size.height - trackH) / 2f
    val shape = androidx.compose.ui.graphics.Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                androidx.compose.ui.geometry.Rect(0f, top, size.width, top + trackH),
                androidx.compose.ui.geometry.CornerRadius(trackH / 2f),
            )
        )
    }
    drawPath(shape, trackColor)
    if (fillEnd > fillStart) clipPath(shape) {
        drawRect(fillColor, androidx.compose.ui.geometry.Offset(fillStart, top), androidx.compose.ui.geometry.Size(fillEnd - fillStart, trackH))
    }
}

/** Ring thumb: page-background fill with an accent ring; [scale] 0 collapses it away. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSeekThumb(cx: Float, scale: Float, fill: Color, ring: Color) {
    if (scale <= 0.01f) return
    val r = SliderThumb.toPx() / 2f * scale
    val w = SliderRing.toPx() * scale
    drawCircle(fill, r, androidx.compose.ui.geometry.Offset(cx, size.height / 2f))
    drawCircle(ring, r - w / 2f, androidx.compose.ui.geometry.Offset(cx, size.height / 2f), style = androidx.compose.ui.graphics.drawscope.Stroke(w))
}

/**
 * One UI 8 morphing seek bar. Idle: 14 dp track with a ringed 22 dp thumb. While touched the thumb
 * collapses and the track thickens to 22 dp, so the fill reads as a solid level bar.
 */
@Composable
fun OneUiSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: () -> Unit = {},
) {
    val c = OneUi.colors
    var widthPx by remember { mutableIntStateOf(1) }
    val onChange by rememberUpdatedState(onValueChange)
    val onFinish by rememberUpdatedState(onValueChangeFinished)
    val span = valueRange.endInclusive - valueRange.start
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    var held by remember { mutableStateOf(false) }
    val morph = animateFloatAsState(if (held) 1f else 0f, tween(200, easing = OneUiEasing), label = "morph")
    Box(
        modifier
            .fillMaxWidth()
            .height(SliderTouchHeight)
            .onSizeChanged { widthPx = it.width }
            .pointerInput(valueRange) {
                val thumbPx = SliderThumb.toPx()
                fun toValue(x: Float) =
                    valueRange.start + ((x - thumbPx / 2) / (widthPx - thumbPx)).coerceIn(0f, 1f) * span
                awaitEachGesture {
                    val down = awaitFirstDown()
                    held = true
                    onChange(toValue(down.position.x))
                    horizontalDrag(down.id) { change ->
                        change.consume()
                        onChange(toValue(change.position.x))
                    }
                    held = false
                    onFinish()
                }
            }
            .drawBehind {
                val m = morph.value
                val trackH = (SliderIdleTrack.toPx() + (SliderHeldTrack - SliderIdleTrack).toPx() * m)
                val half = SliderThumb.toPx() / 2f
                // At rest the thumb sits inside the track's ends; while held it's hidden and the fill runs from the very
                // start to the very end, so 0 and the maximum look empty and full.
                val cx = lerpF(half + (size.width - 2 * half) * fraction, size.width * fraction, m)
                drawSeekTrack(trackH, c.sliderTrack, c.accent, 0f, cx)
                drawSeekThumb(cx, 1f - m, if (c.isDark) c.background else Color.White, c.accent)
            },
    )
}

/** Two- or three-way pill switcher; the selection pill glides between options like One UI's tabs. */
@Composable
fun SegmentedControl(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, popup: Boolean = false) {
    val c = OneUi.colors
    // The track is the option chips' grey (Compressor's High / Balanced / Small); the selected tab takes the lighter
    // grey those chips show while held (the press highlight). No outline. In popups the track takes the search pill's grey (tonal looks purple there).
    BoxWithConstraints(
        modifier.fillMaxWidth().height(42.dp).clip(CircleShape)
            .background(if (popup) pillColor(c.isDark) else c.tonal)
            .padding(3.dp),
    ) {
        val segment = maxWidth / options.size
        val x by androidx.compose.animation.core.animateDpAsState(segment * selected, tween(320, easing = OneUiEasing), label = "segment")
        Box(
            Modifier.offset(x = x).width(segment).fillMaxHeight()
                .background(if (c.isDark) Color(0x1FFFFFFF) else Color(0x14000000), CircleShape),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, label ->
                val sel = i == selected
                // No press highlight of its own: the sliding pill is the only highlight (two looked doubled).
                // A pressed label just dims, like Samsung's segmented buttons.
                val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                val pressed by press.collectIsPressedAsState()
                val dim by androidx.compose.animation.core.animateFloatAsState(if (pressed) 0.55f else 1f, tween(120), label = "press")
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable(press, indication = null) { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold,
                        color = if (sel) c.text else c.textSecondary, modifier = Modifier.graphicsLayer { alpha = dim },
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, summary: String, action: String, onAction: () -> Unit, modifier: Modifier = Modifier) =
    EmptyState(icon, null, title, summary, action, onAction, modifier)

/** Empty state headed by the tool's own Home icon ([color] = its Home circle color). */
@Composable
fun EmptyState(
    icon: ImageVector, color: Color?, title: String, summary: String, action: String, onAction: () -> Unit,
    modifier: Modifier = Modifier,
    /** An optional second choice, shown as a matching tonal button beside the main one. */
    secondary: Pair<String, () -> Unit>? = null,
    /** More choices under [secondary], stacked the same way (Compressor's photos / video / audio). */
    more: List<Pair<String, () -> Unit>> = emptyList(),
) {
    val c = OneUi.colors
    Column(modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        // Tool pages don't repeat the Home screen's coloured tool icons; only plain icons (errors) show here.
        if (color == null) Box(Modifier.size(84.dp).background(c.accentContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.accent, modifier = Modifier.size(40.dp))
        }
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c.text, modifier = Modifier.padding(top = 20.dp), textAlign = TextAlign.Center)
        Text(summary, fontSize = 15.sp, color = c.textSecondary, modifier = Modifier.padding(top = 6.dp, bottom = 24.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        // Every start page's buttons are the same width as Print's (250 dp), one button or two, also in landscape.
        Column(Modifier.widthIn(max = 250.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(action, onClick = onAction, modifier = Modifier.fillMaxWidth())
            if (secondary != null) PillButton(secondary.first, onClick = secondary.second, tonal = true, modifier = Modifier.fillMaxWidth())
            more.forEach { (label, go) -> PillButton(label, onClick = go, tonal = true, modifier = Modifier.fillMaxWidth()) }
        }
    }
}

fun formatDuration(seconds: Int): String {
    val h = seconds / 3600; val m = (seconds % 3600) / 60; val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun formatTotal(seconds: Int): String {
    val h = seconds / 3600; val m = (seconds % 3600) / 60
    return if (h > 0) t(R.string.ui_h_min, h, m) else if (m > 0) t(R.string.ui_min, m) else t(R.string.ui_sec, seconds)
}

/**
 * One UI "More options" button. The menu is a frosted card that grows from the top-right corner;
 * each item is its own rounded pill. Samsung keeps cross-window blur to itself, so the frost comes
 * from a snapshot of the screen taken as the menu opens, blurred under a translucent tint (the page
 * behind can't change while the menu is open, so it looks identical to a live blur).
 */
/** An icon button in a ⋮ menu's bottom row (Samsung Notes: favourite, lock, share, print, delete). */
class MenuIcon(val icon: ImageVector, val label: String, val action: () -> Unit)

@Composable
fun OverflowMenu(
    items: List<Pair<String, () -> Unit>>,
    /** Samsung Notes' row of icon buttons along the menu's bottom, under a dashed line; it stays put while items scroll. */
    icons: List<MenuIcon> = emptyList(),
) {
    val c = OneUi.colors
    var open by remember { mutableStateOf(false) }
    var backdrop by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var anchor by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val view = LocalView.current
    Box(Modifier.onGloballyPositioned { anchor = it.boundsInWindow() }) {
        ToolbarIcon(OneUiIcons.More, t(R.string.ui_more_options)) {
            val window = view.context.findActivityWindow()
            if (window == null || view.width == 0 || android.os.Build.VERSION.SDK_INT < 31) { backdrop = null; open = true; return@ToolbarIcon }
            val bmp = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
            // No surface yet (the window is still starting): open without the frosted backdrop.
            try {
                android.view.PixelCopy.request(window, bmp, { r ->
                    backdrop = if (r == android.view.PixelCopy.SUCCESS) bmp.asImageBitmap() else null
                    open = true
                }, android.os.Handler(android.os.Looper.getMainLooper()))
            } catch (e: IllegalArgumentException) { backdrop = null; open = true }
        }
    }
    if (!open) return
    val density = LocalDensity.current
    val shape = RoundedCornerShape(24.dp)
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { open = false; backdrop = null },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
        SideEffect {
            window ?: return@SideEffect
            window.setGravity(android.view.Gravity.TOP or android.view.Gravity.END)
            window.setLayout(android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
            // Place it in the app window's coordinates (a dialog is laid out in its parent's frame, also in a
            // pop-up window). A dialog window is normally kept clear of the system bars and the camera cutout,
            // which shifted it in landscape (side navigation bar / cutout), so opt out of both.
            val screenW = view.rootView.width
            val anchorRight = anchor.right
            // On a short (landscape) screen, start higher so at least a few items fit; the rest scroll.
            val anchorTop = anchor.top.coerceAtMost(view.rootView.height - with(density) { 220.dp.toPx() }).coerceAtLeast(0f)
            window.attributes = window.attributes.apply {
                x = (screenW - anchorRight).toInt().coerceAtLeast(0) - with(density) { 10.dp.roundToPx() }
                y = anchorTop.toInt() - with(density) { 12.dp.roundToPx() }
                flags = flags or android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                dimAmount = 0f
                layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                if (android.os.Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
            }
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
            window.setWindowAnimations(com.tools.app.R.style.OneUiMenuAnimation)
        }
        var onScreen by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        val snap = backdrop
        Box(
            Modifier
                .padding(16.dp) // room for the shadow, so the window's edge doesn't cut it off
                .shadow(
                    16.dp, shape,
                    ambientColor = Color.Black.copy(alpha = if (OneUi.colors.isDark) 0.7f else 0.4f),
                    spotColor = Color.Black.copy(alpha = if (OneUi.colors.isDark) 0.9f else 0.5f),
                )
                .clip(shape)
                // Home's tab bar and search bar outline.
                .hairline(shape)
                .onGloballyPositioned { onScreen = it.positionOnScreen() },
        ) {
            if (snap != null) {
                // The page behind this card, blurred; the card's own screen position lines the snapshot up.
                androidx.compose.foundation.Canvas(
                    Modifier.matchParentSize().blur(28.dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Rectangle),
                ) {
                    val origin = view.locationOnScreen()
                    drawImage(snap, topLeft = androidx.compose.ui.geometry.Offset(origin.x - onScreen.x, origin.y - onScreen.y))
                }
            }
            // Never taller than the space below the button: long menus (the PDF reader's) scroll in landscape.
            val rootH = view.rootView.height
            val maxH = with(density) {
                (rootH - anchor.top.coerceAtMost(rootH - 220.dp.toPx()).coerceAtLeast(0f)).toDp() - 36.dp
            }
            // A long menu that scrolls fades at its top and bottom, like the popups' lists (the card itself doesn't).
            val menuScroll = androidx.compose.foundation.rememberScrollState()
            // The floating buttons' and tab bar's frost (menuTint), over the blurred page.
            Box(Modifier.background(if (snap != null) menuTint(c.popup, c.isDark) else c.popup)) {
            Column(
                Modifier
                    .heightIn(max = maxH)
                    .widthIn(min = if (icons.isEmpty()) 150.dp else 48.dp * icons.size + 20.dp)
                    .width(androidx.compose.foundation.layout.IntrinsicSize.Max),
            ) {
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .fadingEdges(menuScroll)
                    .verticalScroll(menuScroll)
                    // Samsung: no inset, so the first and last items' highlights reach the menu's rounded corners.
                    .padding(if (SamsungMenuPress) 0.dp else 5.dp)
                    .fillMaxWidth(),
            ) {
                items.forEachIndexed { i, (label, action) ->
                    val source = remember { MutableInteractionSource() }
                    val scale by pressScale(source, to = 0.961f)
                    // The 5 dp the menu no longer pads goes to its end items, so the text sits where it did.
                    val edge = if (SamsungMenuPress) 5.dp else 0.dp
                    Text(
                        label, fontSize = 15.5.sp, fontWeight = FontWeight.Medium, color = c.text,
                        maxLines = 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 51.dp + (if (i == 0) edge else 0.dp) + (if (i == items.lastIndex) edge else 0.dp))
                            .then(if (SamsungMenuPress) Modifier else Modifier.clip(RoundedCornerShape(20.dp)))
                            .clickable(source, rowIndication(true)) { open = false; backdrop = null; action() } // cards' 20 %, in our inset capsule
                            .padding(horizontal = if (SamsungMenuPress) 27.dp else 22.dp)
                            .padding(top = if (i == 0) edge else 0.dp, bottom = if (i == items.lastIndex) edge else 0.dp)
                            .wrapContentHeight(Alignment.CenterVertically)
                            .graphicsLayer { scaleX = scale; scaleY = scale },
                    )
                }
            }
            if (icons.isNotEmpty()) {
                // Notes' dashed line (2 dp dashes, 2 dp gaps), lined up with the items' text, then the icons spread
                // evenly across the menu, ~36 dp from the line to their centres and 34 dp from there to the bottom.
                val dash = c.textSecondary.copy(alpha = 0.55f)
                androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(top = 4.dp).height(1.dp)) {
                    drawLine(
                        dash, androidx.compose.ui.geometry.Offset(0f, size.height / 2), androidx.compose.ui.geometry.Offset(size.width, size.height / 2),
                        strokeWidth = size.height,
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx())),
                    )
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(top = 12.dp, bottom = 10.dp)) {
                    icons.forEach { m ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            // Hold for its name, like the toolbar's buttons.
                            var label by remember { mutableStateOf(false) }
                            val iconView = LocalView.current
                            Box(
                                Modifier.size(48.dp).clip(CircleShape)
                                    .combinedClickable(
                                        interactionSource = remember { MutableInteractionSource() }, indication = rowIndication(true),
                                        onClickLabel = m.label, hapticFeedbackEnabled = false,
                                        onLongClick = { iconView.sharpTick(); label = true },
                                    ) { open = false; backdrop = null; m.action() }
                                    .semantics { contentDescription = m.label },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(m.icon, null, tint = c.text, modifier = Modifier.size(22.dp))
                                if (label) IconLabel(m.label) { label = false }
                            }
                        }
                    }
                }
            }
            }
            }
        }
    }
}

private fun android.content.Context.findActivityWindow(): android.view.Window? {
    var c: android.content.Context? = this
    while (c is android.content.ContextWrapper) { if (c is android.app.Activity) return c.window; c = c.baseContext }
    return null
}

private fun android.view.View.locationOnScreen(): androidx.compose.ui.geometry.Offset {
    val a = IntArray(2); getLocationOnScreen(a); return androidx.compose.ui.geometry.Offset(a[0].toFloat(), a[1].toFloat())
}

/**
 * One UI range seek bar with two ringed thumbs. Values are fractions 0..1; [marker] draws a thin
 * playhead. The thumb nearest to the touch is the one that moves (and collapses while held).
 */
@Composable
fun OneUiRangeSlider(
    start: Float,
    end: Float,
    onChange: (start: Float, end: Float) -> Unit,
    modifier: Modifier = Modifier,
    minGap: Float = 0.01f,
    marker: Float? = null,
    onChangeFinished: () -> Unit = {},
) {
    val c = OneUi.colors
    var widthPx by remember { mutableIntStateOf(1) }
    val latestStart by rememberUpdatedState(start)
    val latestEnd by rememberUpdatedState(end)
    val change by rememberUpdatedState(onChange)
    val finish by rememberUpdatedState(onChangeFinished)
    var active by remember { mutableIntStateOf(-1) }
    val morph = animateFloatAsState(if (active >= 0) 1f else 0f, tween(200, easing = OneUiEasing), label = "morph")
    val t0 = animateFloatAsState(if (active == 0) 0f else 1f, tween(200, easing = OneUiEasing), label = "t0")
    val t1 = animateFloatAsState(if (active == 1) 0f else 1f, tween(200, easing = OneUiEasing), label = "t1")
    Box(
        modifier
            .fillMaxWidth()
            .height(SliderTouchHeight)
            .onSizeChanged { widthPx = it.width }
            .pointerInput(Unit) {
                val thumbPx = SliderThumb.toPx()
                fun toFraction(x: Float) = ((x - thumbPx / 2) / (widthPx - thumbPx)).coerceIn(0f, 1f)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val f0 = toFraction(down.position.x)
                    val moveStart = kotlin.math.abs(f0 - latestStart) < kotlin.math.abs(f0 - latestEnd) ||
                        (latestStart == latestEnd && f0 < latestStart)
                    fun apply(f: Float) {
                        if (moveStart) change(f.coerceAtMost(latestEnd - minGap).coerceAtLeast(0f), latestEnd)
                        else change(latestStart, f.coerceAtLeast(latestStart + minGap).coerceAtMost(1f))
                    }
                    active = if (moveStart) 0 else 1
                    apply(f0)
                    horizontalDrag(down.id) { it.consume(); apply(toFraction(it.position.x)) }
                    active = -1
                    finish()
                }
            }
            .drawBehind {
                val m = morph.value
                val trackH = SliderIdleTrack.toPx() + (SliderHeldTrack - SliderIdleTrack).toPx() * m
                val half = SliderThumb.toPx() / 2f
                val x = { f: Float -> half + (size.width - 2 * half) * f }
                // A held thumb hides; its end of the fill then runs to the very edge (as in the single slider).
                drawSeekTrack(trackH, c.sliderTrack, c.accent, lerpF(x(start), size.width * start, 1f - t0.value), lerpF(x(end), size.width * end, 1f - t1.value))
                if (marker != null) {
                    val mw = 2.dp.toPx()
                    drawRoundRect(
                        c.text,
                        androidx.compose.ui.geometry.Offset(x(marker) - mw / 2f, (size.height - 24.dp.toPx()) / 2f),
                        androidx.compose.ui.geometry.Size(mw, 24.dp.toPx()),
                        androidx.compose.ui.geometry.CornerRadius(mw / 2f),
                    )
                }
                drawSeekThumb(x(start), t0.value, if (c.isDark) c.background else Color.White, c.accent)
                drawSeekThumb(x(end), t1.value, if (c.isDark) c.background else Color.White, c.accent)
            },
    )
}

/** Progress / result strip used by tools that write files. */
@Composable
fun JobStatus(running: Float?, done: String?, error: String?, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val c = OneUi.colors
    Column(modifier.fillMaxWidth()) {
        when {
            running != null -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t(R.string.ui_working, (running * 100).roundToInt()), fontSize = 14.sp, color = c.textSecondary, modifier = Modifier.weight(1f))
                    Text(
                        t(R.string.ui_cancel), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.accent,
                        modifier = Modifier.clip(CircleShape).clickable(onClick = onCancel).padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                ThinProgress(running, Modifier.padding(top = 8.dp))
            }
            done != null -> Text(t(R.string.ui_saved_to, com.tools.app.Storage.label(com.tools.app.Storage.Folder.Audio), done), fontSize = 14.sp, color = c.success)
            error != null -> Text(error, fontSize = 14.sp, color = c.error)
        }
    }
}

/**
 * One UI dialog: a floating rounded card near the bottom of the screen, bold title, and text
 * buttons along the bottom edge (no filled buttons), as in Samsung's system dialogs.
 */
@Composable
fun OneUiDialog(
    title: String,
    onDismiss: () -> Unit,
    buttons: List<Pair<String, () -> Unit>>,
    dismissible: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = OneUi.colors
    // Like the ⋮ menu: a snapshot of the page behind, blurred under the menu's grey. The popup waits for it
    // (a few ms) so it doesn't switch from solid to frosted as it slides in.
    val pageView = LocalView.current
    var snap by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val window = pageView.context.findActivityWindow()
        if (window != null && pageView.width > 0 && android.os.Build.VERSION.SDK_INT >= 31) {
            val bmp = android.graphics.Bitmap.createBitmap(pageView.width, pageView.height, android.graphics.Bitmap.Config.ARGB_8888)
            // A popup shown as the app starts (a share opening one straight away) can come before the window has a
            // surface; PixelCopy throws then. Give it a moment, and open on the plain grey if there's still none.
            for (attempt in 0 until 10) {
                val asked = try {
                    android.view.PixelCopy.request(window, bmp, { r ->
                        if (r == android.view.PixelCopy.SUCCESS) snap = bmp.asImageBitmap()
                        ready = true
                    }, android.os.Handler(android.os.Looper.getMainLooper()))
                    true
                } catch (e: IllegalArgumentException) { false }
                if (asked) { kotlinx.coroutines.delay(200); break }
                kotlinx.coroutines.delay(50)
            }
        }
        ready = true
    }
    if (!ready) return
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { if (dismissible) onDismiss() },
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false, dismissOnBackPress = dismissible, dismissOnClickOutside = dismissible,
            decorFitsSystemWindows = false,
        ),
    ) {
        // The popup handles the keyboard itself: no system pan (which only kept the focused field in view and left the
        // rest of the popup, buttons included, under the keyboard). The whole card rises to sit on top of it instead.
        val dialogWindow = (LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
        androidx.compose.runtime.SideEffect {
            @Suppress("DEPRECATION")
            dialogWindow?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            // Android's own dialog close grows the card as it fades; close inwards instead, like the ⋮ menu.
            dialogWindow?.setWindowAnimations(com.tools.app.R.style.OneUiDialogAnimation)
        }
        val shown = remember { androidx.compose.animation.core.MutableTransitionState(false).apply { targetState = true } }
        // The dialog's window fills the screen (the card sits at the bottom, above the keyboard), so the system never
        // sees a tap "outside" it: a tap anywhere off the card closes it here instead. The card swallows its own taps.
        val outside = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        Box(
            Modifier.fillMaxSize()
                .clickable(outside, indication = null, enabled = dismissible, onClick = onDismiss)
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(12.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            androidx.compose.animation.AnimatedVisibility(
                shown,
                enter = androidx.compose.animation.slideInVertically(tween(340, easing = OneUiEasing)) { it / 3 } +
                    androidx.compose.animation.fadeIn(tween(200)) +
                    androidx.compose.animation.scaleIn(tween(340, easing = OneUiEasing), initialScale = 0.94f),
            ) {
            var onScreen by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
            val shot = snap
            // Portrait: edge to edge (12 dp margins). Landscape: a fixed width, centred, like Samsung's own popups.
            val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
            Box(Modifier.then(if (landscape) Modifier.width(420.dp) else Modifier.fillMaxWidth()).clip(RoundedCornerShape(28.dp))
                .hairline(RoundedCornerShape(28.dp))
                .pointerInput(Unit) { detectTapGestures { } }.onGloballyPositioned { onScreen = it.positionOnScreen() }) {
            if (shot != null) {
                androidx.compose.foundation.Canvas(Modifier.matchParentSize().blur(MenuBlurRadius, androidx.compose.ui.draw.BlurredEdgeTreatment.Rectangle)) {
                    val origin = pageView.locationOnScreen()
                    drawImage(shot, topLeft = androidx.compose.ui.geometry.Offset(origin.x - onScreen.x, origin.y - onScreen.y))
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    // A grey a step darker than the popup's text boxes (#282828 vs their #313131), a little more opaque than
                    // the menus (88 % / 90 %) so the boxes stand out slightly, with the blur still showing through.
                    .background(if (shot != null) popupBase(c.isDark).copy(alpha = if (c.isDark) 0.88f else 0.9f) else popupBase(c.isDark))
                    // 20 dp: with the title's line spacing its letters sit as far below the top edge as they are from the left.
                    .padding(top = 20.dp, bottom = 10.dp),
            ) {
                Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.text, modifier = Modifier.padding(horizontal = 24.dp))
                // When the popup is taller than the screen (landscape), the title and buttons stay and the middle
                // scrolls, fading at its edges, like the ⋮ menu's items; nothing runs off the top any more.
                val body = androidx.compose.foundation.rememberScrollState()
                Column(
                    Modifier.weight(1f, fill = false).fadingEdges(body).verticalScroll(body)
                        .padding(horizontal = 24.dp).padding(top = 12.dp),
                    content = content,
                )
                if (buttons.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    buttons.forEachIndexed { i, (label, action) ->
                        if (i > 0) Box(Modifier.width(1.dp).height(18.dp).background(c.divider))
                        // A lone button's press highlight is a centred capsule half the width (2/3 of the earlier 3/4);
                        // side-by-side buttons each highlight their share, 6 dp clear of the dividers between them.
                        // Pressing shrinks the highlight and its label together, like the ⋮ menu's items.
                        val source = remember { MutableInteractionSource() }
                        val scale by pressScale(source, to = 0.961f)
                        Box(Modifier.weight(1f).padding(horizontal = if (buttons.size > 1) 6.dp else 0.dp), contentAlignment = Alignment.Center) {
                            Box(
                                Modifier.fillMaxWidth(if (buttons.size == 1) 0.5f else 1f).height(40.dp)
                                    .graphicsLayer { scaleX = scale; scaleY = scale }
                                    .clip(CircleShape).clickable(source, LocalIndication.current, onClick = action),
                                contentAlignment = Alignment.Center,
                            ) { Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.text, maxLines = 1) }
                        }
                    }
                }
            }
            }
            }
        }
    }
}

/** How far a popup option's press highlight reaches past the row on each side (into the popup's 24 dp margin). */
internal val PopupOptionReach = 8.dp

/** Lays this out [reach] wider on each side than it's given, without moving its neighbours. */
fun Modifier.reachOut(reach: Dp): Modifier = layout { m, cs ->
    val e = reach.roundToPx()
    val p = m.measure(cs.copy(minWidth = cs.minWidth + 2 * e, maxWidth = if (cs.hasBoundedWidth) cs.maxWidth + 2 * e else cs.maxWidth))
    layout((p.width - 2 * e).coerceAtLeast(0), p.height) { p.placeRelative(-e, 0) }
}

/**
 * A tappable option inside a [OneUiDialog] (Color palette, Paper size, Switch card…): its highlight reaches a little past
 * the row's content on both sides, and pressing shrinks the highlight and the content together, like the popup's bottom
 * buttons and the ⋮ menu's items. The content stays where it was.
 */
fun Modifier.popupOption(shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(14.dp), enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val scale by pressScale(source, enabled, to = 0.961f)
    this.reachOut(PopupOptionReach)
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(shape)
        .clickable(source, LocalIndication.current, enabled = enabled, onClick = onClick)
        .padding(horizontal = PopupOptionReach)
}

/**
 * A popup's own scrolling list (Paper size, Printers, Contents, Tips), at most [maxHeight] tall: it fades at the top and
 * bottom while there's more to scroll, and leaves room for [popupOption]'s wider highlights.
 */
fun Modifier.popupScroll(maxHeight: Dp): Modifier = composed {
    val state = androidx.compose.foundation.rememberScrollState()
    this.reachOut(PopupOptionReach).heightIn(max = maxHeight).fadingEdges(state).verticalScroll(state).padding(horizontal = PopupOptionReach)
}

/**
 * Fling behaviour for a page with a big title: a fling toward the top that starts below the folded title (header item
 * scrolled past [foldedPx]) stops exactly there, like Samsung Settings. Flings that start higher, flings down and
 * drags are untouched.
 */
private class StopAtFoldedTitle(
    private val base: androidx.compose.foundation.gestures.FlingBehavior,
    private val list: LazyListState,
    private val foldedPx: Int,
) : androidx.compose.foundation.gestures.FlingBehavior {
    private fun past() = list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > foldedPx

    override suspend fun androidx.compose.foundation.gestures.ScrollScope.performFling(initialVelocity: Float): Float {
        if (foldedPx <= 0 || initialVelocity >= 0f || !past()) return with(base) { performFling(initialVelocity) }
        val outer = this
        val stopping = object : androidx.compose.foundation.gestures.ScrollScope {
            override fun scrollBy(pixels: Float): Float {
                if (pixels >= 0f) return outer.scrollBy(pixels)
                if (list.firstVisibleItemIndex == 0) {
                    // Only as far as the folded title; consuming less ends the fling there.
                    val left = (list.firstVisibleItemScrollOffset - foldedPx).toFloat()
                    if (left <= 0f) return 0f
                    return outer.scrollBy(maxOf(pixels, -left))
                }
                val used = outer.scrollBy(pixels)
                // Crossed into the header in one step: settle back onto the folded title and stop.
                if (list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset < foldedPx) {
                    outer.scrollBy((foldedPx - list.firstVisibleItemScrollOffset).toFloat())
                    return 0f
                }
                return used
            }
        }
        return with(base) { stopping.performFling(initialVelocity) }
    }
}

/** Rounded clip for a photo drawn at [r] on a canvas (One UI editors round image corners). */
fun androidx.compose.ui.graphics.drawscope.DrawScope.roundedImage(r: androidx.compose.ui.geometry.Rect): androidx.compose.ui.graphics.Path =
    androidx.compose.ui.graphics.Path().apply {
        addRoundRect(androidx.compose.ui.geometry.RoundRect(r, androidx.compose.ui.geometry.CornerRadius(16.dp.toPx())))
    }

/** 0 → 1 fade whenever [key] changes (a newly loaded image eases in instead of popping). */
@Composable
fun rememberFadeIn(key: Any?): Float {
    val a = remember(key) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(key) { a.animateTo(1f, tween(380, easing = OneUiEasing)) }
    return a.value
}



/**
 * One UI's soft fade at the edges of a scrolling list, for lists outside [OneUiScaffold]. Each edge
 * only fades while there is more content beyond it, and eases in and out as you scroll.
 */
fun Modifier.fadingEdges(state: androidx.compose.foundation.gestures.ScrollableState, horizontal: Boolean = false, length: Dp = FadeLength): Modifier = composed {
    val start by animateFloatAsState(if (state.canScrollBackward) 1f else 0f, tween(200), label = "fadeStart")
    val end by animateFloatAsState(if (state.canScrollForward) 1f else 0f, tween(200), label = "fadeEnd")
    this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            val total = if (horizontal) size.width else size.height
            if (total <= 0f) return@drawWithContent
            val f = (length.toPx() / total).coerceAtMost(0.4f)
            val stops = arrayOf(
                0f to Color.Black.copy(alpha = 1f - start),
                f to Color.Black,
                1f - f to Color.Black,
                1f to Color.Black.copy(alpha = 1f - end),
            )
            drawRect(
                if (horizontal) Brush.horizontalGradient(*stops) else Brush.verticalGradient(*stops),
                blendMode = BlendMode.DstIn,
            )
        }
}


/** Multi-select state for [OneUiScaffold]: how many are selected, whether that's all of them, and the two actions. */
class Selection(val count: Int, val allSelected: Boolean, val onToggleAll: () -> Unit, val onCancel: () -> Unit)

/**
 * Selection mode's leading control (My Files / Reminder): a round check over "All". Once the list scrolls under the
 * toolbar it sits on a frosted chip like the back button, the label giving way to the chip, and the chip widens to
 * show how many are selected beside the check (Reminder's "○ 2").
 */
@Composable
private fun SelectAllCheck(all: Boolean, count: Int, onToggle: () -> Unit) {
    val c = OneUi.colors
    val chip = LocalToolbarChip.current
    // Lined up over the rows' checks (card margin 10 + row padding 18 + half the 22 dp check = 39 dp from the edge;
    // this slot's centre is at 30 dp).
    Box(
        Modifier.offset(x = 9.dp).height(52.dp)
            .clickable(interactionSource = null, indication = null, onClick = onToggle),
    ) {
        Box(Modifier.matchParentSize().padding(3.dp).chipShadow(chip, CircleShape, c.isDark))
        FrostBackground(Modifier.matchParentSize().padding(3.dp), CircleShape, chip)
        Row(Modifier.height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                // Over the page: the circle a little above centre with "All" under it. On the chip the label fades
                // and the circle settles into the chip's centre line.
                // A touch smaller over "All" (≈19 dp, scaled about its own centre), full size on the chip.
                RoundCheck(all, tickFor = 20.dp, modifier = Modifier.size(22.dp).graphicsLayer {
                    translationY = (1f - chip()) * -3.dp.toPx()
                    val s = 0.86f + 0.14f * chip(); scaleX = s; scaleY = s
                })
                Text(
                    t(R.string.ui_all), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = c.text,
                    modifier = Modifier.graphicsLayer { translationY = 17.dp.toPx(); alpha = 1f - chip() },
                )
            }
            // The count slides out of the chip's right side as it forms, the same size, weight and spot as the
            // folded title's number (35 sp ExtraBold scaled to 0.6, starting 66 dp in; this slot ends at 65 dp), so
            // the title's "2" stays put as the rest of "2 selected" fades.
            Text(
                "$count", fontSize = 21.sp, lineHeight = 24.6.sp, fontWeight = FontWeight.ExtraBold, color = c.text, maxLines = 1,
                modifier = Modifier
                    .padding(start = 1.dp)
                    .layout { m, cs ->
                        val p = m.measure(cs.copy(minWidth = 0))
                        val w = (p.width * chip()).roundToInt()
                        layout(w, p.height) { p.placeRelative(0, 0) }
                    }
                    .clipToBounds()
                    .graphicsLayer { alpha = chip() }
                    .padding(end = 16.dp),
            )
        }
    }
}

/** Selection mode's "Cancel" (on the actions capsule once floating). */
@Composable
private fun SelectionCancel(onCancel: () -> Unit) {
    val c = OneUi.colors
    Text(
        t(R.string.ui_cancel), fontSize = 16.5.sp, fontWeight = FontWeight.Bold, color = c.text,
        modifier = Modifier.clip(CircleShape).clickable(onClick = onCancel).padding(horizontal = 14.dp, vertical = 12.dp),
    )
}

/**
 * The floating action bar shown while selecting (My Files: Move · Copy · Share · Delete): a frosted pill of icon-over-
 * label buttons, like the tab bar.
 */
@Composable
fun SelectionActions(items: List<Triple<ImageVector, String, () -> Unit>>, enabled: Boolean = true) {
    val c = OneUi.colors
    // One UI hides the action bar while nothing is selected (guidelines, Selection control); it rises in with the first.
    androidx.compose.animation.AnimatedVisibility(
        enabled,
        enter = androidx.compose.animation.slideInVertically(tween(300, easing = OneUiEasing)) { it } + androidx.compose.animation.fadeIn(tween(200)),
        exit = androidx.compose.animation.slideOutVertically(tween(240, easing = OneUiEasing)) { it } + androidx.compose.animation.fadeOut(tween(160)),
    ) {
    Box(Modifier.fillMaxWidth().offset(y = 4.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .height(58.dp)
                .shadow(
                    12.dp, CircleShape,
                    ambientColor = if (c.isDark) Color(0x99000000) else Color(0x33000000),
                    spotColor = if (c.isDark) Color(0xCC000000) else Color(0x40000000),
                )
                .clip(CircleShape)
                .then(
                    LocalHazeState.current?.let { haze ->
                        Modifier.hazeBlur(
                            dev.chrisbanes.haze.HazeInput.Sources(haze),
                            dev.chrisbanes.haze.blur.HazeBlurStyle { blurRadius(22.dp); noiseFactor(0f); backgroundColor(c.background) },
                        )
                    } ?: Modifier,
                )
                .hairline(CircleShape)
                .drawBehind { drawRect(searchPillBase(c.isDark)) }
                // Like the tab pill: each button's 70 × 50 dp press capsule clears the pill's edge by 4 dp all round.
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { (icon, label, action) ->
                Column(
                    Modifier.width(70.dp).height(50.dp).clip(CircleShape).clickable(enabled = enabled, onClick = action),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    // Nudged down 2.7 dp: the label's line box has room under the letters, so plain centring left the
                    // icon 28 px from the top and the label 47 px from the bottom (measured); now they match.
                    Icon(icon, null, tint = c.text, modifier = Modifier.offset(y = 2.7.dp).size(22.dp))
                    Text(label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = c.text, maxLines = 1, modifier = Modifier.offset(y = 2.7.dp))
                }
            }
        }
    }}
}


/**
 * A list row's selection check that slides in from the left as selecting starts (pushing the row's text over) and
 * back out when it ends. Use as [ListRow]'s leading with leadingGap = false.
 */
@Composable
fun SelectionCheck(selecting: Boolean, checked: Boolean) {
    androidx.compose.animation.AnimatedVisibility(
        selecting,
        enter = androidx.compose.animation.expandHorizontally(tween(260, easing = OneUiEasing), expandFrom = Alignment.Start) +
            androidx.compose.animation.fadeIn(tween(200, delayMillis = 60)),
        exit = androidx.compose.animation.shrinkHorizontally(tween(220, easing = OneUiEasing), shrinkTowards = Alignment.Start) +
            androidx.compose.animation.fadeOut(tween(120)),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 20 dp like Reminder's; the gap makes up the difference so the row's text stays put.
            RoundCheck(checked, Modifier.size(20.dp))
            Spacer(Modifier.width(18.dp))
        }
    }
}

/** One explanation for a tool's Tips popup: a short heading and its text. */
class Tip(val title: String, val text: String)

/**
 * The "Tips" entry for a tool's ⋮ menu. A tool's explanations (how it works, what's supported, notes) live here
 * instead of on the page, which keeps the page to things you can tap. Opens a frosted popup with the tips.
 */
@Composable
fun tipsItem(tips: List<Tip>): Pair<String, () -> Unit> {
    var open by remember { mutableStateOf(false) }
    if (open) TipsDialog(tips) { open = false }
    return t(R.string.ui_tips) to { open = true }
}

/** A ⋮ menu holding just [tipsItem], for pages with no other menu entries. */
@Composable
fun TipsMenu(tips: List<Tip>) = OverflowMenu(listOf(tipsItem(tips)))

@Composable
private fun TipsDialog(tips: List<Tip>, onDismiss: () -> Unit) {
    val c = OneUi.colors
    OneUiDialog(t(R.string.ui_tips), onDismiss, listOf(t(R.string.ui_close) to onDismiss)) {
        Column(Modifier.popupScroll(440.dp).padding(top = 2.dp)) {
            tips.forEachIndexed { i, t ->
                Text(
                    t.title, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = c.text,
                    modifier = Modifier.padding(top = if (i == 0) 0.dp else 16.dp),
                )
                Text(t.text, fontSize = 14.sp, lineHeight = 20.sp, color = c.textSecondary, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}


/**
 * One UI's label toast: long-press an icon-only button and its name appears in a small card beside it, like a
 * one-line, untappable ⋮ menu. It sits above the button (below when there's no room), goes after 1.5 s, and a touch
 * elsewhere both hides it and goes straight through to whatever was touched.
 */

/**
 * The quick, sharp tick of the system back gesture, for long presses (icon labels, selecting text). On Samsung it is
 * the same One UI haptic the back gesture plays (SemHaptic 50047); elsewhere Android's gesture-threshold tick.
 */
fun android.view.View.switchTick() {
    // Samsung's switch haptic (SemHaptic 50051, what Settings plays); elsewhere Android's toggle haptics.
    val played = android.os.Build.MANUFACTURER.equals("samsung", ignoreCase = true) && runCatching { performHapticFeedback(50051) }.getOrDefault(false)
    if (!played) performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
}

fun android.view.View.sharpTick() {
    val played = android.os.Build.MANUFACTURER.equals("samsung", ignoreCase = true) && runCatching { performHapticFeedback(50047) }.getOrDefault(false)
    if (!played) performHapticFeedback(
        if (android.os.Build.VERSION.SDK_INT >= 34) android.view.HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
        else android.view.HapticFeedbackConstants.VIRTUAL_KEY,
    )
}

@Composable
fun IconLabel(text: String, onDismiss: () -> Unit) {
    val c = OneUi.colors
    val density = LocalDensity.current
    val shadowRoom = 10.dp
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(1500); dismiss() }
    val position = remember(density) {
        object : androidx.compose.ui.window.PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: androidx.compose.ui.unit.IntRect, windowSize: androidx.compose.ui.unit.IntSize,
                layoutDirection: androidx.compose.ui.unit.LayoutDirection, popupContentSize: androidx.compose.ui.unit.IntSize,
            ): androidx.compose.ui.unit.IntOffset {
                val gap = with(density) { 2.dp.roundToPx() }
                val margin = with(density) { 2.dp.roundToPx() }
                val x = (anchorBounds.center.x - popupContentSize.width / 2).coerceIn(margin, (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin))
                val above = anchorBounds.top - popupContentSize.height - gap
                val top = with(density) { 40.dp.roundToPx() }
                return androidx.compose.ui.unit.IntOffset(x, if (above >= top) above else anchorBounds.bottom + gap)
            }
        }
    }
    androidx.compose.ui.window.Popup(
        popupPositionProvider = position, onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.PopupProperties(focusable = false, dismissOnClickOutside = true),
    ) {
        val shown = remember { androidx.compose.animation.core.MutableTransitionState(false).apply { targetState = true } }
        androidx.compose.animation.AnimatedVisibility(
            shown,
            enter = androidx.compose.animation.fadeIn(tween(150)) + androidx.compose.animation.scaleIn(tween(220, easing = OneUiEasing), initialScale = 0.9f),
        ) {
            Box(Modifier.padding(shadowRoom)) {
                Text(
                    text, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.text, maxLines = 1,
                    modifier = Modifier
                        .shadow(
                            8.dp, RoundedCornerShape(18.dp),
                            ambientColor = Color.Black.copy(alpha = if (c.isDark) 0.6f else 0.3f),
                            spotColor = Color.Black.copy(alpha = if (c.isDark) 0.8f else 0.35f),
                        )
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.popup)
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                )
            }
        }
    }
}


/** Below this height a page has no room for One UI's big title (the guidelines' 580 dp): the compact bar only. */
val CompactHeight = 580.dp

/**
 * Keeps a page's content clear of the camera cutout and a side navigation bar (landscape); the page's background
 * still runs to the screen's edges. Top and bottom insets are handled by the page itself.
 */
fun Modifier.landscapeSafe(): Modifier = composed {
    windowInsetsPadding(
        WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal),
    )
}


/**
 * A tool page's two halves (what you're working on, and its controls card): stacked in portrait, [topWeight] of the
 * height on top; side by side in landscape, where stacking would squeeze the controls card under its button.
 */
@Composable
fun ColumnScope.ToolSplit(topWeight: Float, top: @Composable (Modifier) -> Unit, bottom: @Composable (Modifier) -> Unit) {
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    if (wide) Row(Modifier.weight(1f).fillMaxWidth()) {
        top(Modifier.weight(1f).fillMaxHeight())
        bottom(Modifier.weight(1f).fillMaxHeight())
    } else {
        top(Modifier.weight(topWeight).fillMaxWidth())
        bottom(Modifier.weight(1f - topWeight).fillMaxWidth())
    }
}


/**
 * An editor page: the picture (taking the room that's left) over its controls card. In landscape the picture sits on
 * the left and the card on the right, centred and scrolling if it's taller than the screen, so the picture keeps
 * a usable size instead of shrinking to a strip above the card.
 */
@Composable
fun ColumnScope.EditorSplit(
    picture: @Composable (Modifier) -> Unit,
    /** The page's main action (the blue button), fixed under the controls card like the other tools' bottom bars. */
    bottomBar: (@Composable () -> Unit)? = null,
    controls: @Composable ColumnScope.() -> Unit,
) {
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val bar = @Composable {
        if (bottomBar != null) Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.widthIn(max = 480.dp)) { bottomBar() }
        }
    }
    if (wide) Row(Modifier.weight(1f).fillMaxWidth()) {
        picture(Modifier.weight(1f).fillMaxHeight())
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()), content = controls)
            }
            bar()
        }
    } else {
        picture(Modifier.weight(1f).fillMaxWidth())
        controls()
        bar()
    }
}
