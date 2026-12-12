package com.tools.app.crop

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tools.app.R
import com.tools.app.ui.CardMargin
import com.tools.app.ui.CornerCropEditor
import com.tools.app.ui.EditorSplit
import com.tools.app.ui.EmptyState
import com.tools.app.ui.Images
import com.tools.app.ui.Perspective
import com.tools.app.ui.PillButton
import com.tools.app.ui.ToolPage
import com.tools.app.ui.ToolbarIcon
import com.tools.app.ui.t
import com.tools.app.ui.theme.IconColors
import com.tools.app.ui.theme.OneUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A photo shared to "Corner crop" from another app, picked up when the page opens. */
val pendingCornerCrop = MutableStateFlow<Uri?>(null)

/** Corner crop: straighten a tilted page, receipt or card in a photo you already took, by its four corners. */
@Composable
fun CornerCropScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var picture by remember { mutableStateOf<Bitmap?>(null) }
    var saving by remember { mutableStateOf(false) }
    fun open(uri: Uri) = scope.launch {
        picture = withContext(Dispatchers.IO) { runCatching { Images.load(context, uri, 4096) }.getOrNull() }
    }
    val chooser = rememberLauncherForActivityResult(com.tools.app.ui.GalleryPick()) { uri -> if (uri != null) open(uri) }
    val choose = { chooser.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    // A photo shared in, also while this page is already open.
    LaunchedEffect(Unit) { pendingCornerCrop.collect { uri -> if (uri != null) { pendingCornerCrop.value = null; open(uri) } } }

    // The page Adjust saved for the photo editor, and when it was written. Back here, if the editor didn't save over
    // it (you left without adjusting), it's deleted, so only Save image or the editor's Save keeps a picture.
    var handedOff by remember { mutableStateOf<Pair<java.io.File, Long>?>(null) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val watch = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) handedOff?.let { (file, written) ->
                handedOff = null
                if (file.exists() && file.lastModified() == written && file.delete())
                    android.media.MediaScannerConnection.scanFile(context.applicationContext, arrayOf(file.absolutePath), null, null)
            }
        }
        lifecycle.addObserver(watch)
        onDispose { lifecycle.removeObserver(watch) }
    }

    val src = picture
    if (src == null) {
        ToolPage(t(R.string.home_corner_crop), onBack, expandable = false, actions = { com.tools.app.ui.TipsMenu(listOf(com.tools.app.ui.Tip(t(R.string.home_corner_crop), t(R.string.crop_empty_body)), com.tools.app.ui.Tip(t(R.string.crop_auto), t(R.string.crop_tip_auto)), com.tools.app.ui.Tip(t(R.string.crop_adjust), t(R.string.crop_tip_adjust)))) }) {
            Box(Modifier.weight(1f)) {
                EmptyState(Icons.Rounded.Crop, IconColors.Green, t(R.string.crop_empty_title), t(R.string.crop_empty_body), t(R.string.color_choose_image), choose)
            }
        }
        return
    }
    CornerCropPage(
        title = t(R.string.home_corner_crop), picture = src, onBack = onBack,
        actions = {
            ToolbarIcon(com.tools.app.ui.OneUiIcons.Add, t(R.string.color_choose_image), choose)
            com.tools.app.ui.TipsMenu(listOf(com.tools.app.ui.Tip(t(R.string.home_corner_crop), t(R.string.crop_empty_body)), com.tools.app.ui.Tip(t(R.string.crop_auto), t(R.string.crop_tip_auto)), com.tools.app.ui.Tip(t(R.string.crop_adjust), t(R.string.crop_tip_adjust))))
        },
        doneLabel = if (saving) t(R.string.video_saving) else t(R.string.blur_save_image), busy = saving,
        // Adjust: saved like Save image, then opened in Samsung's photo editor (Gallery's own Tone, Filters…).
        onAdjust = { flat ->
            saving = true
            scope.launch {
                val saved = withContext(Dispatchers.IO) { runCatching { savedUri(context, flat) }.getOrNull() }
                saving = false
                val uri = saved?.second
                if (saved == null || uri == null) Toast.makeText(context, com.tools.app.Storage.NoAccess().message.takeIf { !com.tools.app.Storage.hasAccess() } ?: t(R.string.blur_couldn_t_save_the_image), Toast.LENGTH_SHORT).show()
                else if (openInEditor(context, uri)) handedOff = saved.first.let { it to it.lastModified() }
            }
        },
    ) { flat ->
        saving = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { Images.saveJpeg(context, flat, "page_${System.currentTimeMillis()}") }.isSuccess }
            saving = false
            Toast.makeText(
                context,
                if (ok) t(R.string.video_saved_to, Images.FOLDER)
                else (com.tools.app.Storage.NoAccess().message.takeIf { !com.tools.app.Storage.hasAccess() } ?: t(R.string.blur_couldn_t_save_the_image)),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
}

/**
 * The corner editor as a page: the picture with its corners above, and a card with Detect / Whole image and the main
 * button below (side by side in landscape). [onDone] gets the straightened picture; [aspect] fixes its proportions
 * (cards).
 */
@Composable
fun CornerCropPage(
    title: String,
    picture: Bitmap,
    onBack: () -> Unit,
    doneLabel: String,
    aspect: Float? = null,
    busy: Boolean = false,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
    /** Corner crop: a grey Adjust button beside the main one, handed the straightened picture. */
    onAdjust: ((Bitmap) -> Unit)? = null,
    onDone: (Bitmap) -> Unit,
) {
    val c = OneUi.colors
    val scope = rememberCoroutineScope()
    val image = remember(picture) { picture.asImageBitmap() }
    val corners = remember(picture) { mutableStateListOf<Offset>().apply { addAll(Perspective.whole(picture.width, picture.height, 0.04f)) } }
    LaunchedEffect(picture) {
        val found = withContext(Dispatchers.Default) { Perspective.detect(picture) }
        corners.clear(); corners.addAll(found)
    }
    var working by remember { mutableStateOf(false) }
    val auto = {
        scope.launch {
            val found = withContext(Dispatchers.Default) { Perspective.detect(picture) }
            corners.clear(); corners.addAll(found)
        }
        Unit
    }
    ToolPage(title, onBack, expandable = false, actions = {
        // "Auto": find the page's corners again (after you've moved them), as text in the top bar.
        Text(
            t(R.string.crop_auto), fontSize = 16.sp, color = c.text,
            modifier = Modifier.clip(androidx.compose.foundation.shape.CircleShape).clickable(onClick = auto).padding(horizontal = 12.dp, vertical = 8.dp),
        )
        actions()
    }) {
        // Just the picture and the main button. In landscape the magnifier sits above the button on the right.
        val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val drag = remember { com.tools.app.ui.CornerDrag() }
        // Adjust (Corner crop only) sits grey beside the main button, like QR code's Save.
        val save: @Composable (Modifier) -> Unit = { m -> Row(m, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onAdjust != null) PillButton(t(R.string.crop_adjust), tonal = true, enabled = !busy && !working, modifier = Modifier.weight(1f), onClick = {
                working = true
                val snapshot = corners.toList()
                scope.launch {
                    val flat = withContext(Dispatchers.Default) { Perspective.warp(picture, snapshot, aspect) }
                    working = false
                    onAdjust(flat)
                }
            })
            PillButton(
                doneLabel, enabled = !busy && !working, modifier = Modifier.weight(1f),
                onClick = {
                    working = true
                    val snapshot = corners.toList()
                    scope.launch {
                        val flat = withContext(Dispatchers.Default) { Perspective.warp(picture, snapshot, aspect) }
                        working = false
                        onDone(flat)
                    }
                },
            )
        } }
        if (landscape) {
            // Landscape: the picture on the left; on the right a bigger magnifier in the middle (while you drag) and
            // the button at the bottom.
            Row(Modifier.weight(1f).fillMaxWidth()) {
                CornerCropEditor(image, corners, Modifier.weight(1f).fillMaxHeight().padding(horizontal = 8.dp), drag, magnifier = false)
                Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 18.dp).padding(bottom = 14.dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                        com.tools.app.ui.CornerMagnifier(image, corners, drag, Modifier.size(156.dp))
                    }
                    save(Modifier.fillMaxWidth())
                }
            }
        } else {
            CornerCropEditor(image, corners, Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp), drag)
            save(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp).fillMaxWidth())
        }
    }
}

/** Saves the page like Save image and returns the file with its media-library address, which an editor can open and save over. */
private suspend fun savedUri(context: android.content.Context, flat: Bitmap): Pair<java.io.File, Uri?> {
    val name = Images.saveJpeg(context, flat, "page_${System.currentTimeMillis()}")
    val file = java.io.File(com.tools.app.Storage.dir(com.tools.app.Storage.Folder.Pictures), name)
    return file to kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        android.media.MediaScannerConnection.scanFile(context.applicationContext, arrayOf(file.absolutePath), arrayOf("image/jpeg")) { _, uri -> cont.resumeWith(Result.success(uri)) }
    }
}

/**
 * Samsung's photo editor (Gallery › Edit) on the saved page, so brightness, contrast, sharpness and the rest are One UI's
 * own. Elsewhere, any app that edits pictures (Google Photos, Snapseed) through the system's Edit with. False if none opened
 * (the page is then kept, as if saved).
 */
private fun openInEditor(context: android.content.Context, uri: Uri): Boolean {
    val edit = android.content.Intent(android.content.Intent.ACTION_EDIT).setDataAndType(uri, "image/jpeg")
        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    // Straight to Tone › Contrast (the extras Gallery's own "applink" shortcuts use), instead of Transform.
    val samsung = android.content.Intent(edit).setClassName("com.sec.android.mimage.photoretouching", "com.sec.android.mimage.photoretouching.SPEActivity")
        .putExtra("service", "spe_tone").putExtra("sub_state", "contrast")
    return runCatching { context.startActivity(samsung) }.recoverCatching {
        context.startActivity(android.content.Intent.createChooser(edit, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { Toast.makeText(context, t(R.string.video_saved_to, Images.FOLDER), Toast.LENGTH_SHORT).show() }.isSuccess
}
