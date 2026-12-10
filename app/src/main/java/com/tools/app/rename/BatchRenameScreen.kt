package com.tools.app.rename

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
import com.tools.app.ui.EditorSplit
import com.tools.app.ui.EmptyState
import com.tools.app.ui.OneUiIcons
import com.tools.app.ui.OneUiSwitch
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

    ToolPage(
        t(R.string.home_batch_rename), onBack, expandable = false,
        actions = {
            if (access && r.files.isNotEmpty() && !r.busy) {
                ToolbarIcon(OneUiIcons.Add, t(R.string.rename_add_files), add)
                OverflowMenu(listOf(
                    t(R.string.rename_sort_by_name) to { r.sortByName() },
                    t(R.string.rename_sort_by_date) to { r.sortByDate() },
                    t(R.string.rename_reverse_order) to { r.reverse() },
                    t(R.string.rename_clear_list) to { r.clear() },
                ))
            }
        },
    ) {
        if (!access) {
            EmptyState(
                Icons.Rounded.FolderOff, null, t(R.string.rename_access_title), Storage.NoAccess().message.orEmpty(),
                t(R.string.video_open_settings), { context.startActivity(Storage.accessIntent(context)) },
            )
            return@ToolPage
        }
        if (r.files.isEmpty()) {
            EmptyState(
                Icons.Rounded.DriveFileRenameOutline, IconColors.Yellow, t(R.string.rename_empty_title),
                t(R.string.rename_empty_summary), t(R.string.rename_choose_files), add,
            )
            return@ToolPage
        }

        val rows = r.preview()
        val changes = rows.count { it.changed && it.problem == null }
        val problems = rows.count { it.problem != null }

        EditorSplit(
            picture = { m -> FileList(rows, m) },
        ) {
            // Controls card: the way to rename, its text boxes, and the button. Rises above the keyboard.
            Column(
                Modifier
                    .padding(horizontal = CardMargin, vertical = 6.dp)
                    .fillMaxWidth()
                    .clip(OneUi.CardShape)
                    .background(c.card)
                    .imePadding()
                    .padding(18.dp),
            ) {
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
                    Renamer.Mode.Number -> {
                        OneUiField(r.pattern, { r.pattern = it; r.edited() }, t(R.string.rename_pattern_hint))
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(t(R.string.rename_start_at), fontSize = 15.sp, color = c.text)
                            Spacer(Modifier.width(10.dp))
                            OneUiField(
                                r.startText, { v -> r.startText = v.filter(Char::isDigit).take(5); r.edited() }, "1",
                                Modifier.width(76.dp), keyboardType = KeyboardType.Number,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(t(R.string.rename_leading_zeros), fontSize = 15.sp, color = c.text, modifier = Modifier.padding(end = 10.dp))
                            OneUiSwitch(r.zeros, onCheckedChange = { r.zeros = it; r.edited() })
                        }
                    }
                    Renamer.Mode.Replace -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OneUiField(r.find, { r.find = it; r.edited() }, t(R.string.rename_find), Modifier.weight(1f))
                        OneUiField(r.replaceWith, { r.replaceWith = it; r.edited() }, t(R.string.rename_replace_with), Modifier.weight(1f))
                    }
                }
                val (note, noteColor) = when {
                    problems > 0 -> tp(R.plurals.rename_problems, problems, problems) to c.error
                    r.result != null -> r.result!! to c.success
                    r.mode == Renamer.Mode.Number -> t(R.string.rename_number_note, Renamer.MARK.toString()) to c.textSecondary
                    r.mode == Renamer.Mode.Replace -> t(R.string.rename_replace_note) to c.textSecondary
                    else -> t(R.string.rename_add_note) to c.textSecondary
                }
                Text(note, fontSize = 13.sp, color = noteColor, lineHeight = 18.sp, modifier = Modifier.padding(top = 12.dp))
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (r.undo != null) PillButton(
                        t(R.string.rename_undo), tonal = true, enabled = !r.busy, modifier = Modifier.weight(1f),
                        onClick = {
                            r.busy = true
                            scope.launch {
                                val n = r.undo(context)
                                r.busy = false
                                r.result = tp(R.plurals.rename_restored, n, n)
                            }
                        },
                    )
                    PillButton(
                        if (changes > 0) tp(R.plurals.rename_rename_n, changes, changes) else t(R.string.rename_rename),
                        enabled = !r.busy && changes > 0 && problems == 0,
                        modifier = Modifier.weight(1f),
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
                }
            }
        }
    }
}

/** The files as one grouped card: the name they'll get, and underneath the name they have now (or what's wrong). */
@Composable
private fun FileList(rows: List<Renamer.Row>, modifier: Modifier) {
    val c = OneUi.colors
    val list = rememberLazyListState()
    // A folder line on top when they all live in the same place (the usual case).
    val folder = rows.map { it.file.parentFile?.path }.distinct().singleOrNull()
        ?.removePrefix(android.os.Environment.getExternalStorageDirectory().path)?.trim('/')
    LazyColumn(modifier.fadingEdges(list), state = list) {
        item(key = "head") {
            Text(
                listOfNotNull(tp(R.plurals.rename_files, rows.size, rows.size), folder?.ifEmpty { null }).joinToString(" · "),
                fontSize = 13.sp, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 8.dp, bottom = 8.dp),
            )
        }
        itemsIndexed(rows, key = { _, it -> it.file.path }) { i, row ->
            val first = i == 0; val last = i == rows.lastIndex
            val rad = OneUi.CardRadius
            Row(
                Modifier
                    .padding(horizontal = CardMargin)
                    .clip(RoundedCornerShape(
                        topStart = if (first) rad else 0.dp, topEnd = if (first) rad else 0.dp,
                        bottomStart = if (last) rad else 0.dp, bottomEnd = if (last) rad else 0.dp,
                    ))
                    .background(c.card)
                    .padding(start = 18.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        row.newName, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                        color = if (row.problem != null) c.error else c.text,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 21.sp,
                    )
                    val second = when (row.problem) {
                        Renamer.Problem.Empty -> t(R.string.rename_problem_empty)
                        Renamer.Problem.BadChar -> t(R.string.rename_problem_bad_char)
                        Renamer.Problem.Clash -> t(R.string.rename_problem_clash)
                        Renamer.Problem.Exists -> t(R.string.rename_problem_exists)
                        null -> if (row.changed) row.file.name else null
                    }
                    if (second != null) Text(
                        second, fontSize = 13.sp, color = if (row.problem != null) c.error else c.textSecondary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!Renamer.busy) SmallIcon(OneUiIcons.Close, t(R.string.audio_remove), true) {
                    Renamer.files.remove(row.file); Renamer.edited()
                }
            }
        }
        item(key = "end") { Spacer(Modifier.height(6.dp)) }
    }
}
