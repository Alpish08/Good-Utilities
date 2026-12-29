package com.tools.app.texteditor

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.StrikethroughS
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.tools.app.R
import com.tools.app.reader.ReaderBar
import com.tools.app.reader.TBlockView
import com.tools.app.reader.parseText
import com.tools.app.ui.OneUiDialog
import com.tools.app.ui.OneUiIcons
import com.tools.app.ui.OverflowMenu
import com.tools.app.ui.Tip
import com.tools.app.ui.ToolbarIcon
import com.tools.app.ui.landscapeSafe
import dev.chrisbanes.haze.hazeSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import com.tools.app.ui.t
import com.tools.app.ui.theme.OneUi
import com.tools.app.ui.theme.OneUiTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Text editor's window: opened from the tool's page, or by "Open with" from My Files and other apps. */
class TextEditorActivity : ComponentActivity() {
    private var path by mutableStateOf<String?>(null)
    private var uri by mutableStateOf<Uri?>(null)
    private var opened by mutableIntStateOf(0)
    private var dark by mutableStateOf(false)

    /** Status and navigation bar icons to suit the page: dark icons on the light page, light on the dark one. */
    private fun bars() {
        val t = android.graphics.Color.TRANSPARENT
        val style = if (dark) androidx.activity.SystemBarStyle.dark(t) else androidx.activity.SystemBarStyle.light(t, t)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        dark = TextFile.dark(this)
        bars()
        super.onCreate(savedInstanceState)
        take(intent)
        setContent {
            OneUiTheme(darkOverride = dark) {
                androidx.compose.runtime.key(opened) {
                    TextEditorScreen(path, uri, onClose = { finish() }, dark = dark, onDark = { dark = it; TextFile.setDark(this, it); bars() })
                }
            }
        }
    }

    private fun take(i: Intent?) {
        path = i?.getStringExtra(EXTRA_PATH)
        uri = if (path != null) null else i?.data ?: i?.getParcelableExtra(Intent.EXTRA_STREAM)
        val u = uri
        if (u != null && u.scheme == "content" && (i?.flags ?: 0) and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION != 0) {
            runCatching { contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
        }
        opened++
    }

    companion object {
        const val EXTRA_PATH = "path"

        /** Opens a file (by path, or content address) or, with neither, a new one. */
        fun open(c: android.content.Context, path: String?, uri: Uri?) {
            val i = Intent(c, TextEditorActivity::class.java)
            if (path != null) i.putExtra(EXTRA_PATH, path)
            else if (uri != null) i.setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            c.startActivity(i)
        }
    }
}

internal fun editorTips() = listOf(
    Tip(t(R.string.home_text_editor), t(R.string.te_tip_any_file)),
    Tip(t(R.string.te_markdown), t(R.string.te_tip_markdown)),
    Tip(t(R.string.te_saving), t(R.string.te_tip_saving)),
    Tip(t(R.string.te_tip_copy_title), t(R.string.te_tip_copy)),
)

@Composable
fun TextEditorScreen(path: String?, uri: Uri?, onClose: () -> Unit, dark: Boolean = false, onDark: (Boolean) -> Unit = {}) {
    val ctx = LocalContext.current
    val c = OneUi.colors
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var doc by remember { mutableStateOf<TextDoc?>(null) }
    var value by remember { mutableStateOf(TextFieldValue("")) }
    var saved by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf<String?>(null) }
    var binaryAsk by remember { mutableStateOf<TextFile.Loaded?>(null) }
    val undo = remember { mutableStateListOf<TextFieldValue>() }
    val redo = remember { mutableStateListOf<TextFieldValue>() }
    var lastEdit by remember { mutableStateOf(0L) }
    var wrap by remember { mutableStateOf(TextFile.wrap(ctx)) }
    var whatsapp by remember { mutableStateOf(TextFile.whatsapp(ctx)) }
    val numbers = true
    var preview by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<IntRange>>(emptyList()) }
    var current by remember { mutableIntStateOf(-1) }
    var closeAsk by remember { mutableStateOf(false) }
    var closeAfterSave by remember { mutableStateOf(false) }

    LaunchedEffect(path, uri) {
        if (path == null && uri == null) { doc = TextDoc.untitled(t(R.string.te_untitled)); return@LaunchedEffect }
        val r = withContext(Dispatchers.IO) { runCatching { TextFile.open(ctx, path, uri) } }
        r.onSuccess { l ->
            if (l.binary) binaryAsk = l
            else { doc = l.doc; value = TextFieldValue(l.text); saved = l.text; TextFile.remember(ctx, l.doc) }
        }.onFailure {
            // Can't open it (too big, unreadable): say why in a toast and leave, rather than an error page.
            android.widget.Toast.makeText(ctx, if (it is TextFile.TooBig) t(R.string.te_too_big) else t(R.string.te_cant_open), android.widget.Toast.LENGTH_LONG).show()
            onClose()
        }
    }

    val d = doc
    val dirty = d != null && value.text != saved

    fun change(v: TextFieldValue) {
        if (v.text != value.text) {
            val now = System.currentTimeMillis()
            // Typing in one go is one Undo step; a pause (or a new line) starts the next.
            if (undo.isEmpty() || now - lastEdit > 900 || v.text.length - value.text.length == 1 && v.text.getOrNull(v.selection.start - 1) == '\n') {
                undo.add(value); if (undo.size > 300) undo.removeAt(0)
            }
            lastEdit = now; redo.clear()
        }
        value = v
    }

    fun write(to: Uri? = null) {
        val doc0 = doc ?: return
        val text = value.text
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { TextFile.save(ctx, doc0, text, to) } }
            r.onSuccess { nd ->
                if (nd.charset != doc0.charset) Toast.makeText(ctx, t(R.string.te_saved_utf8), Toast.LENGTH_SHORT).show()
                else Toast.makeText(ctx, t(R.string.te_saved), Toast.LENGTH_SHORT).show()
                doc = nd; saved = text; TextFile.remember(ctx, nd)
                if (closeAfterSave) onClose()
            }.onFailure { Toast.makeText(ctx, t(R.string.te_cant_save), Toast.LENGTH_LONG).show(); closeAfterSave = false }
        }
    }
    val saveAs = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { u ->
        if (u == null) { closeAfterSave = false; return@rememberLauncherForActivityResult }
        runCatching { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
        write(u)
    }
    fun save() { val doc0 = doc ?: return; if (doc0.isNew) saveAs.launch(doc0.name + ".md") else write() }

    BackHandler {
        when {
            searching -> searching = false
            dirty -> closeAsk = true
            else -> onClose()
        }
    }

    // Line starts, for line numbers and "Ln · Col".
    val starts = remember(value.text) {
        val s = value.text; val out = ArrayList<Int>(s.length / 30 + 1); out.add(0)
        for (i in s.indices) if (s[i] == '\n') out.add(i + 1)
        out.toIntArray()
    }
    fun lineOf(offset: Int): Int { var lo = 0; var hi = starts.size - 1; while (lo < hi) { val m = (lo + hi + 1) / 2; if (starts[m] <= offset) lo = m else hi = m - 1 }; return lo }

    // Search: every match, the current one selected and scrolled to.
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()
    var viewH by remember { mutableIntStateOf(0) }
    LaunchedEffect(searching, query, value.text) {
        if (!searching || query.isEmpty()) { hits = emptyList(); current = -1; return@LaunchedEffect }
        delay(200)
        val found = withContext(Dispatchers.Default) {
            val out = ArrayList<IntRange>(); val tx = value.text; var at = tx.indexOf(query, ignoreCase = true)
            while (at >= 0 && out.size < 5000) { out.add(at until at + query.length); at = tx.indexOf(query, at + query.length, ignoreCase = true) }
            out
        }
        hits = found
        if (current !in found.indices) current = if (found.isEmpty()) -1 else found.indexOfFirst { it.first >= value.selection.min }.coerceAtLeast(0)
    }
    LaunchedEffect(current, hits) {
        val h = hits.getOrNull(current) ?: return@LaunchedEffect
        val l = layout ?: return@LaunchedEffect
        if (h.last < l.layoutInput.text.length) {
            val y = l.getLineTop(l.getLineForOffset(h.first)).toInt()
            vScroll.animateScrollTo((y - viewH / 3).coerceAtLeast(0))
        }
    }

    // Light like a sheet of paper (Samsung Notes' page) unless ⋮ › Turn on dark mode.
    val paper = if (dark) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White
    val band = if (dark) androidx.compose.ui.graphics.Color(0xFF111113) else androidx.compose.ui.graphics.Color(0xFFF5F5F7)
    val rule = if (dark) androidx.compose.ui.graphics.Color(0xFF26262A) else androidx.compose.ui.graphics.Color(0xFFE4E4E8)
    val haze = remember { dev.chrisbanes.haze.HazeState() }
    val statusTop = androidx.compose.foundation.layout.WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topInset = statusTop + com.tools.app.reader.BarHeight

    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().background(paper).landscapeSafe().imePadding()) {
    Box(Modifier.weight(1f).fillMaxWidth()) {
        val err = failed
        if (err != null) {
            Box(Modifier.fillMaxSize().padding(top = topInset), contentAlignment = Alignment.Center) {
                com.tools.app.ui.EmptyState(Icons.Rounded.Edit, t(R.string.home_text_editor), err, t(R.string.ui_close), onClose)
            }
        } else if (preview && d != null) {
            val blocks = remember(value.text) { parseText(value.text, true) }
            val side = ((androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp - com.tools.app.reader.ReadingWidth) / 2).coerceAtLeast(20).dp
            LazyColumn(
                // On the light page grey, so code blocks and tables (white cards) stand out, as in Document reader.
                Modifier.fillMaxSize().background(c.background).hazeSource(haze),
                contentPadding = PaddingValues(start = side, end = side, top = topInset + 8.dp, bottom = 32.dp),
            ) {
                items(blocks.size) { i -> TBlockView(blocks[i], blocks[i].text, 16f) }
            }
        } else BoxWithConstraints(Modifier.fillMaxSize().hazeSource(haze)) {
            viewH = constraints.maxHeight
            val prose = d?.markdown == true || d?.name?.substringAfterLast('.', "txt")?.lowercase() in setOf("txt", "text", "log")
            val style = TextStyle(
                color = c.text, fontSize = 15.sp, lineHeight = 1.45.em,
                // Each line's text centred in its band. Samsung's font has a tall ascent (room above the capitals), so plain
                // centring leaves the letters low (measured 25 px above, 11 below); the line's extra room goes mostly
                // below the letters instead.
                lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                    androidx.compose.ui.text.style.LineHeightStyle.Alignment(0.2f), androidx.compose.ui.text.style.LineHeightStyle.Trim.None,
                ),
                fontFamily = if (prose) com.tools.app.ui.theme.SamsungFont else FontFamily.Monospace,
            )
            val look = remember(d?.markdown, hits, current, c.accent, whatsapp) {
                EditorLook(d?.markdown == true, c.accent, c.textSecondary, c.textSecondary.copy(alpha = 0.16f), hits, current, whatsapp)
            }
            val measurer = rememberTextMeasurer()
            val digits = starts.size.toString().length.coerceAtLeast(2)
            val gutterW = if (numbers) (digits * 9 + 24).dp else 0.dp
            val numberStyle = TextStyle(color = c.text.copy(alpha = 0.62f), fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            val padTop = with(density) { 8.dp.toPx() }
            val insetPx = with(density) { topInset.toPx() }
            val fieldMinH = with(density) { constraints.maxHeight.toDp() } - topInset
            val viewW = with(density) { constraints.maxWidth.toDp() }
            Row(
                Modifier.fillMaxSize().verticalScroll(vScroll).padding(top = topInset).drawBehind {
                    // Every line on its own band (white, then a touch darker) with a hairline under it; the cursor's line
                    // tinted; numbers in the gutter. Only what's on screen is drawn, so long files stay smooth.
                    val lay = layout ?: return@drawBehind
                    if (lay.layoutInput.text.length != value.text.length) return@drawBehind
                    val gx = gutterW.toPx()
                    val top = (vScroll.value - insetPx - padTop).coerceAtLeast(0f)
                    var line = lineOf(lay.getLineStart(lay.getLineForVerticalPosition(top)))
                    while (line < starts.size) {
                        val s = starts[line]
                        val e = if (line + 1 < starts.size) starts[line + 1] - 1 else value.text.length
                        val first = lay.getLineForOffset(s)
                        val y0 = padTop + lay.getLineTop(first)
                        val y1 = padTop + lay.getLineBottom(lay.getLineForOffset(e))
                        if (y0 > top + padTop + viewH) break
                        // Each line's band and rule run the full width, numbers included (no separate column).
                        if (line % 2 == 1) drawRect(band, Offset(0f, y0), Size(size.width, y1 - y0))
                        drawLine(rule, Offset(0f, y1), Offset(size.width, y1), 1f)
                        if (numbers) {
                            val m = measurer.measure("${line + 1}.", numberStyle)
                            val rowH = lay.getLineBottom(first) - lay.getLineTop(first)
                            drawText(m, topLeft = Offset(gx - m.size.width - 10.dp.toPx(), y0 + (rowH - m.size.height) / 2))
                        }
                        line++
                    }
                },
            ) {
                if (numbers) Box(Modifier.width(gutterW))
                Box(Modifier.weight(1f).then(if (!wrap) Modifier.horizontalScroll(hScroll) else Modifier)) {
                    BasicTextField(
                        value, ::change,
                        textStyle = style,
                        cursorBrush = SolidColor(c.accent),
                        visualTransformation = look,
                        onTextLayout = { layout = it },
                        modifier = Modifier.padding(start = if (numbers) 8.dp else 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
                            .then(if (wrap) Modifier.fillMaxWidth() else Modifier.widthIn(min = viewW - gutterW - 24.dp))
                            .heightIn(min = fieldMinH - 16.dp),
                    )
                }
            }
        }

        // Lines not wrapped: while you scroll sideways, a thin One UI scrollbar along the bottom shows where you are.
        if (!wrap && !preview && failed == null && hScroll.maxValue > 0) {
            val shown by androidx.compose.animation.core.animateFloatAsState(
                if (hScroll.isScrollInProgress) 1f else 0f,
                androidx.compose.animation.core.tween(if (hScroll.isScrollInProgress) 120 else 600, delayMillis = if (hScroll.isScrollInProgress) 0 else 700),
                label = "hbar",
            )
            val thumb = c.text.copy(alpha = 0.35f)
            androidx.compose.foundation.Canvas(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(10.dp)) {
                if (shown <= 0f) return@Canvas
                val left = 16.dp.toPx(); val track = size.width - left * 2
                val view = size.width
                val frac = view / (view + hScroll.maxValue)
                val w = (track * frac).coerceAtLeast(36.dp.toPx())
                val x = left + (track - w) * (hScroll.value.toFloat() / hScroll.maxValue)
                drawRoundRect(thumb.copy(alpha = thumb.alpha * shown), Offset(x, 2.dp.toPx()), Size(w, 4.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
            }
        }

        // The document viewers' header: frosted over what scrolls under it, always shown.
        if (searching) {
            com.tools.app.reader.FieldSearchBar(
                query, { query = it; current = -1 },
                status = when { query.isEmpty() -> ""; hits.isEmpty() -> t(R.string.reader_no_results); else -> t(R.string.reader_of, current + 1, hits.size) },
                hasResults = hits.isNotEmpty(),
                onPrev = { if (hits.isNotEmpty()) current = (current - 1 + hits.size) % hits.size },
                onNext = { if (hits.isNotEmpty()) current = (current + 1) % hits.size },
                onClose = { searching = false }, alpha = 1f,
            )
        } else {
            ReaderBar(d?.name ?: "", onBack = { if (dirty) closeAsk = true else onClose() }, tint = paper) {
                if (!preview) {
                    ToolbarIcon(OneUiIcons.Undo, t(R.string.reader_undo), 24.dp, undo.isNotEmpty()) {
                        if (undo.isNotEmpty()) { redo.add(value); value = undo.removeAt(undo.lastIndex); lastEdit = 0 }
                    }
                    ToolbarIcon(OneUiIcons.Redo, t(R.string.pdf_redo), 24.dp, redo.isNotEmpty()) {
                        if (redo.isNotEmpty()) { undo.add(value); value = redo.removeAt(redo.lastIndex); lastEdit = 0 }
                    }
                }
                OverflowMenu(listOfNotNull(
                    (if (preview) t(R.string.te_edit) to { preview = false } else t(R.string.te_preview) to { preview = true; searching = false })
                        .takeIf { d != null },
                    t(R.string.dns_save) to { save() },
                    t(R.string.te_save_as) to { saveAs.launch(d?.let { if (it.isNew) it.name + ".md" else it.name } ?: "") },
                    (t(R.string.home_search) to { searching = true; preview = false }).takeIf { d != null },
                    t(R.string.video_share) to { share(ctx, d, value.text, dirty) },
                    t(R.string.te_copy_all) to {
                        ctx.getSystemService(android.content.ClipboardManager::class.java)
                            .setPrimaryClip(android.content.ClipData.newPlainText(d?.name ?: "", value.text))
                        // Android 13+ confirms copies itself.
                        if (android.os.Build.VERSION.SDK_INT < 33) Toast.makeText(ctx, t(R.string.reader_copied), Toast.LENGTH_SHORT).show()
                    },
                    (if (wrap) t(R.string.te_dont_wrap) else t(R.string.te_wrap)) to { wrap = !wrap; TextFile.setWrap(ctx, wrap) },
                    (if (dark) t(R.string.te_dark_off) else t(R.string.te_dark_on)) to { onDark(!dark) },
                    com.tools.app.ui.tipsItem(editorTips()),
                ))
            }
        }
    }

    // Samsung Notes' toolbar: a grey strip with hairlines and small One UI line buttons. The buttons scroll from edge
    // to edge (like Color picker's colours), so the last ones slide off the side instead of being cut off by a margin.
    if (d != null && failed == null && !preview) {
        val tools = if (dark) androidx.compose.ui.graphics.Color(0xFF1C1C1E) else androidx.compose.ui.graphics.Color(0xFFF4F4F6)
        Row(
            Modifier.fillMaxWidth().background(tools)
                .drawBehind { drawLine(rule, Offset(0f, 0f), Offset(size.width, 0f), 1f); drawLine(rule, Offset(0f, size.height), Offset(size.width, size.height), 1f) }
                .height(42.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            // WhatsApp formatting (the last button): single marks, and no headings, checklists or links there.
            FormatButton(OneUiIcons.MdBold, t(R.string.te_bold)) { change(MdFormat.wrap(value, if (whatsapp) "*" else "**")) }
            FormatButton(OneUiIcons.MdItalic, t(R.string.te_italic)) { change(MdFormat.wrap(value, if (whatsapp) "_" else "*")) }
            FormatButton(OneUiIcons.MdStrike, t(R.string.te_strike)) { change(MdFormat.wrap(value, if (whatsapp) "~" else "~~")) }
            FormatButton(OneUiIcons.MdHeading, t(R.string.te_heading), enabled = !whatsapp) { change(MdFormat.linePrefix(value, "## ")) }
            FormatButton(OneUiIcons.MdChecklist, t(R.string.te_checklist), enabled = !whatsapp) { change(MdFormat.linePrefix(value, "- [ ] ")) }
            FormatButton(OneUiIcons.MdBullets, t(R.string.te_list)) { change(MdFormat.linePrefix(value, "- ")) }
            FormatButton(OneUiIcons.MdNumbers, t(R.string.te_numbered)) { change(MdFormat.linePrefix(value, "1. ")) }
            FormatButton(OneUiIcons.MdQuote, t(R.string.te_quote)) { change(MdFormat.linePrefix(value, "> ")) }
            FormatButton(OneUiIcons.MdCode, t(R.string.te_code)) { change(MdFormat.wrap(value, "`")) }
            FormatButton(OneUiIcons.MdLink, t(R.string.te_link), enabled = !whatsapp) {
                val v = MdFormat.wrap(value, "[", "](https://)", t(R.string.te_link_text))
                change(v.copy(selection = TextRange(v.selection.end + 2, v.selection.end + 10)))
            }
            // Alternative formatting: a circle, filled while WhatsApp's marks are on.
            val waLabel = t(R.string.te_whatsapp_formatting)
            Box(
                Modifier.size(32.dp).clip(CircleShape).clickable(onClickLabel = waLabel) {
                    whatsapp = !whatsapp; TextFile.setWhatsapp(ctx, whatsapp)
                    Toast.makeText(ctx, t(if (whatsapp) R.string.te_whatsapp_on else R.string.te_whatsapp_off), Toast.LENGTH_SHORT).show()
                }.semantics { contentDescription = waLabel; stateDescription = if (whatsapp) "On" else "Off" },
                contentAlignment = Alignment.Center,
            ) {
                val ink = c.text
                androidx.compose.foundation.Canvas(Modifier.size(20.dp)) {
                    val r = 5.1.dp.toPx() // 60 % of the first 8.5 dp
                    if (whatsapp) drawCircle(ink, r) else drawCircle(ink, r - 0.8.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(1.6.dp.toPx()))
                }
            }
        }
    }
    Box(Modifier.fillMaxWidth().navigationBarsPadding())
    }

    binaryAsk?.let { l ->
        OneUiDialog(
            t(R.string.te_not_text_title, l.doc.name), onDismiss = { binaryAsk = null; onClose() },
            buttons = listOf(t(R.string.ui_cancel) to { binaryAsk = null; onClose() }, t(R.string.te_open_anyway) to {
                binaryAsk = null; doc = l.doc; value = TextFieldValue(l.text); saved = l.text
            }),
        ) { Text(t(R.string.te_not_text_body), fontSize = 15.sp, color = c.textSecondary) }
    }
    if (closeAsk && d != null) OneUiDialog(
        t(R.string.te_save_changes, d.name), onDismiss = { closeAsk = false },
        buttons = listOf(
            t(R.string.te_discard) to { closeAsk = false; onClose() },
            t(R.string.ui_cancel) to { closeAsk = false },
            t(R.string.dns_save) to { closeAsk = false; closeAfterSave = true; save() },
        ),
    ) { Text(t(R.string.te_unsaved_body), fontSize = 15.sp, color = c.textSecondary) }
}

@Composable
private fun FormatButton(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val c = OneUi.colors
    // Samsung Notes' toolbar buttons: 32 dp, 22 dp glyphs, greyed out when there's nothing to do.
    Box(
        Modifier.size(32.dp).clip(CircleShape).clickable(enabled = enabled, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = if (enabled) c.text else c.text.copy(alpha = 0.3f), modifier = Modifier.size(22.dp)) }
}

/** The saved file when it's up to date (so it keeps its name and type), otherwise the text itself. */
private fun share(ctx: android.content.Context, d: TextDoc?, text: String, dirty: Boolean) {
    val uri = if (d == null || dirty) null else d.file?.let { f -> runCatching { androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f) }.getOrNull() } ?: d.uri
    val send = Intent(Intent.ACTION_SEND)
    if (uri != null) send.setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    else send.setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    ctx.startActivity(Intent.createChooser(send, d?.name))
}
