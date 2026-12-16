package com.tools.app.idcards

import com.tools.app.ui.textBox

import com.tools.app.R
import com.tools.app.ui.t
import android.app.Activity
import android.graphics.Bitmap
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tools.app.ui.ListRow
import com.tools.app.ui.OneUiDialog
import com.tools.app.ui.OneUiIcons
import com.tools.app.ui.OneUiScaffold
import com.tools.app.ui.OverflowMenu
import com.tools.app.ui.PillButton
import com.tools.app.ui.ToolbarIcon
import com.tools.app.ui.card
import com.tools.app.ui.description
import com.tools.app.ui.theme.OneUi
import com.tools.app.ui.theme.SamsungFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Samsung Wallet's card, measured on the S24 Ultra: 336 × 209 dp (1175 × 731 px), corners ~12 dp. */
private const val CardRatio = 1175f / 731f
private val CardShape = RoundedCornerShape(12.dp)

private sealed interface Page {
    data object List : Page
    data object Add : Page
    data class Edit(val id: String) : Page
}

/**
 * ID cards: your IDs' front and back, Samsung Wallet style. Opening it always asks for your fingerprint or PIN (done by
 * the caller, like App lock), and it closes again when the screen turns off or you leave the app.
 */
@Composable
fun IdCardsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    remember { IdStore.load(context) }
    val cards by IdStore.cards.collectAsState()
    val pending by IdStore.pendingShare.collectAsState()
    var page by remember { mutableStateOf<Page>(if (pending != null) Page.Add else Page.List) }
    // The card in view, so coming back from editing lands on it again.
    var shown by remember { mutableStateOf(0) }

    // No screenshots or recents preview while open (IdStore.SECURE; off while testing).
    val window = (context as? Activity)?.window
    DisposableEffect(Unit) {
        if (IdStore.SECURE) window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { if (IdStore.SECURE) window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    when (page) {
        Page.List -> CardList(cards, onBack, onAdd = { page = Page.Add }, startPage = shown, onEdit = { i -> shown = i; page = Page.Edit(cards[i].id) })
        Page.Add -> {
            val done = { IdStore.pendingShare.value = null; page = Page.List }
            BackHandler { done() }
            AddCard(pending, onDone = done)
        }
        is Page.Edit -> {
            val editing = cards.firstOrNull { it.id == (page as Page.Edit).id }
            val done = { page = Page.List }
            BackHandler { done() }
            if (editing == null) androidx.compose.runtime.LaunchedEffect(Unit) { done() }
            else AddCard(null, editing = editing, onDone = done)
        }
    }
}

// ---------------------------------------------------------------- the cards (Wallet's Quick access)

/**
 * Samsung Wallet's Quick access: one card at a time, its neighbours peeking in at the sides; swipe sideways between
 * them (with Wallet's own haptic tick), swipe down (or tap) to turn one over. The ⋮ menu acts on the card in view.
 */
@Composable
private fun CardList(cards: List<IdCard>, onBack: () -> Unit, onAdd: () -> Unit, startPage: Int = 0, onEdit: (Int) -> Unit = {}) {
    val context = LocalContext.current
    val c = OneUi.colors
    val view = androidx.compose.ui.platform.LocalView.current
    val pager = androidx.compose.foundation.pager.rememberPagerState(startPage.coerceIn(0, (cards.size - 1).coerceAtLeast(0))) { cards.size }
    val current = cards.getOrNull(pager.currentPage.coerceAtMost(cards.lastIndex))
    // Each card's turn, in half-turns of 180°: swiping down adds one, swiping up takes one away, so it always turns
    // the way you swipe. Odd = showing the back.
    var turns by remember { mutableStateOf(mapOf<String, Int>()) }
    fun showingBack(id: String) = Math.floorMod(turns[id] ?: 0, 2) == 1
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    // Blurred cards tapped open this visit; leaving Virtual cards blurs them again.
    var revealed by remember { mutableStateOf(setOf<String>()) }
    val scope = rememberCoroutineScope()
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    // ⋮ › Rearrange: ‹ › keys under the cards move the card in view one place each tap (portrait only; Back or ⋮ ›
    // Done ends it). Where the name's second line ends, in the page's coordinates, to centre the keys below it.
    var rearranging by remember { mutableStateOf(false) }
    var labelBottom by remember { mutableStateOf(0f) }
    if (rearranging && (landscape || cards.size < 2)) rearranging = false
    BackHandler(rearranging) { rearranging = false }
    // Samsung Wallet's card-switch haptic (SemHaptic type 50025, measured from Wallet: a short, sharp tick).
    var lastPage by remember { mutableStateOf(-1) }
    androidx.compose.runtime.LaunchedEffect(pager) {
        androidx.compose.runtime.snapshotFlow { pager.currentPage }.collect { p ->
            if (lastPage >= 0 && p != lastPage) {
                if (!view.performHapticFeedback(50025)) view.performHapticFeedback(android.view.HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
            }
            lastPage = p
        }
    }

    Box(Modifier.fillMaxSize()) {
    var pageHeight by remember { mutableStateOf(0) }
    Box(Modifier.fillMaxSize().onSizeChanged { pageHeight = it.height }) {
    OneUiScaffold(
        title = t(R.string.home_virtual_cards),
        expandedTitle = true, titleLocked = true, // always the big title, never folding
        subtitle = when (cards.size) { 0 -> null; 1 -> t(R.string.id_1_card); else -> t(R.string.id_cards, cards.size) },
        onBack = onBack,
        actions = {
            ToolbarIcon(OneUiIcons.Add, t(R.string.card_add_card), onAdd)
            val card = current
            val tips = com.tools.app.ui.tipsItem(ID_TIPS)
            if (card == null) OverflowMenu(listOf(tips))
            else OverflowMenu(buildList {
                if (cards.size > 1 && !landscape) add((if (rearranging) t(R.string.home_done) else t(R.string.id_rearrange)) to { rearranging = !rearranging })
                add(t(R.string.id_rename) to { renaming = true })
                add((if (card.blur) t(R.string.id_dont_blur) else t(R.string.id_blur)) to {
                    IdStore.setBlur(context, card.id, !card.blur); revealed = revealed - card.id
                })
                // Front, back (add, replace or remove) and name, on the Add card page.
                add(t(R.string.id_edit_card) to { onEdit(cards.indexOf(card)) })
                add(t(R.string.pdf_delete) to { deleting = true })
                add(tips)
            })
        },
    ) {
        if (cards.isEmpty()) {
            card("add-first") { ListRow(t(R.string.id_add_a_card), summary = t(R.string.id_pick_the_front_and_back_from_your_phot), onClick = onAdd) }
            return@OneUiScaffold
        }
        item("carousel") {
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Wallet: the card 38 dp in from each edge, its neighbours peeking in. In landscape that card would be
            // taller than the screen, so there it's sized to fit the height (with the dots and name under it).
            val cardW = landscapeCardWidth()?.coerceAtMost(maxWidth - 76.dp) ?: (maxWidth - 76.dp)
            androidx.compose.foundation.pager.HorizontalPager(
                pager,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = (maxWidth - cardW) / 2),
                pageSpacing = 14.dp,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp),
            ) { i ->
                val card = cards[i]
                val hidden = card.blur && card.id !in revealed
                FlipCard(card, turns[card.id] ?: 0, hidden = hidden, onReveal = { revealed = revealed + card.id }, onSwipe = { down ->
                    if (card.hasBack && !hidden) turns = turns + (card.id to (turns[card.id] ?: 0) + if (down) 1 else -1)
                })
            }
            }
        }
        // Under the cards: One UI's page indicator (the current card a capsule), then its name and side.
        if (current != null) item("label") {
            Column(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (cards.size > 1) PageCapsules(cards.size, pager.currentPage)
                Text(current.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.text, maxLines = 1, modifier = Modifier.padding(top = 14.dp))
                Text(
                    if (!current.hasBack) t(R.string.id_front_only) else if (showingBack(current.id)) t(R.string.id_back) else t(R.string.id_front),
                    fontSize = 13.5.sp, color = c.textSecondary,
                    modifier = Modifier.padding(top = 2.dp).onGloballyPositioned { labelBottom = it.positionInRoot().y + it.size.height },
                )
            }
        }
    }

    }
    if (rearranging && labelBottom > 0f && pageHeight > 0) {
        val at = pager.currentPage.coerceAtMost(cards.lastIndex)
        fun move(to: Int) {
            view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
            IdStore.move(context, at, to); scope.launch { pager.scrollToPage(to) }
        }
        val density = androidx.compose.ui.platform.LocalDensity.current
        val keyPx = with(density) { 72.dp.toPx() }
        Row(
            Modifier.fillMaxWidth().offset { androidx.compose.ui.unit.IntOffset(0, ((labelBottom + pageHeight) / 2f - keyPx / 2f).toInt()) },
            horizontalArrangement = Arrangement.spacedBy(40.dp, Alignment.CenterHorizontally),
        ) {
            ArrowKey(OneUiIcons.ArrowBack, t(R.string.id_move_left), enabled = at > 0) { move(at - 1) }
            ArrowKey(OneUiIcons.ArrowForward, t(R.string.id_move_right), enabled = at < cards.lastIndex) { move(at + 1) }
        }
    }
    }

    val card = current
    if (renaming && card != null) {
        var name by remember { mutableStateOf(card.title) }
        OneUiDialog(
            t(R.string.id_rename), onDismiss = { renaming = false },
            buttons = listOf(t(R.string.ui_cancel) to { renaming = false }, t(R.string.dns_save) to { IdStore.rename(context, card.id, name.trim()); renaming = false }),
        ) { NameField(name, { name = it.take(40) }, popup = true) }
    }
    if (deleting && card != null) OneUiDialog(
        t(R.string.card_delete, card.title), onDismiss = { deleting = false },
        buttons = listOf(t(R.string.ui_cancel) to { deleting = false }, t(R.string.pdf_delete) to { deleting = false; IdStore.delete(context, card.id) }),
    ) {
        Text(t(R.string.id_both_photos_are_removed_from_this_phon), fontSize = 15.sp, color = c.textSecondary)
    }
}

/** Counter's round key, grey, with a ‹ or › in it (Rearrange: moves the card in view). Faded at the ends. */
@Composable
private fun ArrowKey(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = OneUi.colors
    Box(
        Modifier.size(72.dp).graphicsLayer { alpha = if (enabled) 1f else 0.4f }.clip(CircleShape).background(c.tonal)
            .clickable(enabled = enabled, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = c.text, modifier = Modifier.size(30.dp)) }
}

/** A card that turns over the way you swipe: down and its top comes towards you, up and its bottom does. */
@Composable
private fun FlipCard(card: IdCard, turns: Int, hidden: Boolean = false, onReveal: () -> Unit = {}, onSwipe: (down: Boolean) -> Unit) {
    val c = OneUi.colors
    val angle by animateFloatAsState(turns * 180f, tween(440, easing = com.tools.app.ui.theme.OneUiEasing), label = "flip")
    // The nearest half-turn decides which face is visible; the face is drawn relative to it so it never shows mirrored.
    val half = kotlin.math.round(angle / 180f).toInt()
    val back = Math.floorMod(half, 2) == 1 && card.hasBack
    // Both faces decoded up front, so the turn swaps pictures at its edge-on moment without a blank frame (each face
    // used to be decrypted only once it came round, showing the bare card for a moment).
    val context = LocalContext.current
    val rev = IdStore.revision.intValue
    val front by produceState<Bitmap?>(null, card.id, rev) { value = withContext(Dispatchers.IO) { IdStore.image(context, card.id, false) } }
    val reverse by produceState<Bitmap?>(null, card.id, card.hasBack, rev) {
        value = if (card.hasBack) withContext(Dispatchers.IO) { IdStore.image(context, card.id, true) } else null
    }
    // Half way through a turn the card dips a little (it's lifted off the screen to turn), then settles back.
    val lift = kotlin.math.sin(Math.PI * (angle / 180f - kotlin.math.floor(angle / 180f))).toFloat()
    // Blurred (⋮ › Blur until tapped): one tap shows it until Virtual cards is opened again.
    val blur by animateFloatAsState(if (hidden) 1f else 0f, tween(320, easing = com.tools.app.ui.theme.OneUiEasing), label = "blur")
    Box(contentAlignment = Alignment.Center) {
        CardFace(
            card, image = if (back) reverse else front, crop = true, blur = blur,
            modifier = Modifier.fillMaxWidth().aspectRatio(CardRatio)
                .pointerInput(card.id, hidden) { if (hidden) detectTapGestures { onReveal() } }
                .pointerInput(card.id) {
                    var dy = 0f
                    detectVerticalDragGestures(onDragStart = { dy = 0f }, onDragEnd = { if (kotlin.math.abs(dy) > 50f) onSwipe(dy > 0f) }) { _, d -> dy += d }
                }
                .graphicsLayer {
                    rotationX = -(angle - half * 180f)
                    cameraDistance = 14f * density
                    scaleX = 1f - 0.06f * lift; scaleY = scaleX
                }
                .shadow(10.dp, CardShape, ambientColor = Color(0x88000000), spotColor = Color(0xAA000000))
                .clip(CardShape)
                .border(1.dp, com.tools.app.ui.pillEdge(c.isDark), CardShape),
        )
        if (blur > 0f) Column(
            Modifier.graphicsLayer { alpha = blur }, horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            androidx.compose.material3.Icon(Icons.Rounded.VisibilityOff, null, tint = Color.White, modifier = Modifier.size(30.dp))
            Text(t(R.string.id_tap_to_show), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

/** Page indicator: round dots, the current card's brighter (it eases across as you swipe). */
@Composable
private fun PageCapsules(count: Int, current: Int) {
    val c = OneUi.colors
    Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val a by androidx.compose.animation.core.animateFloatAsState(if (i == current) 1f else 0.3f, tween(260, easing = com.tools.app.ui.theme.OneUiEasing), label = "dot")
            Box(Modifier.size(7.dp).clip(CircleShape).background(c.text.copy(alpha = a)))
        }
    }
}

/** One side of a card, decrypted in memory for display. */
@Composable
private fun CardFace(card: IdCard, image: Bitmap?, modifier: Modifier = Modifier, crop: Boolean = false, blur: Float = 0f) {
    val c = OneUi.colors
    Box(modifier.background(c.card), contentAlignment = Alignment.Center) {
        val b = image
        if (b != null) Image(
            b.asImageBitmap(), card.title,
            contentScale = if (crop) ContentScale.Crop else ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().aspectRatio(CardRatio)
                .then(if (blur > 0f) Modifier.blur((28 * blur).dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Rectangle) else Modifier),
        )
        // Android 11 and older can't blur: a dark veil instead, so nothing shows through.
        if (blur > 0f) Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = blur * if (android.os.Build.VERSION.SDK_INT >= 31) 0.25f else 0.92f)))
    }
}

// ---------------------------------------------------------------- add

@Composable
private fun AddCard(shared: ByteArray?, onDone: () -> Unit, editing: IdCard? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(editing?.title ?: "") }
    var front by remember { mutableStateOf(shared) }
    var back by remember { mutableStateOf<ByteArray?>(null) }
    // Editing: the card's own photos to start with; only the sides you change are saved again (no re-encoding).
    var frontChanged by remember { mutableStateOf(false) }
    var backChanged by remember { mutableStateOf(false) }
    if (editing != null) androidx.compose.runtime.LaunchedEffect(editing.id) {
        withContext(Dispatchers.IO) {
            val f = IdStore.bytes(context, editing.id, false)
            val b = if (editing.hasBack) IdStore.bytes(context, editing.id, true) else null
            withContext(Dispatchers.Main) { if (!frontChanged) front = f; if (!backChanged) back = b }
        }
    }
    var pickingBack by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var side by rememberSaveable { mutableStateOf(0) }
    // Every photo goes through the corner editor first: drag its corners onto the card's edges and it's straightened
    // to an ID card's proportions (a shared photo too, straight away).
    var straightening by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        IdStore.picking = false
        if (uri != null) scope.launch {
            straightening = withContext(Dispatchers.IO) { runCatching { com.tools.app.ui.Images.load(context, uri, 3000) }.getOrNull() }
        }
    }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val shared = shared ?: return@LaunchedEffect
        pickingBack = false
        straightening = withContext(Dispatchers.IO) { decode(shared) }
    }
    straightening?.let { bmp ->
        BackHandler { straightening = null }
        com.tools.app.crop.CornerCropPage(
            title = t(R.string.id_adjust_corners), picture = bmp, onBack = { straightening = null },
            doneLabel = t(R.string.home_done), aspect = com.tools.app.ui.Perspective.CARD_ASPECT,
        ) { flat ->
            scope.launch {
                val bytes = withContext(Dispatchers.Default) { jpeg(flat) }
                if (pickingBack) { back = bytes; backChanged = true; side = 1 } else { front = bytes; frontChanged = true; side = 0 }
                straightening = null
            }
        }
        return
    }
    fun pick(isBack: Boolean) {
        pickingBack = isBack; IdStore.picking = true
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    OneUiScaffold(title = if (editing != null) t(R.string.id_edit_card) else t(R.string.card_add_card), onBack = onDone, actions = { com.tools.app.ui.TipsMenu(ID_TIPS) }) {
        // Front | Back, like the Compressor's Video | Audio | Photo, over one photo slot for the chosen side.
        item("side") {
            Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                com.tools.app.ui.SegmentedControl(listOf(t(R.string.id_front), t(R.string.id_back)), if (side == 0) 0 else 1, { side = it })
            }
        }
        item("photo") {
            if (side == 0) PhotoSlot(null, front, onPick = { pick(false) })
            else PhotoSlot(null, back, onPick = { pick(true) }, onClear = back?.let { { back = null; backChanged = true } }, hint = t(R.string.id_optional))
        }
        // The name goes under the photo, centred, just where the cards page shows it; Save sits beside it on the
        // line, so it's in reach without scrolling.
        item("name") {
            Box(Modifier.fillMaxWidth()) {
                CardNameField(name, { name = it.take(40) })
                PillButton(
                    if (saving) t(R.string.video_saving) else t(R.string.dns_save),
                    enabled = front != null && name.isNotBlank() && !saving,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 20.dp, end = 20.dp),
                    onClick = {
                        val f = front ?: return@PillButton
                        saving = true
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                if (editing == null) IdStore.add(context, name.trim(), f, back)
                                else {
                                    if (name.trim() != editing.title) IdStore.rename(context, editing.id, name.trim())
                                    if (frontChanged) IdStore.replace(context, editing.id, false, f)
                                    val b = back
                                    if (backChanged) { if (b != null) IdStore.replace(context, editing.id, true, b) else if (editing.hasBack) IdStore.removeBack(context, editing.id) }
                                }
                            }
                            onDone()
                        }
                    },
                )
            }
        }
    }
}

/** A picked photo (or the place to pick one), at card proportions. */
@Composable
private fun PhotoSlot(label: String?, image: ByteArray?, onPick: () -> Unit, onClear: (() -> Unit)? = null, hint: String? = null) {
    val c = OneUi.colors
    val bmp = remember(image) { image?.let { runCatching { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) }.getOrNull() } }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        if (label != null || onClear != null) Row(Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label.orEmpty(), fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = c.textSecondary, modifier = Modifier.weight(1f))
            if (onClear != null) Text(
                t(R.string.audio_remove), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = c.accent,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onClear).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        Box(
            Modifier.align(Alignment.CenterHorizontally).then(landscapeCardWidth()?.let { Modifier.widthIn(max = it) } ?: Modifier)
                .fillMaxWidth().aspectRatio(CardRatio).clip(CardShape)
                .then(if (bmp == null) Modifier.background(c.card).border(1.dp, c.divider, CardShape) else Modifier)
                .clickable(onClick = onPick),
            contentAlignment = Alignment.Center,
        ) {
            if (bmp != null) Image(bmp.asImageBitmap(), label ?: t(R.string.compress_photo), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(CardRatio))
            else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(OneUiIcons.AddPhoto, null, tint = c.textSecondary, modifier = Modifier.size(34.dp))
                Text(t(R.string.id_choose_from_photos), fontSize = 14.sp, color = c.textSecondary, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                if (hint != null) Text(hint, fontSize = 12.5.sp, color = c.textSecondary.copy(alpha = 0.7f), modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

/** The card's name, typed under its photo: centred and bold like the cards page, over a short hairline. */
@Composable
private fun CardNameField(value: String, onChange: (String) -> Unit) {
    val c = OneUi.colors
    Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth(0.5f), contentAlignment = Alignment.Center) {
            if (value.isEmpty()) Text(t(R.string.card_card_name), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
            BasicTextField(
                value, onChange, singleLine = true,
                textStyle = TextStyle(fontFamily = SamsungFont, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.text, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            )
        }
        Box(Modifier.width(150.dp).height(1.dp).background(com.tools.app.ui.pillEdge(c.isDark)))
        Text(t(R.string.id_e_g_driver_s_license), fontSize = 13.sp, color = c.textSecondary, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun NameField(value: String, onChange: (String) -> Unit, popup: Boolean = false) {
    val c = OneUi.colors
    Box(
        Modifier.fillMaxWidth().height(48.dp).textBox(popup = popup)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) Text(t(R.string.id_name_e_g_driver_s_license), fontSize = 16.sp, color = c.textSecondary)
        BasicTextField(
            value, onChange, singleLine = true,
            textStyle = TextStyle(fontFamily = SamsungFont, fontSize = 16.sp, color = c.text),
            cursorBrush = SolidColor(c.accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** A straightened card photo as JPEG, for IdStore (which encrypts it). */
private fun jpeg(b: android.graphics.Bitmap): ByteArray =
    java.io.ByteArrayOutputStream().also { b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, it) }.toByteArray()

/** A shared photo's bytes as a bitmap, upright (EXIF applied), at most 3000 px. */
private fun decode(bytes: ByteArray): android.graphics.Bitmap? = runCatching {
    android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(java.nio.ByteBuffer.wrap(bytes))) { d, info, _ ->
        d.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
        val m = maxOf(info.size.width, info.size.height)
        if (m > 3000) d.setTargetSize(info.size.width * 3000 / m, info.size.height * 3000 / m)
    }
}.getOrNull()

private fun read(context: android.content.Context, uri: Uri): ByteArray? =
    runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()

/** Virtual cards' explanations, in ⋮ › Tips on the cards and Add card pages. */
private val ID_TIPS = listOf(
    com.tools.app.ui.Tip(t(R.string.id_your_ids_front_and_back), t(R.string.id_keep_a_copy_of_your_ids_here_they_re_l)),
    com.tools.app.ui.Tip(t(R.string.id_crop_in_gallery_first), t(R.string.id_crop_and_straighten_the_photos_in_gall)),
    com.tools.app.ui.Tip(t(R.string.id_turn_a_card_over), t(R.string.id_swipe_down_or_up_on_a_card_to_see_its)),
    com.tools.app.ui.Tip(t(R.string.id_tip_edit_title), t(R.string.id_tip_edit)),
    com.tools.app.ui.Tip(t(R.string.id_tip_blur_title), t(R.string.id_tip_blur)),
)

/**
 * In landscape (a short screen) the widest card that still fits the height: the screen less the toolbar, the pager's
 * padding and the dots and name under the card. null in portrait, where cards keep Wallet's width.
 */
@Composable
private fun landscapeCardWidth(): androidx.compose.ui.unit.Dp? {
    val h = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp
    if (h >= com.tools.app.ui.CompactHeight) return null
    // 10 % under the tallest that fits, so the card doesn't crowd the short screen.
    return ((h - 64.dp - 20.dp - 80.dp) * CardRatio * 0.9f).coerceAtLeast(200.dp)
}
