package com.tools.app.rename

import com.tools.app.ui.cardRim
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.rememberLauncherForActivityResult
import com.tools.app.R
import com.tools.app.Storage
import com.tools.app.audio.SmallIcon
import com.tools.app.print.OneUiField
import com.tools.app.ui.CardMargin
import com.tools.app.ui.CardGap
import com.tools.app.ui.card
import com.tools.app.ui.sectionLabel
import com.tools.app.ui.EditorSplit
import com.tools.app.ui.EmptyState
import com.tools.app.ui.OneUiIcons
import com.tools.app.ui.OverflowMenu
import com.tools.app.ui.PillButton
import com.tools.app.ui.SegmentedControl
import com.tools.app.ui.ToolPage
import com.tools.app.ui.ToolbarIcon
import com.tools.app.ui.fadingEdges
import com.tools.app.ui.t
import com.tools.app.ui.theme.IconColors
import com.tools.app.ui.theme.OneUi
import com.tools.app.ui.tp
import kotlinx.coroutines.launch

@Composable
fun BatchRenameScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = OneUi.colors
    val r = Renamer
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focus = androidx.compose.ui.platform.LocalFocusManager.current

    // All files access can be switched on in Settings and come back here.
    var access by remember { mutableStateOf(Storage.hasAccess()) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) access = Storage.hasAccess()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val pick = rememberLauncherForActivityResult(com.tools.app.ui.FilesPickMultiple()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val missed = r.add(context, uris)
        if (missed > 0) Toast.makeText(context, tp(R.plurals.rename_couldnt_find, missed, missed), Toast.LENGTH_SHORT).show()
    }
    val add = { pick.launch(arrayOf("*/*")) }

    val tips = listOf(
        com.tools.app.ui.Tip(t(R.string.rename_mode_add), t(R.string.rename_tip_add)),
        com.tools.app.ui.Tip(t(R.string.rename_mode_number), t(R.string.rename_number_note, Renamer.MARK.toString()) + " " + t(R.string.rename_tip_order)),
        com.tools.app.ui.Tip(t(R.string.rename_mode_replace), t(R.string.rename_replace_note)),
        com.tools.app.ui.Tip(t(R.string.rename_undo), t(R.string.rename_tip_undo)),
    )
    val undo = {
        r.busy = true
        scope.launch {
            val n = r.undo(context)
            r.busy = false
            r.result = tp(R.plurals.rename_restored, n, n)
        }
        Unit
    }

    // Start pages: no list yet, so the usual folded picker page.
    if (!access || r.files.isEmpty()) {
        ToolPage(t(R.string.home_batch_rename), onBack, expandable = false, actions = { com.tools.app.ui.TipsMenu(tips) }) {
            if (!access) EmptyState(
                Icons.Rounded.FolderOff, null, t(R.string.rename_access_title), Storage.NoAccess().message.orEmpty(),
                t(R.string.video_open_settings), { context.startActivity(Storage.accessIntent(context)) },
            ) else EmptyState(
                Icons.Rounded.DriveFileRenameOutline, IconColors.Yellow, t(R.string.rename_empty_title),
                t(R.string.rename_empty_summary), t(R.string.rename_choose_files), add,
            )
        }
        return
    }

    val rows = r.preview()
    val changes = rows.count { it.changed && it.problem == null }
    val problems = rows.count { it.problem != null }

    // One page: the files, then the controls card under them; only the Rename button stays at the bottom.
    com.tools.app.ui.OneUiScaffold(
        title = t(R.string.home_batch_rename), onBack = onBack,
        actions = {
            if (!r.busy) {
                if (r.undo != null) ToolbarIcon(OneUiIcons.Undo, t(R.string.rename_undo), undo)
                ToolbarIcon(OneUiIcons.Add, t(R.string.rename_add_files), add)
                OverflowMenu(listOf(
                    t(R.string.rename_sort_by_name) to { r.sortByName() },
                    t(R.string.rename_sort_by_date) to { r.sortByDate() },
                    t(R.string.rename_reverse_order) to { r.reverse() },
                    t(R.string.rename_clear_list) to { r.clear() },
                    com.tools.app.ui.tipsItem(tips),
                ))
            }
        },
        bottomBar = {
            PillButton(
                if (changes > 0) tp(R.plurals.rename_rename_n, changes, changes) else t(R.string.rename_rename),
                enabled = !r.busy && changes > 0 && problems == 0,
                // Above the keyboard while typing, like the downloaders.
                modifier = Modifier.fillMaxWidth().imePadding(),
                onClick = {
                    keyboard?.hide(); focus.clearFocus()
                    r.busy = true
                    scope.launch {
                        val n = r.rename(context, rows)
                        r.busy = false
                        r.result = if (n == changes) tp(R.plurals.rename_renamed, n, n)
                        else t(R.string.rename_some_failed, n, changes)
                    }
                },
            )
        },
    ) {
        // A folder line on top when they all live in the same place (the usual case).
        val folder = rows.map { it.file.parentFile?.path }.distinct().singleOrNull()
            ?.removePrefix(android.os.Environment.getExternalStorageDirectory().path)?.trim('/')
        sectionLabel(listOfNotNull(tp(R.plurals.rename_files, rows.size, rows.size), folder?.ifEmpty { null }).joinToString(" · "), key = "files-label")
        itemsIndexed(rows, key = { _, it -> it.file.path }) { i, row -> FileRow(row, i == 0, i == rows.lastIndex) }

        sectionLabel(t(R.string.convert_options), key = "controls-label")
        card("controls") {
            Column(Modifier.padding(18.dp)) {
                SegmentedControl(
                    listOf(t(R.string.rename_mode_add), t(R.string.rename_mode_number), t(R.string.rename_mode_replace)),
                    r.mode.ordinal, { r.mode = Renamer.Mode.entries[it]; r.edited() },
                )
                Spacer(Modifier.height(14.dp))
                when (r.mode) {
                    Renamer.Mode.Add -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OneUiField(r.before, { r.before = it; r.edited() }, t(R.string.rename_before), Modifier.weight(1f))
                        OneUiField(r.after, { r.after = it; r.edited() }, t(R.string.rename_after), Modifier.weight(1f))
                    }
                    // The new name with its #, then where the numbers start (no leading zeros).
                    Renamer.Mode.Number -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OneUiField(r.pattern, { r.pattern = it; r.edited() }, t(R.string.rename_new_name), Modifier.weight(1f))
                        OneUiField(
                            r.startText, { v -> r.startText = v.filter { it.isDigit() }.take(6); r.edited() }, t(R.string.rename_start_from), Modifier.weight(1f),
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                        )
                    }
                    Renamer.Mode.Replace -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OneUiField(r.find, { r.find = it; r.edited() }, t(R.string.rename_find), Modifier.weight(1f))
                        OneUiField(r.replaceWith, { r.replaceWith = it; r.edited() }, t(R.string.rename_replace_with), Modifier.weight(1f))
                    }
                }
                // Only what needs saying now: problems, or how the last rename went. The rest lives in Tips.
                val note = when {
                    problems > 0 -> tp(R.plurals.rename_problems, problems, problems) to c.error
                    r.result != null -> r.result!! to c.success
                    else -> null
                }
                if (note != null) Text(note.first, fontSize = 13.sp, color = note.second, lineHeight = 18.sp, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}

/** One file in the grouped files card: the name it'll get, and underneath the name it has now (or what's wrong). */
@Composable
private fun FileRow(row: Renamer.Row, first: Boolean, last: Boolean) {
    val c = OneUi.colors
    val rad = OneUi.CardRadius
    Row(
        Modifier
            // The same gap above and below the files card as any other card (RoundCard's), so its label sits right.
            .padding(start = CardMargin, end = CardMargin, top = if (first) CardGap / 2 else 0.dp, bottom = if (last) CardGap / 2 else 0.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(
                topStart = if (first) rad else 0.dp, topEnd = if (first) rad else 0.dp,
                bottomStart = if (last) rad else 0.dp, bottomEnd = if (last) rad else 0.dp,
            ))
            .background(c.card)
            .cardRim(RoundedCornerShape(
                topStart = if (first) rad else 0.dp, topEnd = if (first) rad else 0.dp,
                bottomStart = if (last) rad else 0.dp, bottomEnd = if (last) rad else 0.dp,
            ), first, last)
            // The row divider every grouped card has (CardDivider's insets), above all rows but the first.
            .then(if (first) Modifier else Modifier.drawBehind {
                drawLine(c.divider, androidx.compose.ui.geometry.Offset(16.dp.toPx(), 0.5.dp.toPx()), androidx.compose.ui.geometry.Offset(size.width - 16.dp.toPx(), 0.5.dp.toPx()), 1.dp.toPx())
            })
            .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                row.newName, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, // ListRow's title size
                color = if (row.problem != null) c.error else c.text,
                maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 20.sp,
            )
            val second = when (row.problem) {
                Renamer.Problem.Empty -> t(R.string.rename_problem_empty)
                Renamer.Problem.BadChar -> t(R.string.rename_problem_bad_char)
                Renamer.Problem.Clash -> t(R.string.rename_problem_clash)
                Renamer.Problem.Exists -> t(R.string.rename_problem_exists)
                null -> if (row.changed) row.file.name else null
            }
            if (second != null) Text(
                second, fontSize = 13.sp, lineHeight = 17.sp, color = if (row.problem != null) c.error else c.textSecondary,
                maxLines = 1, modifier = Modifier.padding(top = 2.dp), overflow = TextOverflow.Ellipsis,
            )
        }
        if (!Renamer.busy) com.tools.app.ui.RemoveButton(t(R.string.audio_remove)) {
            Renamer.files.remove(row.file); Renamer.edited()
        }
    }
}
