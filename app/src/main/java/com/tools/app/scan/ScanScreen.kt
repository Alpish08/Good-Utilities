package com.tools.app.scan

import android.content.Context
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tools.app.R
import com.tools.app.Storage
import com.tools.app.print.OneUiField
import com.tools.app.print.SegRow
import com.tools.app.ui.CardDivider
import com.tools.app.ui.ListRow
import com.tools.app.ui.OneUiDialog
import com.tools.app.ui.OneUiIcons
import com.tools.app.ui.OneUiScaffold
import com.tools.app.ui.PillButton
import com.tools.app.ui.RadioDot
import com.tools.app.ui.card
import com.tools.app.ui.popupOption
import com.tools.app.ui.popupScroll
import com.tools.app.ui.sectionLabel
import com.tools.app.ui.t
import com.tools.app.ui.theme.OneUi
import com.tools.app.ui.tp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** A scanned page: the scanner's JPEG, kept in the cache until it's saved or cleared. */
data class ScanPage(val file: File, val dpi: Int)

sealed interface ScanStatus {
    data object Idle : ScanStatus
    data class Scanning(val page: Int) : ScanStatus
    data class Failed(val message: String) : ScanStatus
}

/**
 * The scanner, the options and the pages so far. Lives as long as the app does, so leaving the page (or a scan that
 * takes a while on the feeder) doesn't lose anything.
 */
object ScanSession {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    var scanner by mutableStateOf<Scanner?>(null); private set
    var caps by mutableStateOf<ScannerCaps?>(null); private set
    var connecting by mutableStateOf(false); private set
    var unreachable by mutableStateOf(false); private set
    var source by mutableStateOf(Source.Glass); private set
    var gray by mutableStateOf(false); private set
    var dpi by mutableStateOf(300); private set
    var pdf by mutableStateOf(true); private set
    val pages = mutableStateListOf<ScanPage>()
    var status by mutableStateOf<ScanStatus>(ScanStatus.Idle); private set
    var saving by mutableStateOf(false); private set
    private var job: Job? = null
    private var cancelJob: (() -> Unit)? = null
    private var loaded = false

    private fun prefs(c: Context) = c.getSharedPreferences("scan", Context.MODE_PRIVATE)

    /** First open: the last scanner and options. */
    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val p = prefs(context)
        source = runCatching { Source.valueOf(p.getString("source", null)!!) }.getOrDefault(Source.Glass)
        gray = p.getBoolean("gray", false)
        dpi = p.getInt("dpi", 300)
        pdf = p.getBoolean("pdf", true)
        val base = p.getString("base", null) ?: return
        select(context, Scanner(p.getString("key", base)!!, base, p.getString("name", "")!!, p.getString("model", "")!!, p.getBoolean("wsd", false)))
    }

    private fun saveOptions(context: Context) = prefs(context).edit()
        .putString("source", source.name).putBoolean("gray", gray).putInt("dpi", dpi).putBoolean("pdf", pdf).apply()

    fun select(context: Context, s: Scanner, known: ScannerCaps? = null) {
        val app = context.applicationContext
        scanner = s
        prefs(app).edit().putString("base", s.base).putString("key", s.key).putString("name", s.name).putString("model", s.model).putBoolean("wsd", s.wsd).apply()
        caps = known; unreachable = false
        if (known != null) { fit(); return }
        connecting = true
        scope.launch {
            val got = withContext(Dispatchers.IO) { runCatching { Escl.capabilitiesAny(app, s) }.getOrNull() }
            if (scanner != s) return@launch
            connecting = false
            if (got == null) { unreachable = true; return@launch }
            caps = got
            if (got.model.isNotBlank() && s.model.isBlank()) scanner = s.copy(model = got.model)
            fit()
        }
    }

    /** Keeps the options to what this scanner can do. */
    private fun fit() {
        val c = caps ?: return
        if (source !in c.sources) source = c.sources.keys.firstOrNull() ?: Source.Glass
        val sc = c.sources[source] ?: return
        if (gray && sc.colorModes.isNotEmpty() && "Grayscale8" !in sc.colorModes) gray = false
        if (!gray && sc.colorModes.isNotEmpty() && "RGB24" !in sc.colorModes) gray = true
        val res = resolutions(sc)
        if (dpi !in res && res.isNotEmpty()) dpi = res.minByOrNull { kotlin.math.abs(it - 300) }!!
    }

    /** The handful of resolutions worth offering: the common ones the scanner has. */
    fun resolutions(sc: SourceCaps): List<Int> {
        val all = sc.resolutions.filter { it in 100..600 }
        val usual = listOf(150, 300, 600).filter { it in all }
        // 150 / 300 / 600 when it has them all; otherwise its top three up to 600 (e.g. Brother's 100 / 200 / 300).
        return (if (usual.size == 3) usual else all.takeLast(3)).ifEmpty { listOf(300) }
    }

    fun setSource(c: Context, s: Source) { source = s; fit(); saveOptions(c) }
    fun setGray(c: Context, g: Boolean) { gray = g; saveOptions(c) }
    fun setDpi(c: Context, d: Int) { dpi = d; saveOptions(c) }
    fun setPdf(c: Context, p: Boolean) { pdf = p; saveOptions(c) }

    fun scan(context: Context) {
        val s = scanner ?: return
        val c = caps ?: return
        val sc = c.sources[source] ?: return
        if (job?.isActive == true) return
        val app = context.applicationContext
        val src = source; val res = dpi
        val (w, h) = Escl.paper(sc, src)
        status = ScanStatus.Scanning(pages.size + 1)
        job = scope.launch {
            try {
                val color = if (gray) "Grayscale8" else "RGB24"
                fun busy(e: ScanException) = ScanException(when {
                    e.code == 409 && src == Source.Feeder -> t(R.string.scan_feeder_empty)
                    e.code == 409 || e.code == 503 -> t(R.string.scan_busy)
                    else -> t(R.string.scan_failed, e.message.orEmpty())
                })
                // One page per call; null once there are none left.
                val next: suspend (Int) -> ByteArray?
                if (s.wsd) {
                    val handle = withContext(Dispatchers.IO) { try { Wsd.startJob(app, s, c, src, color, res, w, h) } catch (e: ScanException) { throw busy(e) } }
                    cancelJob = { Wsd.cancel(app, s, handle) }
                    next = { n -> withContext(Dispatchers.IO) { Wsd.nextPage(app, s, handle, n) } }
                } else {
                    val url = withContext(Dispatchers.IO) { try { Escl.startJob(app, s, Escl.jobXml(src, color, res, w, h)) } catch (e: ScanException) { throw busy(e) } }
                    cancelJob = { Escl.cancel(app, url) }
                    next = { _ -> withContext(Dispatchers.IO) { Escl.nextPage(app, url) } }
                }
                var got = 0
                var waited = 0
                while (isActive) {
                    val bytes = try { next(got + 1) } catch (e: ScanException) {
                        // 503: the page isn't ready yet (the lamp warming up, the feeder pulling a sheet).
                        if (e.code == 503 && waited < 120) { waited++; delay(1000); continue }
                        throw ScanException(t(R.string.scan_failed, e.message.orEmpty()))
                    } ?: break
                    waited = 0
                    val f = withContext(Dispatchers.IO) {
                        File(app.cacheDir, "scans").apply { mkdirs() }.let { File(it, "page_${System.nanoTime()}.jpg") }.apply { writeBytes(bytes) }
                    }
                    pages += ScanPage(f, res); got++
                    if (src == Source.Glass) break // the glass holds one page; asking again may start a new scan
                    status = ScanStatus.Scanning(pages.size + 1)
                }
                cancelJob = null
                status = if (got == 0) ScanStatus.Failed(if (src == Source.Feeder) t(R.string.scan_feeder_empty) else t(R.string.scan_failed, "—")) else ScanStatus.Idle
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: ScanException) {
                status = ScanStatus.Failed(e.message.orEmpty())
            } catch (e: Exception) {
                status = ScanStatus.Failed(t(R.string.scan_failed, e.message ?: e.javaClass.simpleName))
            }
        }
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        job?.cancel(); job = null
        cancelJob?.let { stop -> scope.launch(Dispatchers.IO) { stop() } }
        cancelJob = null
        status = ScanStatus.Idle
    }

    fun dismiss() { if (status is ScanStatus.Failed) status = ScanStatus.Idle }

    fun remove(i: Int) { pages.getOrNull(i)?.file?.delete(); if (i in pages.indices) pages.removeAt(i) }

    fun clear() { pages.forEach { it.file.delete() }; pages.clear() }

    fun save(context: Context) {
        if (pages.isEmpty() || saving) return
        val app = context.applicationContext
        val list = pages.toList()
        val asPdf = pdf
        saving = true
        scope.launch {
            val stamp = java.text.SimpleDateFormat("yyyy-MM-dd HH.mm.ss", java.util.Locale.US).format(java.util.Date())
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    if (asPdf) {
                        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(app)
                        com.tom_roush.pdfbox.pdmodel.PDDocument().use { doc ->
                            for (p in list) {
                                // The scanner's JPEG goes in as it is (no re-compression); the page is the scan's real size.
                                val img = p.file.inputStream().use { com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory.createFromStream(doc, it) }
                                val w = img.width * 72f / p.dpi; val h = img.height * 72f / p.dpi
                                val page = com.tom_roush.pdfbox.pdmodel.PDPage(com.tom_roush.pdfbox.pdmodel.common.PDRectangle(w, h))
                                doc.addPage(page)
                                com.tom_roush.pdfbox.pdmodel.PDPageContentStream(doc, page).use { it.drawImage(img, 0f, 0f, w, h) }
                            }
                            Storage.save(app, Storage.Folder.Documents, SUB, "Scan $stamp.pdf") { out -> doc.save(out) }
                        }
                        Storage.label(Storage.Folder.Documents, SUB)
                    } else {
                        list.forEachIndexed { i, p ->
                            Storage.saveFile(app, Storage.Folder.Pictures, SUB, if (list.size == 1) "Scan $stamp.jpg" else "Scan $stamp (${i + 1}).jpg", p.file)
                        }
                        Storage.label(Storage.Folder.Pictures, SUB)
                    }
                }
            }
            saving = false
            Toast.makeText(
                app,
                result.fold({ t(R.string.video_saved_to, it) }, { e -> if (e is Storage.NoAccess) e.message else t(R.string.scan_couldn_t_save, e.message ?: e.javaClass.simpleName) }),
                Toast.LENGTH_LONG,
            ).show()
            if (result.isSuccess) clear()
        }
    }

    private const val SUB = "Scans"
}

/** Scan: from a Wi-Fi printer or scanner (eSCL / AirScan), like Windows' Scan app, to a PDF or JPEGs. */
@Composable
fun ScanScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val c = OneUi.colors
    val s = ScanSession
    var picker by remember { mutableStateOf(false) }
    val found by ScannerDiscovery.found.collectAsState()
    LaunchedEffect(Unit) { s.load(context) }
    DisposableEffect(Unit) {
        ScannerDiscovery.start(context)
        onDispose { ScannerDiscovery.stop() }
    }
    // No scanner yet: take the first one found.
    LaunchedEffect(found) { if (s.scanner == null) found.firstOrNull()?.let { s.select(context, it) } }

    val caps = s.caps
    val sc = caps?.sources?.get(s.source)
    val scanning = s.status is ScanStatus.Scanning
    OneUiScaffold(
        title = t(R.string.home_scan), onBack = onBack, expandedTitle = false,
        actions = {
            if (s.pages.isNotEmpty() && !scanning) com.tools.app.ui.ToolbarIcon(OneUiIcons.Delete, t(R.string.about_clear)) { s.clear() }
        },
        bottomBar = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StatusCard(s.status)
                val canScan = sc != null && !scanning && !s.saving
                if (s.scanner == null) PillButton(t(R.string.scan_choose_a_scanner), { picker = true }, Modifier.fillMaxWidth())
                else if (s.pages.isEmpty()) PillButton(t(R.string.scan_scan), { s.scan(context) }, Modifier.fillMaxWidth(), enabled = canScan)
                else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(t(R.string.scan_scan_more), { s.scan(context) }, Modifier.weight(1f), enabled = canScan, tonal = true)
                    PillButton(
                        if (s.saving) t(R.string.video_saving) else if (s.pdf) t(R.string.scan_save_pdf) else t(R.string.scan_save_images),
                        { s.save(context) }, Modifier.weight(1f), enabled = !scanning && !s.saving,
                    )
                }
            }
        },
    ) {
        if (s.pages.isNotEmpty()) item(key = "pages") { Pages() }

        sectionLabel(t(R.string.scan_scanner))
        card("scanner") {
            val cur = s.scanner
            ListRow(
                cur?.title ?: t(R.string.scan_choose_a_scanner),
                summary = when {
                    cur == null -> t(R.string.print_searching_your_wi_fi_network)
                    s.connecting -> t(R.string.print_connecting)
                    s.unreachable -> t(R.string.scan_unreachable)
                    else -> cur.host
                },
                summaryColor = if (s.unreachable) c.error else null,
                onClick = { picker = true },
            )
        }

        if (sc != null && caps != null) {
            sectionLabel(t(R.string.convert_options))
            card("options") {
                var first = true
                fun divider() { first = false }
                if (caps.sources.size > 1) {
                    val order = listOf(Source.Glass, Source.Feeder).filter { it in caps.sources }
                    SegRow(t(R.string.scan_source), order.map { if (it == Source.Glass) t(R.string.scan_glass) else t(R.string.scan_feeder) }, order.indexOf(s.source)) { s.setSource(context, order[it]) }
                    divider()
                }
                val modes = sc.colorModes
                if (modes.isEmpty() || ("RGB24" in modes && "Grayscale8" in modes)) {
                    if (!first) CardDivider()
                    SegRow(t(R.string.print_color), listOf(t(R.string.print_color), t(R.string.scan_grayscale)), if (s.gray) 1 else 0) { s.setGray(context, it == 1) }
                    divider()
                }
                val res = ScanSession.resolutions(sc)
                if (res.size > 1) {
                    if (!first) CardDivider()
                    SegRow(t(R.string.scan_resolution), res.map { t(R.string.scan_dpi, it) }, res.indexOf(s.dpi).coerceAtLeast(0)) { s.setDpi(context, res[it]) }
                    divider()
                }
                if (!first) CardDivider()
                SegRow(t(R.string.scan_save_as), listOf("PDF", "JPEG"), if (s.pdf) 0 else 1) { s.setPdf(context, it == 0) }
            }
        }
        item(key = "end") { Spacer(Modifier.height(12.dp)) }
    }

    if (picker) ScannerPicker(found, onClose = { picker = false })
}

@Composable
private fun Pages() {
    val c = OneUi.colors
    Column(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        LazyRow(
            Modifier.fillMaxWidth().height(300.dp),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        ) {
            itemsIndexed(ScanSession.pages, key = { _, p -> p.file.name }) { i, p -> PageThumb(i, p) }
        }
        Text(tp(R.plurals.scan_pages, ScanSession.pages.size, ScanSession.pages.size), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.text)
    }
}

@Composable
private fun PageThumb(index: Int, page: ScanPage) {
    val c = OneUi.colors
    val bmp by produceState<ImageBitmap?>(null, page.file) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(page.file.path, o)
                var sample = 1
                while (o.outHeight / (sample * 2) >= 600) sample *= 2
                BitmapFactory.decodeFile(page.file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
            }.getOrNull()
        }
    }
    val b = bmp
    val ratio = if (b != null) b.width.toFloat() / b.height else 0.707f
    Box(Modifier.fillMaxSize().aspectRatio(ratio, matchHeightConstraintsFirst = true)) {
        Box(
            Modifier.fillMaxSize()
                .shadow(8.dp, RoundedCornerShape(3.dp), ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.35f))
                .background(Color.White, RoundedCornerShape(3.dp)).clip(RoundedCornerShape(3.dp)),
        ) {
            if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            else com.tools.app.ui.OneUiSpinner(Modifier.align(Alignment.Center).size(26.dp), color = c.accent, strokeWidth = 2.5.dp)
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(6.dp).size(30.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
                .clickable { ScanSession.remove(index) },
            contentAlignment = Alignment.Center,
        ) { Icon(OneUiIcons.Close, t(R.string.audio_remove), tint = Color.White, modifier = Modifier.size(16.dp)) }
    }
}

@Composable
private fun StatusCard(status: ScanStatus) {
    if (status is ScanStatus.Idle) return
    val c = OneUi.colors
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().clip(OneUi.CardShape).background(c.card).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (status is ScanStatus.Failed) Icon(OneUiIcons.ErrorOutline, null, tint = c.error, modifier = Modifier.size(22.dp))
        else com.tools.app.ui.OneUiSpinner(Modifier.size(20.dp), color = c.accent, strokeWidth = 2.5.dp)
        Spacer(Modifier.width(12.dp))
        Text(
            when (status) {
                is ScanStatus.Scanning -> t(R.string.scan_scanning_page, status.page)
                is ScanStatus.Failed -> status.message
                else -> ""
            },
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (status is ScanStatus.Failed) c.error else c.text,
            modifier = Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis,
        )
        Text(
            if (status is ScanStatus.Scanning) t(R.string.ui_cancel) else "OK", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.accent,
            modifier = Modifier.clip(CircleShape).clickable { if (status is ScanStatus.Scanning) ScanSession.cancel(context) else ScanSession.dismiss() }
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun ScannerPicker(found: List<Scanner>, onClose: () -> Unit) {
    val c = OneUi.colors
    val context = LocalContext.current
    val looking by ScannerDiscovery.scanning.collectAsState()
    var adding by remember { mutableStateOf(false) }
    if (adding) { AddByIp(onClose = { adding = false }, onAdded = onClose); return }
    // Opening the list always looks again (keeping what's already found).
    LaunchedEffect(Unit) { ScannerDiscovery.start(context, keep = true) }
    val current = ScanSession.scanner
    OneUiDialog(t(R.string.scan_scanners), onClose, listOf(t(R.string.ui_close) to onClose)) {
        Column(Modifier.popupScroll(400.dp)) {
            if (current != null && found.none { it.key == current.key }) ScannerRow(current.title, current.host, true) { onClose() }
            found.forEach { sc ->
                ScannerRow(sc.title, listOfNotNull(sc.name.takeIf { sc.model.isNotBlank() && it != sc.model }, sc.host).joinToString(" · "), sc.key == current?.key) {
                    ScanSession.select(context, sc); onClose()
                }
            }
            // While looking: a spinner. Done: nothing (it looks again next time the list opens), or why it's empty.
            if (looking || found.isEmpty()) Row(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (looking) {
                    com.tools.app.ui.OneUiSpinner(Modifier.size(18.dp), color = c.accent, strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(t(R.string.scan_looking), fontSize = 14.sp, color = c.textSecondary)
                } else Text(t(R.string.scan_none_found), fontSize = 14.sp, color = c.textSecondary)
            }
            Text(
                t(R.string.scan_add_by_ip), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.accent,
                modifier = Modifier.fillMaxWidth().popupOption(RoundedCornerShape(16.dp)) { adding = true }.padding(vertical = 14.dp, horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun ScannerRow(title: String, summary: String, selected: Boolean, onClick: () -> Unit) {
    val c = OneUi.colors
    Row(
        Modifier.fillMaxWidth().popupOption(RoundedCornerShape(16.dp), onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioDot(selected)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (summary.isNotBlank()) Text(summary, fontSize = 13.sp, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AddByIp(onClose: () -> Unit, onAdded: () -> Unit) {
    val c = OneUi.colors
    val context = LocalContext.current
    var ip by remember { mutableStateOf("") }
    var trying by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val add = {
        if (!trying && ip.isNotBlank()) {
            trying = true; failed = false
            scope.launch {
                val r = withContext(Dispatchers.IO) { Escl.probe(context.applicationContext, ip) }
                trying = false
                if (r == null) failed = true else { ScanSession.select(context, r.first, r.second); onAdded() }
            }
        }
    }
    OneUiDialog(
        t(R.string.scan_add_scanner), onClose,
        listOf(t(R.string.ui_cancel) to onClose, (if (trying) t(R.string.print_connecting) else t(R.string.pdf_add)) to add),
    ) {
        Text(t(R.string.scan_enter_ip), fontSize = 14.sp, color = c.textSecondary, modifier = Modifier.padding(bottom = 12.dp))
        OneUiField(ip, { ip = it; failed = false }, "192.168.1.50", error = failed, keyboardType = KeyboardType.Uri, popup = true)
        if (failed) Text(t(R.string.scan_not_found_at_ip), fontSize = 13.sp, color = c.error, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(6.dp))
    }
}
