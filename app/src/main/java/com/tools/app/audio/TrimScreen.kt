package com.tools.app.audio

import androidx.compose.foundation.combinedClickable

import com.tools.app.R
import com.tools.app.ui.t
import com.tools.app.ui.theme.IconColors
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.Icons
import android.media.MediaPlayer
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tools.app.ui.CardMargin
import com.tools.app.ui.EmptyState
import com.tools.app.ui.JobStatus
import com.tools.app.ui.OneUiIcons
import com.tools.app.ui.OneUiRangeSlider
import com.tools.app.ui.PillButton
import com.tools.app.ui.ToolPage
import com.tools.app.ui.ToolSplit
import com.tools.app.ui.ToolbarIcon
import com.tools.app.ui.theme.OneUi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TrimScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = OneUi.colors
    val clip by AudioJobs.trimClip
    var start by AudioJobs.trimStart
    var end by AudioJobs.trimEnd
    val work by AudioJobs.trim.collectAsState()
    var loading by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var playhead by remember { mutableFloatStateOf(-1f) }

    val player = remember(clip) { clip?.let { runCatching { MediaPlayer().apply { setDataSource(it.file.absolutePath); prepare() } }.getOrNull() } }
    DisposableEffect(player) { onDispose { player?.release(); playing = false; playhead = -1f } }

    var picking by remember { mutableStateOf(false) }
    fun open(uri: android.net.Uri) {
        loading = true
        AudioJobs.resetTrim()
        scope.launch {
            runCatching { Ffmpeg.import(context, uri, "trim${System.nanoTime()}") }
                .onSuccess { picked -> AudioJobs.trimClip.value?.file?.delete(); AudioJobs.trimClip.value = picked; start = 0; end = picked.durationMs }
                .onFailure { Toast.makeText(context, it.message ?: t(R.string.audio_couldn_t_open_that_file), Toast.LENGTH_SHORT).show() }
            loading = false
        }
    }
    if (picking) AudioPicker(multiple = false, onPicked = { picking = false; it.firstOrNull()?.let(::open) }, onDismiss = { picking = false })
    val choose = { picking = true }
    val running = work is Work.Running

    // Preview: plays the selection and stops at its end.
    LaunchedEffect(playing, player) {
        val p = player ?: return@LaunchedEffect
        if (!playing) { if (p.isPlaying) p.pause(); return@LaunchedEffect }
        p.seekTo(start, MediaPlayer.SEEK_CLOSEST)
        p.start()
        while (playing) {
            val pos = p.currentPosition.toLong()
            playhead = pos / clip!!.durationMs.toFloat()
            if (pos >= end || !p.isPlaying) { playing = false; break }
            delay(50)
        }
        if (p.isPlaying) p.pause()
        playhead = -1f
    }

    val actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        if (clip != null && !running) ToolbarIcon(OneUiIcons.Add, t(R.string.audio_choose_another), choose)
        com.tools.app.ui.TipsMenu(TRIM_TIPS)
    }
    val cl = clip
    if (cl == null) {
        ToolPage(t(R.string.home_audio_trimmer), onBack, expandable = false, actions = actions) {
            EmptyState(
                Icons.Rounded.ContentCut, IconColors.Purple, t(R.string.audio_trim_a_song),
                t(R.string.audio_cut_the_start_and_end_off_any_audio_fi),
                if (loading) t(R.string.audio_opening) else t(R.string.audio_choose_audio), choose,
            )
        }
        return
    }
    val total = cl.durationMs.toFloat()

    // A page like the others (the title folds and can be pulled down): the song in one card, the controls in the
    // next, both at the top; only Save stays fixed at the bottom.
    com.tools.app.ui.OneUiScaffold(
        title = t(R.string.home_audio_trimmer),
        onBack = onBack,
        actions = actions,
        bottomBar = {
            PillButton(
                if (running) t(R.string.video_saving) else t(R.string.audio_save_trimmed_copy),
                enabled = !running && (start > 0 || end < cl.durationMs),
                modifier = Modifier.fillMaxWidth(),
                onClick = { playing = false; AudioJobs.startTrim(context) },
            )
        },
    ) {
        // What you're cutting.
        item(key = "song") {
            com.tools.app.ui.RoundCard {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(cl.name, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    Text(clock(end - start), fontSize = 44.sp, fontWeight = FontWeight.Bold, color = c.accent, modifier = Modifier.padding(top = 6.dp))
                    Text(t(R.string.audio_of, clock(cl.durationMs)), fontSize = 15.sp, color = c.textSecondary)
                }
            }
        }

        // One card: Start and End with the preview button between them, the range, and the save's progress or result.
        item(key = "controls") { com.tools.app.ui.RoundCard { Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t(R.string.audio_start), fontSize = 13.sp, color = c.textSecondary)
                    Text(clock(start), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                }
                PlayButton(playing, enabled = player != null, modifier = Modifier) { playing = !playing }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(t(R.string.audio_end), fontSize = 13.sp, color = c.textSecondary)
                    Text(clock(end), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.text)
                }
            }
            OneUiRangeSlider(
                start / total, end / total,
                onChange = { s, e ->
                    if (running) return@OneUiRangeSlider
                    playing = false
                    start = (s * total).toLong(); end = (e * total).toLong()
                    AudioJobs.resetTrim()
                },
                minGap = (500f / total).coerceAtMost(0.5f),
                marker = playhead.takeIf { it >= 0f },
                modifier = Modifier.padding(top = 4.dp),
            )
            JobStatus(
                running = (work as? Work.Running)?.progress,
                done = (work as? Work.Done)?.fileName,
                error = (work as? Work.Failed)?.message,
                onCancel = AudioJobs::cancelTrim,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        } } }
    }
}

/** Plays the selection; holding it says what it does. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun PlayButton(playing: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = OneUi.colors
    var hint by remember { mutableStateOf(false) }
    val view = androidx.compose.ui.platform.LocalView.current
    val label = if (playing) t(R.string.audio_pause) else t(R.string.audio_play_selection)
    Box(
        modifier.size(56.dp).clip(CircleShape).background(c.tonal).combinedClickable(
            enabled = enabled, onClick = onClick, hapticFeedbackEnabled = false,
            onLongClick = { view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); hint = true },
        ),
        contentAlignment = Alignment.Center,
    ) {
        if (hint) com.tools.app.ui.IconLabel(label) { hint = false }
        Icon(if (playing) OneUiIcons.Pause else OneUiIcons.PlayArrow, label, tint = c.text, modifier = Modifier.size(30.dp))
    }
}

private val TRIM_TIPS get() = listOf(
    com.tools.app.ui.Tip(t(R.string.audio_tip_trim_quality_title), t(R.string.audio_tip_trim_quality_text)),
    com.tools.app.ui.Tip(t(R.string.audio_tip_trim_preview_title), t(R.string.audio_tip_trim_preview_text)),
    com.tools.app.ui.Tip(t(R.string.audio_tip_saved_title_trim), t(R.string.audio_tip_trim_saved_text, com.tools.app.Storage.label(com.tools.app.Storage.Folder.Audio))),
)

private fun Modifier.clickableNoRipple(enabled: Boolean, onClick: () -> Unit) =
    this.clickable(enabled = enabled, onClick = onClick)

private fun clock(ms: Long): String {
    val tenths = (ms / 100) % 10
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d.%d".format(s / 3600, (s % 3600) / 60, s % 60, tenths)
    else "%d:%02d.%d".format(s / 60, s % 60, tenths)
}
