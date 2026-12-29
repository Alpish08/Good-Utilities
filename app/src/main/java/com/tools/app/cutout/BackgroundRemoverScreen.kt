package com.tools.app.cutout

import com.tools.app.ui.cardRim
import com.tools.app.R
import com.tools.app.ui.t
import com.tools.app.ui.EditorSplit
import com.tools.app.ui.theme.IconColors
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.Icons
import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import com.tools.app.ui.CardMargin
import com.tools.app.ui.EmptyState
import com.tools.app.ui.Images
import com.tools.app.ui.roundedImage
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import com.tools.app.ui.OneUiIcons
import com.tools.app.ui.PillButton
import com.tools.app.ui.SegmentedControl
import com.tools.app.ui.ThinProgress
import com.tools.app.ui.ToolPage
import com.tools.app.ui.ToolbarIcon
import com.tools.app.ui.theme.OneUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Cuts the subject out of a photo with ML Kit subject segmentation. The model is "unbundled": it
 * lives in Google Play services and is downloaded on first use, so it adds almost nothing to the APK.
 */
object Cutout {
    private val segmenter by lazy {
        SubjectSegmentation.getClient(SubjectSegmenterOptions.Builder().enableForegroundBitmap().build())
    }

    /** Makes sure Play services has the model; reports download progress 0..1. */
    suspend fun ensureModel(context: Context, onProgress: (Float) -> Unit) {
        val client = ModuleInstall.getClient(context)
        if (client.areModulesAvailable(segmenter).await().areModulesAvailable()) return
        val request = ModuleInstallRequest.newBuilder()
            .addApi(segmenter)
            .setListener { update ->
                update.progressInfo?.let { p -> if (p.totalBytesToDownload > 0) onProgress(p.bytesDownloaded.toFloat() / p.totalBytesToDownload) }
            }
            .build()
        client.installModules(request).await()
        // installModules returns once the request is accepted; wait until the module is usable.
        repeat(120) {
            if (client.areModulesAvailable(segmenter).await().areModulesAvailable()) return
            kotlinx.coroutines.delay(500)
        }
    }

    /** Foreground on a transparent background, same size as [bitmap]. Runs off the main thread. */
    suspend fun cut(bitmap: Bitmap): Bitmap = withContext(Dispatchers.Default) {
        val result = segmenter.process(InputImage.fromBitmap(bitmap, 0)).await()
        result.foregroundBitmap ?: error(t(R.string.cutout_no_subject_found_in_this_photo))
    }

    /** Trims transparent edges so the PNG is only as big as the subject. */
    fun cropToSubject(b: Bitmap): Bitmap {
        val w = b.width; val h = b.height
        val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        var l = w; var t = h; var r = -1; var btm = -1
        for (y in 0 until h) for (x in 0 until w) if (px[y * w + x] ushr 24 > 8) {
            if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > btm) btm = y
        }
        if (r < l || btm < t) return b
        return Bitmap.createBitmap(b, l, t, r - l + 1, btm - t + 1)
    }
}

@Composable
fun BackgroundRemoverScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = OneUi.colors
    var original by remember { mutableStateOf<Bitmap?>(null) }
    var cutout by remember { mutableStateOf<Bitmap?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var showOriginal by remember { mutableStateOf(false) }
    var crop by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }

    val chooser = rememberLauncherForActivityResult(com.tools.app.ui.GalleryPick()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            cutout = null; showOriginal = false; status = t(R.string.audio_opening)
            val bmp = withContext(Dispatchers.IO) { runCatching { Images.load(context, uri, 2048) }.getOrNull() }
            if (bmp == null) { status = t(R.string.cutout_couldn_t_open_that_image); return@launch }
            original = bmp
            try {
                status = t(R.string.cutout_getting_the_model_ready)
                Cutout.ensureModel(context) { progress = it; status = t(R.string.cutout_downloading_the_model, (it * 100).roundToInt()) }
                progress = null
                status = t(R.string.cutout_finding_the_subject)
                cutout = Cutout.cut(bmp)
                status = null
            } catch (e: Exception) {
                progress = null
                status = e.message ?: t(R.string.cutout_couldn_t_remove_the_background)
            }
        }
    }
    val choose = { chooser.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    ToolPage(t(R.string.home_background_remover), onBack, expandable = false, actions = {
        if (original != null) ToolbarIcon(OneUiIcons.Add, t(R.string.color_choose_image), choose)
        com.tools.app.ui.TipsMenu(listOf(com.tools.app.ui.Tip(t(R.string.home_background_remover), t(R.string.cutout_pick_a_photo_and_the_person_pet_or_obj)),
            com.tools.app.ui.Tip(t(R.string.convert_original), t(R.string.cutout_tip_hold)),
            com.tools.app.ui.Tip(t(R.string.cutout_crop_to_subject), t(R.string.cutout_tip_crop)),))
    }) {
        val src = original
        if (src == null) {
            EmptyState(Icons.Rounded.AutoFixHigh, IconColors.Teal, t(R.string.cutout_remove_a_background), t(R.string.cutout_pick_a_photo_and_the_person_pet_or_obj), t(R.string.color_choose_image), choose)
            return@ToolPage
        }
        val shown = if (showOriginal || cutout == null) src else cutout!!
        val image = remember(shown) { shown.asImageBitmap() }

        EditorSplit(bottomBar = {
            PillButton(
                if (saving) t(R.string.video_saving) else t(R.string.cutout_save_png),
                enabled = cutout != null && !saving,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val out = cutout ?: return@PillButton
                    saving = true
                    scope.launch {
                        val ok = withContext(Dispatchers.Default) {
                            runCatching {
                                Images.savePng(context, if (crop) Cutout.cropToSubject(out) else out, "cutout_${System.currentTimeMillis()}")
                            }.isSuccess
                        }
                        saving = false
                        Toast.makeText(context, if (ok) t(R.string.video_saved_to, Images.FOLDER) else (com.tools.app.Storage.NoAccess().message.takeIf { !com.tools.app.Storage.hasAccess() } ?: t(R.string.blur_couldn_t_save_the_image)), Toast.LENGTH_SHORT).show()
                    }
                },
            )
        }, picture = { m ->
        Box(
            m
                .padding(horizontal = CardMargin, vertical = 4.dp)
                // Hold the picture to see the original, let go for the cut-out (like the photo editors' compare).
                .pointerInput(Unit) {
                    detectTapGestures(onPress = {
                        showOriginal = true
                        tryAwaitRelease()
                        showOriginal = false
                    })
                },
            contentAlignment = Alignment.Center,
        ) {
            val appear = com.tools.app.ui.rememberFadeIn(image)
            Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = appear }) {
                val scale = min(size.width / shown.width, size.height / shown.height)
                val w = shown.width * scale; val h = shown.height * scale
                val left = (size.width - w) / 2; val top = (size.height - h) / 2
                clipPath(roundedImage(androidx.compose.ui.geometry.Rect(left, top, left + w, top + h))) {
                if (shown !== src) {
                    // Checkerboard behind transparent pixels, like Samsung's photo editor.
                    val cell = 12.dp.toPx()
                    val light = if (c.isDark) Color(0xFF3A3A3D) else Color(0xFFFFFFFF)
                    val dark = if (c.isDark) Color(0xFF2A2A2D) else Color(0xFFE6E6EA)
                    var y = top; var row = 0
                    while (y < top + h) {
                        var x = left; var col = 0
                        while (x < left + w) {
                            drawRect(if ((row + col) % 2 == 0) light else dark, Offset(x, y), Size(min(cell, left + w - x), min(cell, top + h - y)))
                            x += cell; col++
                        }
                        y += cell; row++
                    }
                }
                drawImage(
                    image, dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                    dstSize = IntSize(w.roundToInt(), h.roundToInt()), filterQuality = FilterQuality.Medium,
                )
                }
            }
            status?.let {
                Column(
                    Modifier.clip(OneUi.CardShape).background(c.background.copy(alpha = 0.92f)).padding(horizontal = 22.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(it, fontSize = 15.sp, color = c.text)
                    progress?.let { p -> ThinProgress(p, Modifier.padding(top = 8.dp).fillMaxWidth(0.6f)) }
                }
            }
        }
        }) {
        Column(
            Modifier
                .padding(horizontal = CardMargin, vertical = 6.dp)
                .fillMaxWidth()
                .clip(OneUi.CardShape)
                .background(c.card)
                .cardRim(OneUi.CardShape),
        ) {
            com.tools.app.ui.ListRow(
                t(R.string.cutout_crop_to_subject), trailing = { com.tools.app.ui.OneUiSwitch(crop) }, onClick = { crop = !crop },
            )
        }
        }
    }
}
