package com.tools.app.pdf

import dev.chrisbanes.haze.hazeSource

import com.tools.app.ui.card

import androidx.compose.material3.Icon

import com.tools.app.ui.ListRow

import com.tools.app.ui.RoundCard

import com.tools.app.ui.cardList

import com.tools.app.ui.sectionLabel

import com.tools.app.ui.OneUiScaffold

import androidx.compose.foundation.layout.width

import androidx.compose.foundation.layout.RowScope

import androidx.compose.foundation.lazy.itemsIndexed

import androidx.compose.foundation.lazy.LazyRow

import com.tools.app.ui.tp
import com.tools.app.R
import com.tools.app.ui.t
import com.tools.app.ui.EditorSplit
import com.tools.app.ui.theme.IconColors
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.Icons
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.tools.app.Storage
import com.tools.app.ui.CardMargin
import com.tools.app.ui.EmptyState
import com.tools.app.ui.OneUiDialog
import com.tools.app.ui.OneUiIcons
import com.tools.app.ui.OverflowMenu
import com.tools.app.ui.PillButton
import com.tools.app.ui.RoundCheck
import com.tools.app.ui.SegmentedControl
import com.tools.app.ui.ThinProgress
import com.tools.app.ui.ToolPage
import com.tools.app.ui.ToolbarIcon
import com.tools.app.ui.theme.OneUi
import com.tools.app.ui.theme.OneUiEasing
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun PdfEditorScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val s = PdfSession
    val c = OneUi.colors
    val export by s.export.collectAsState()
    var editing by remember { mutableStateOf<Long?>(null) }
    var pendingImages by remember { mutableStateOf<List<android.net.Uri>?>(null) }
    var fitA4 by remember { mutableStateOf(true) }
    var securityOpen by remember { mutableStateOf(false) }

    val openOne = rememberLauncherForActivityResult(com.tools.app.ui.FilesPick()) { u -> if (u != null) s.open(context, listOf(u), append = false) }
    val openMany = rememberLauncherForActivityResult(com.tools.app.ui.FilesPickMultiple()) { l -> s.open(context, l, append = true) }
    val pickImages = rememberLauncherForActivityResult(com.tools.app.ui.GalleryPickMultiple()) { l -> if (l.isNotEmpty()) pendingImages = l }
    val pdfMime = arrayOf("application/pdf")
    // + : PDFs and pictures in one pick; PDFs join the document, pictures go through the Add images popup.
    val addAny = rememberLauncherForActivityResult(com.tools.app.ui.FilesPickMultiple()) { l ->
        if (l.isEmpty()) return@rememberLauncherForActivityResult
        val (images, pdfs) = l.partition { (context.contentResolver.getType(it) ?: "").startsWith("image/") }
        if (pdfs.isNotEmpty()) s.open(context, pdfs, append = true)
        if (images.isNotEmpty()) pendingImages = images
    }

    BackHandler(editing != null) { editing = null }

    // Hand a prepared file to the share sheet once.
    LaunchedEffect(export) {
        val d = export as? ExportState.Done ?: return@LaunchedEffect
        val f = d.share ?: return@LaunchedEffect
        if (d.consumed) return@LaunchedEffect
        d.consumed = true
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", f)
        val send = Intent(Intent.ACTION_SEND).setType("application/pdf")
            .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, t(R.string.pdf_share_pdf)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    val editItem = editing?.let { id -> s.pages.firstOrNull { it.id == id } }
    if (editItem != null) {
        val idx = s.pages.indexOf(editItem)
        androidx.compose.runtime.key(editItem.id) {
            PdfAnnotateScreen(
                editItem, idx + 1, s.pages.size,
                onCancel = { editing = null },
                onDone = { s.setAnnots(editItem.id, it); editing = null },
                onGo = { annots, delta ->
                    s.setAnnots(editItem.id, annots)
                    s.pages.getOrNull(idx + delta)?.let { editing = it.id }
                },
            )
        }
        return
    }

    val running = export is ExportState.Running
    val loaded = s.pages.isNotEmpty()
    if (!loaded) {
        ToolPage(t(R.string.home_pdf_editor), onBack, expandable = false) {
            Column(Modifier.weight(1f)) {
                EmptyState(
                    Icons.Rounded.PictureAsPdf, IconColors.Red, t(R.string.pdf_edit_or_create_a_pdf),
                    t(R.string.pdf_reorder_rotate_split_and_merge_pages_s),
                    if (s.busy != null) t(R.string.audio_opening) else t(R.string.pdf_open_pdf),
                    { if (s.busy == null) openOne.launch(pdfMime) },
                    secondary = t(R.string.pdf_create_from_images) to { if (s.busy == null) pickImages.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                )
            }
            s.notice?.let { Text(it.text, color = if (it.error) c.error else c.success, fontSize = 14.sp, modifier = Modifier.padding(24.dp, 8.dp)) }
        }
    } else {
        val selected = s.selected
        val n = selected.size
        val idle = !running && s.busy == null
        val on = n > 0 && idle
        OneUiScaffold(
            title = t(R.string.home_pdf_editor), onBack = onBack,
            actions = {
                ToolbarIcon(OneUiIcons.Add, t(R.string.pdf_add_pdfs_or_images)) { if (idle) addAny.launch(arrayOf("application/pdf", "image/*")) }
                OverflowMenu(listOf(
                    t(R.string.pdf_open_another_pdf) to { openOne.launch(pdfMime) },
                    t(R.string.pdf_close_pdf) to { s.close() },
                    com.tools.app.ui.tipsItem(PDF_TIPS),
                ))
            },
            // Only Save stays at the bottom.
            bottomBar = {
                PillButton(
                    if (running) t(R.string.pdf_working) else t(R.string.pdf_save_a_copy),
                    { s.export(context, s.pages.toList(), "edited", share = false) },
                    Modifier.fillMaxWidth(), enabled = idle,
                )
            },
        ) {
            // The pages: one row that scrolls sideways.
            item(key = "pages") {
                LazyRow(
                    Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp),
                    contentPadding = PaddingValues(horizontal = CardMargin + 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(s.pages, key = { _, p -> p.id }) { i, p ->
                        PageCell(p, i + 1, p.id in selected, Modifier.width(128.dp).animateItem()) { s.toggle(p.id) }
                    }
                }
            }

            // What to do with the selected pages.
            sectionLabel(
                (if (n == 0) t(R.string.pdf_tap_pages_to_select) else t(R.string.ui_selected, n)) + " · " + tp(R.plurals.print_pages, s.pages.size),
                key = "sel-label",
                trailing = {
                    Text(
                        if (n == s.pages.size) t(R.string.music_deselect_all) else t(R.string.music_select_all), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.accent,
                        modifier = Modifier.clip(CircleShape).clickable { s.selectAll() }.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                },
            )
            item(key = "page-tools") {
                RoundCard {
                    Column(Modifier.padding(8.dp)) {
                        Row {
                            PageTool(OneUiIcons.RotateLeft, t(R.string.pdf_rotate_left), on) { s.rotate(-90) }
                            PageTool(OneUiIcons.RotateRight, t(R.string.pdf_rotate_right), on) { s.rotate(90) }
                            PageTool(OneUiIcons.ChevronLeft, t(R.string.pdf_move_left), on) { s.moveSelected(true) }
                            PageTool(OneUiIcons.ChevronRight, t(R.string.pdf_move_right), on) { s.moveSelected(false) }
                        }
                        Row {
                            PageTool(OneUiIcons.Edit, t(R.string.pdf_edit_page), n == 1 && idle) { s.selected.firstOrNull()?.let { editing = it } }
                            PageTool(OneUiIcons.Extract, t(R.string.pdf_extract), on) { s.export(context, s.pages.filter { it.id in s.selected }, "extract", share = false) }
                            PageTool(OneUiIcons.Delete, t(R.string.pdf_delete), on) { s.deleteSelected() }
                            PageTool(OneUiIcons.Share, t(R.string.video_share), idle) { s.export(context, s.pages.toList(), "edited", share = true) }
                        }
                    }
                }
            }

            // The saved copy's password.
            card("password") {
                ListRow(
                    t(R.string.reader_password),
                    summary = if (s.newPassword != null) t(R.string.pdf_password_set_summary) else t(R.string.pdf_password_off_summary),
                    leading = { RowIcon(OneUiIcons.Lock) }, enabled = idle, onClick = { securityOpen = true },
                )
            }

            // Progress, the result, or a notice.
            item(key = "status") {
                val note = s.notice
                val busy = s.busy
                Column(Modifier.padding(horizontal = 26.dp, vertical = 10.dp)) {
                    when {
                        busy != null -> Text(busy, fontSize = 14.sp, color = c.textSecondary)
                        export is ExportState.Running -> {
                            val e = export as ExportState.Running
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${e.label} ${(e.progress * 100).toInt()}%", fontSize = 14.sp, color = c.textSecondary, modifier = Modifier.weight(1f))
                                Text(t(R.string.ui_cancel), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.accent,
                                    modifier = Modifier.clip(CircleShape).clickable { s.cancelExport() }.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                            ThinProgress(e.progress, Modifier.padding(top = 8.dp))
                        }
                        export is ExportState.Done -> Text((export as ExportState.Done).message, fontSize = 14.sp, color = c.success)
                        export is ExportState.Failed -> {
                            val e = export as ExportState.Failed
                            Text(e.message, fontSize = 14.sp, color = c.error)
                            if (e.needsAccess) Text(t(R.string.pdf_allow_access), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.accent,
                                modifier = Modifier.padding(top = 4.dp).clip(CircleShape)
                                    .clickable { context.startActivity(Storage.accessIntent(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.padding(vertical = 4.dp))
                        }
                        note != null -> Text(note.text, fontSize = 14.sp, color = if (note.error) c.error else c.success)
                    }
                }
            }
        }
    }

    // ----- dialogs -----
    s.passwordPrompt?.let { prompt ->
        var pw by remember(prompt) { mutableStateOf("") }
        OneUiDialog(
            t(R.string.pdf_password_needed), onDismiss = { s.answerPassword(null) }, dismissible = false,
            buttons = listOf(t(R.string.ui_cancel) to { s.answerPassword(null) }, t(R.string.video_open) to { s.answerPassword(pw) }),
        ) {
            Text(t(R.string.reader_is_protected_enter_its_password_to_ope, prompt.name), fontSize = 15.sp, color = c.textSecondary, modifier = Modifier.padding(bottom = 12.dp))
            DialogField(pw, { pw = it }, t(R.string.reader_password), password = true)
            if (prompt.wrong) Text(t(R.string.pdf_that_password_didn_t_work_try_again), fontSize = 13.sp, color = c.error, modifier = Modifier.padding(top = 8.dp))
        }
    }

    // Photos shared to "PDF editor" go through the same Add images popup.
    val shared = s.sharedImages
    LaunchedEffect(shared) { if (shared != null) { pendingImages = shared; s.sharedImages = null } }

    pendingImages?.let { uris ->
        OneUiDialog(
            tp(R.plurals.pdf_add_images, uris.size), onDismiss = { pendingImages = null },
            buttons = listOf(t(R.string.ui_cancel) to { pendingImages = null }, t(R.string.pdf_add) to { s.addImages(context, uris, fitA4); pendingImages = null }),
        ) {
            Text(t(R.string.pdf_each_image_becomes_its_own_page), fontSize = 15.sp, color = c.textSecondary, modifier = Modifier.padding(bottom = 12.dp))
            com.tools.app.ui.ChoiceChips(listOf(t(R.string.pdf_fit_to_a4), t(R.string.pdf_image_size)), if (fitA4) 0 else 1, { fitA4 = it == 0 }, popup = true)
        }
    }

    if (securityOpen) {
        var pw by remember { mutableStateOf("") }
        var again by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        OneUiDialog(
            t(R.string.reader_password), onDismiss = { securityOpen = false },
            buttons = buildList {
                add(t(R.string.ui_cancel) to { securityOpen = false })
                if (s.newPassword != null) add(t(R.string.audio_remove) to { s.newPassword = null; securityOpen = false })
                add(t(R.string.pdf_set) to {
                    when {
                        pw.length < 4 -> error = t(R.string.pdf_use_at_least_4_characters)
                        pw != again -> error = t(R.string.pdf_the_passwords_don_t_match)
                        else -> { s.newPassword = pw; securityOpen = false }
                    }
                })
            },
        ) {
            Text(
                buildString {
                    append(t(R.string.pdf_encrypts_the_saved_copy_with_aes_256))
                    if (s.hadPassword) append(t(R.string.pdf_the_original_s_password_is_already_rem))
                    if (s.newPassword != null) append(t(R.string.pdf_na_password_is_set_for_the_next_save))
                },
                fontSize = 15.sp, color = c.textSecondary, modifier = Modifier.padding(bottom = 12.dp),
            )
            DialogField(pw, { pw = it; error = null }, t(R.string.pdf_new_password), password = true)
            Box(Modifier.padding(top = 8.dp)) { DialogField(again, { again = it; error = null }, t(R.string.pdf_repeat_password), password = true) }
            error?.let { Text(it, fontSize = 13.sp, color = c.error, modifier = Modifier.padding(top = 8.dp)) }
        }
    }
}

@Composable
private fun PageCell(p: PageItem, number: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = OneUi.colors
    val bmp by produceState<Bitmap?>(Thumbs.get(p.src, p.index), p.src.id, p.index) {
        if (value == null) value = Thumbs.load(p.src, p.index)
    }
    val alpha by animateFloatAsState(if (bmp != null) 1f else 0f, tween(320, easing = OneUiEasing), label = "thumbFade")
    val angle by animateFloatAsState(p.rot.toFloat(), tween(300, easing = OneUiEasing), label = "thumbRot")
    val borderColor by androidx.compose.animation.animateColorAsState(if (selected) c.accent else androidx.compose.ui.graphics.Color.Transparent, tween(180), label = "thumbBorder")
    val checkScale by animateFloatAsState(if (selected) 1f else 0.001f, tween(220, easing = OneUiEasing), label = "checkScale")
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.aspectRatio(0.72f).clip(shape).background(c.card).border(2.5.dp, borderColor, shape).clickable(onClick = onClick),
    ) {
        // The page under the number, captured so the number's capsule can blur it (the reader's indicator).
        val haze = remember { dev.chrisbanes.haze.HazeState() }
        val b = bmp
        if (b != null) {
            val img = remember(b) { b.asImageBitmap() }
            Canvas(Modifier.fillMaxSize().hazeSource(haze).padding(8.dp)) {
                val w = img.width.toFloat(); val h = img.height.toFloat()
                val r = Math.toRadians(angle.toDouble())
                val cw = (w * abs(cos(r)) + h * abs(sin(r))).toFloat()
                val ch = (w * abs(sin(r)) + h * abs(cos(r))).toFloat()
                val sc = min(size.width / cw, size.height / ch)
                withTransform({
                    translate(size.width / 2, size.height / 2)
                    rotate(angle, Offset.Zero)
                    scale(sc, sc, Offset.Zero)
                }) { drawImage(img, Offset(-w / 2, -h / 2), alpha = alpha) }
            }
        }
        // The reader's page indicator: a small frosted capsule.
        Text(
            "$number", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.text,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).clip(CircleShape)
                .then(com.tools.app.reader.blurBehind(haze, c.card))
                .background(com.tools.app.reader.frostedBar(c.isDark)).padding(horizontal = 11.dp, vertical = 4.5.dp),
        )
        // Drawn on: an orange dot.
        if (p.annots.isNotEmpty()) Box(Modifier.align(Alignment.TopStart).padding(8.dp).size(8.dp).background(androidx.compose.ui.graphics.Color(0xFFE65B14), CircleShape))
        Box(Modifier.align(Alignment.TopEnd).padding(7.dp).graphicsLayer { scaleX = 0.001f + checkScale; scaleY = 0.001f + checkScale; this.alpha = checkScale }) {
            RoundCheck(true)
        }
        if (!selected) Box(Modifier.align(Alignment.TopEnd).padding(7.dp)) { RoundCheck(false) }
    }
}

private val PDF_TIPS get() = listOf(
    com.tools.app.ui.Tip(t(R.string.pdf_tip_select_title), t(R.string.pdf_tip_select_text)),
    com.tools.app.ui.Tip(t(R.string.pdf_tip_add_title), t(R.string.pdf_tip_add_text)),
    com.tools.app.ui.Tip(t(R.string.pdf_tip_edit_title), t(R.string.pdf_tip_edit_text)),
    com.tools.app.ui.Tip(t(R.string.pdf_tip_save_title), t(R.string.pdf_tip_save_text, Storage.label(Storage.Folder.Documents))),
)

/** One of the selected pages' tools: its icon over its name, in a grid of four. */
@Composable
private fun RowScope.PageTool(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = OneUi.colors
    val tint = if (enabled) c.text else c.text.copy(alpha = 0.35f)
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable(enabled = enabled, onClick = onClick).padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
        Text(label, fontSize = 12.5.sp, lineHeight = 15.sp, color = tint, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun RowIcon(icon: androidx.compose.ui.graphics.vector.ImageVector) =
    Icon(icon, null, tint = OneUi.colors.text, modifier = Modifier.size(24.dp))
