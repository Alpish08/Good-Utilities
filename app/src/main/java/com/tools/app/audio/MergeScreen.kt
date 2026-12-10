package com.tools.app.audio

import com.tools.app.ui.sectionLabel
import com.tools.app.ui.cardList

import androidx.compose.foundation.combinedClickable

import com.tools.app.ui.tp
import com.tools.app.R
import com.tools.app.ui.t
import com.tools.app.ui.theme.IconColors
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.Icons
import com.tools.app.ui.OneUiIcons
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tools.app.ui.CardMargin
import com.tools.app.ui.EmptyState
import com.tools.app.ui.fadingEdges
import com.tools.app.ui.JobStatus
import com.tools.app.ui.OneUiSlider
import com.tools.app.ui.PillButton
import com.tools.app.ui.ToolPage
import com.tools.app.ui.ToolbarIcon
import com.tools.app.ui.formatDuration
import com.tools.app.ui.theme.OneUi
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun MergeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = OneUi.colors
    val clips = AudioJobs.clips
    var fade by AudioJobs.crossfade
    val work by AudioJobs.merge.collectAsState()
    var adding by remember { mutableStateOf(false) }

    var picking by remember { mutableStateOf(false) }
    fun importAll(uris: List<android.net.Uri>) {
        if (uris.isEmpty()) return
        AudioJobs.resetMerge()
        adding = true
        scope.launch {
            var failed = 0
            for (u in uris) {
                runCatching { Ffmpeg.import(context, u, "m${System.nanoTime()}") }
                    .onSuccess { clips += it }.onFailure { failed++ }
            }
            adding = false
            if (failed > 0) Toast.makeText(context, tp(R.plurals.audio_couldnt_add, failed), Toast.LENGTH_SHORT).show()
        }
    }
    if (picking) AudioPicker(multiple = true, onPicked = { picking = false; importAll(it) }, onDismiss = { picking = false })
    val add = { picking = true }
    val running = work is Work.Running

    val actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        if (clips.isNotEmpty() && !running) ToolbarIcon(OneUiIcons.Add, t(R.string.audio_add_audio), add)
        com.tools.app.ui.TipsMenu(MERGE_TIPS)
    }
    if (clips.isEmpty()) {
        ToolPage(t(R.string.home_audio_merger), onBack, expandable = false, actions = actions) {
            EmptyState(
                Icons.AutoMirrored.Rounded.QueueMusic, IconColors.Orange, t(R.string.audio_merge_songs),
                t(R.string.audio_join_tracks_into_one_mp3_blending_each),
                if (adding) t(R.string.audio_adding) else t(R.string.audio_add_audio_files), add,
            )
        }
        return
    }

    // A list page like the others (the title folds, the buttons float over it), with the settings card held at the
    // bottom of the screen as the page's bottom bar.
    com.tools.app.ui.OneUiScaffold(
        title = t(R.string.home_audio_merger),
        onBack = onBack,
        actions = actions,
        // Only the action stays at the bottom; the crossfade card follows the songs.
        bottomBar = {
            PillButton(
                if (running) t(R.string.audio_merging) else t(R.string.audio_merge_to_mp3),
                enabled = !running && !adding && clips.size >= 2,
                modifier = Modifier.fillMaxWidth(),
                onClick = { AudioJobs.startMerge(context) },
            )
        },
    ) {
        // How many songs and how long the result is, as the list's label.
        sectionLabel(
            com.tools.app.ui.tp(R.plurals.audio_merge_summary, clips.size, clips.size, formatDuration((AudioJobs.mergedLengthMs() / 1000).toInt())),
            key = "summary",
        )
        cardList(clips.toList(), key = { it.file.name }, dividerStart = 46.dp) { clip ->
            val i = clips.indexOf(clip)
            val first = i == 0; val last = i == clips.lastIndex
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${i + 1}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.accent, modifier = Modifier.padding(end = 14.dp))
                Column(Modifier.weight(1f)) {
                    Text(clip.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(formatDuration((clip.durationMs / 1000).toInt()), fontSize = 13.sp, color = c.textSecondary)
                }
                if (!running) {
                    SmallIcon(OneUiIcons.ChevronUp, t(R.string.audio_move_up), !first) { clips.add(i - 1, clips.removeAt(i)) }
                    SmallIcon(OneUiIcons.ChevronDown, t(R.string.audio_move_down), !last) { clips.add(i + 1, clips.removeAt(i)) }
                    SmallIcon(OneUiIcons.Close, t(R.string.audio_remove), true) { clips.removeAt(i); AudioJobs.resetMerge() }
                }
            }
        }
        if (adding) item(key = "adding") { Text(t(R.string.audio_adding), fontSize = 14.sp, color = c.textSecondary, modifier = Modifier.padding(28.dp, 10.dp)) }
        item(key = "crossfade") { com.tools.app.ui.RoundCard { MergeCard(running, work, fade, { fade = it }) } }
    }
}

/** Crossfade, and the merge's progress or result, in the card under the songs. */
@Composable
private fun MergeCard(running: Boolean, work: Work, fade: Float, setFade: (Float) -> Unit) {
    val c = OneUi.colors
    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 8.dp)) {
        val effective = AudioJobs.effectiveFade()
        Row(Modifier.fillMaxWidth()) {
            Text(t(R.string.audio_crossfade), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.text, modifier = Modifier.weight(1f))
            Text(if (effective <= 0f) t(R.string.ui_off) else "${"%.1f".format(effective)} s", fontSize = 15.sp, color = c.textSecondary)
        }
        OneUiSlider(fade, { if (!running) { setFade((it * 2).roundToInt() / 2f); AudioJobs.resetMerge() } }, valueRange = 0f..12f)
        JobStatus(
            running = (work as? Work.Running)?.progress,
            done = (work as? Work.Done)?.fileName,
            error = (work as? Work.Failed)?.message,
            onCancel = AudioJobs::cancelMerge,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

private val MERGE_TIPS get() = listOf(
    com.tools.app.ui.Tip(t(R.string.audio_tip_order_title), t(R.string.audio_tip_order_text)),
    com.tools.app.ui.Tip(t(R.string.audio_crossfade), t(R.string.audio_tip_crossfade_text)),
    com.tools.app.ui.Tip(t(R.string.audio_tip_saved_title), t(R.string.audio_tip_saved_text, com.tools.app.Storage.label(com.tools.app.Storage.Folder.Audio))),
)

/** A small round icon button; holding it shows what it does, like the toolbar's. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun SmallIcon(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    val c = OneUi.colors
    var hint by remember { mutableStateOf(false) }
    val view = androidx.compose.ui.platform.LocalView.current
    Box(
        Modifier.size(40.dp).clip(CircleShape).combinedClickable(
            enabled = enabled, onClick = onClick, hapticFeedbackEnabled = false,
            onLongClick = { view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); hint = true },
        ),
        contentAlignment = Alignment.Center,
    ) {
        if (hint) com.tools.app.ui.IconLabel(description) { hint = false }
        Icon(icon, description, tint = if (enabled) c.text else c.textSecondary.copy(alpha = 0.35f), modifier = Modifier.size(22.dp))
    }
}
