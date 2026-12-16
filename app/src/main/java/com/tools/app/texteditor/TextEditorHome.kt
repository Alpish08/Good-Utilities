package com.tools.app.texteditor

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.tools.app.R
import com.tools.app.ui.ListRow
import com.tools.app.ui.OneUiIcons
import com.tools.app.ui.OneUiScaffold
import com.tools.app.ui.OverflowMenu
import com.tools.app.ui.RemoveButton
import com.tools.app.ui.ToolPage
import com.tools.app.ui.ToolbarIcon
import com.tools.app.ui.cardList
import com.tools.app.ui.sectionLabel
import com.tools.app.ui.t
import com.tools.app.ui.theme.IconColors

/** Text editor's page: Open file / New file (⋮ › New file once there are recents) start one, and the files you edited are listed. */
@Composable
fun TextEditorHome(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var recents by remember { mutableStateOf(TextFile.recents(ctx)) }
    // Back from the editor (its own window): what was just opened or saved joins the list.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val o = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) recents = TextFile.recents(ctx) }
        lifecycle.addObserver(o); onDispose { lifecycle.removeObserver(o) }
    }
    val picker = rememberLauncherForActivityResult(com.tools.app.ui.FilesPick()) { uri ->
        if (uri != null) {
            val path = TextFile.realPath(ctx, uri)?.takeIf { java.io.File(it).canRead() }
            TextEditorActivity.open(ctx, path, if (path == null) uri else null)
        }
    }
    val open = { picker.launch(arrayOf("*/*")) }
    val newFile = { TextEditorActivity.open(ctx, null, null) }
    fun openRecent(r: TextFile.Recent) {
        val ok = if (r.key.startsWith("/")) java.io.File(r.key).canRead()
        else runCatching { ctx.contentResolver.openFileDescriptor(Uri.parse(r.key), "r")?.use { true } ?: false }.getOrDefault(false)
        if (!ok) { Toast.makeText(ctx, t(R.string.te_cant_open_recent), Toast.LENGTH_SHORT).show(); TextFile.forget(ctx, r.key); recents = TextFile.recents(ctx); return }
        if (r.key.startsWith("/")) TextEditorActivity.open(ctx, r.key, null) else TextEditorActivity.open(ctx, null, Uri.parse(r.key))
    }
    // The empty page already has its Open file button, so + only joins once there's a list (like the other tools).
    val more: @Composable () -> Unit = { OverflowMenu(listOf(t(R.string.te_new_file) to newFile, com.tools.app.ui.tipsItem(editorTips()))) }
    val menu: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        ToolbarIcon(OneUiIcons.Add, t(R.string.te_open_file), open)
        more()
    }

    if (recents.isEmpty()) {
        // New file sits under Open file here (grey, stacked like Compressor's), so ⋮ only holds Tips.
        ToolPage(t(R.string.home_text_editor), onBack, expandable = false, actions = { OverflowMenu(listOf(com.tools.app.ui.tipsItem(editorTips()))) }) {
            Box(Modifier.weight(1f)) {
                com.tools.app.ui.EmptyState(
                    Icons.Rounded.EditNote, IconColors.Gray, t(R.string.te_empty_title), t(R.string.te_empty_body), t(R.string.te_open_file), open,
                    secondary = t(R.string.te_new_file) to newFile,
                )
            }
        }
        return
    }
    OneUiScaffold(title = t(R.string.home_text_editor), onBack = onBack, actions = menu) {
        sectionLabel(t(R.string.te_recent), key = "recent-label")
        cardList(recents, key = { it.key }) { r ->
            val where = if (r.key.startsWith("/")) java.io.File(r.key).parent?.removePrefix(android.os.Environment.getExternalStorageDirectory().absolutePath)?.trimStart('/')?.ifEmpty { null } else null
            ListRow(
                r.name,
                summary = listOfNotNull(where, android.text.format.DateUtils.getRelativeTimeSpanString(r.time).toString()).joinToString(" · "),
                trailing = { RemoveButton(t(R.string.te_remove_recent)) { TextFile.forget(ctx, r.key); recents = TextFile.recents(ctx) } },
                onClick = { openRecent(r) },
            )
        }
    }
}
