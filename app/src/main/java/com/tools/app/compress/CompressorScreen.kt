package com.tools.app.compress

import com.tools.app.R
import com.tools.app.ui.t
import androidx.compose.foundation.layout.Spacer
import com.tools.app.ui.ColorIcon
import com.tools.app.ui.theme.IconColors
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.Icons
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tools.app.Storage
import com.tools.app.audio.AudioPicker
import com.tools.app.ui.CardMargin
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import com.tools.app.ui.sectionLabel
import com.tools.app.ui.card
import com.tools.app.ui.Chip
import com.tools.app.ui.OneUiIcons
import com.tools.app.ui.OneUiSwitch
import com.tools.app.ui.PillButton
import com.tools.app.ui.SegmentedControl
import com.tools.app.ui.ThinProgress
import com.tools.app.ui.ToolPage
import com.tools.app.ui.ToolSplit
import com.tools.app.ui.ToolbarIcon
import com.tools.app.ui.formatDuration
import com.tools.app.ui.theme.OneUi
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CompressorScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val c = OneUi.colors
    val jobs = CompressJobs
    val mode = jobs.mode.intValue
    val isVideo = mode == 0
    val isPhoto = mode == 2
    val video by jobs.video
    val audio by jobs.audio
    val photos by jobs.photos
    val vWork by jobs.videoWork.collectAsState()
    val aWork by jobs.audioWork.collectAsState()
    val pWork by jobs.photoWork.collectAsState()
    val work = when (mode) { 0 -> vWork; 1 -> aWork; else -> pWork }
    val running = work is CWork.Running
    val loading by jobs.loading
    val pickError by jobs.pickError
    var pickingAudio by remember { mutableStateOf(false) }

    val videoPicker = rememberLauncherForActivityResult(com.tools.app.ui.GalleryPick()) { it?.let { u -> jobs.pickVideo(context, u) } }
    val photoPicker = rememberLauncherForActivityResult(com.tools.app.ui.GalleryPickMultiple()) { jobs.pickPhotos(context, it) }
    fun chooseKind(m: Int) {
        when (m) {
            0 -> videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            2 -> photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            else -> pickingAudio = true
        }
    }
    val choose = { chooseKind(mode) }
    if (pickingAudio) AudioPicker(
        multiple = false,
        onPicked = { pickingAudio = false; it.firstOrNull()?.let { u -> jobs.pickAudio(context, u) } },
        onDismiss = { pickingAudio = false },
    )

    val hasFile = when (mode) { 0 -> video != null; 1 -> audio != null; else -> photos != null }
    val chooseLabel = t(when (mode) { 0 -> R.string.compress_choose_video; 1 -> R.string.compress_choose_audio; else -> R.string.compress_choose_photos })
    fun chooseFor(m: Int) { jobs.mode.intValue = m; chooseKind(m) }

    val tips = listOf(
        com.tools.app.ui.Tip(t(R.string.video_video), t(R.string.compress_re_encode_with_the_phone_s_hardware_en)),
        com.tools.app.ui.Tip(t(R.string.convert_audio), t(R.string.compress_convert_to_mp3_aac_or_opus_at_a_lower)),
        com.tools.app.ui.Tip(t(R.string.compress_photo), t(R.string.compress_saved_as_jpeg_to_location_and_camera_d, Storage.label(Storage.Folder.Pictures, "Compressed"))),
    )

    // + brings the start page back to pick another file (of any kind); a new pick, or back, returns to the options.
    var startOpen by remember { mutableStateOf(false) }
    LaunchedEffect(video, audio, photos) { startOpen = false }
    val anyFile = video != null || audio != null || photos != null
    val closeStart = {
        startOpen = false
        // Picking was cancelled: show a kind that has a file.
        if (!hasFile) jobs.mode.intValue = when { video != null -> 0; audio != null -> 1; else -> 2 }
    }
    androidx.activity.compose.BackHandler(enabled = startOpen && anyFile) { closeStart() }

    // Start page: one button per kind, stacked like Print's.
    if (!anyFile || startOpen) {
        ToolPage(t(R.string.home_compressor), { if (startOpen && anyFile) closeStart() else onBack() }, expandable = false, actions = { com.tools.app.ui.TipsMenu(tips) }) {
            Box(Modifier.weight(1f)) {
                com.tools.app.ui.EmptyState(
                    Icons.Rounded.Compress, IconColors.Teal, t(R.string.compress_empty_title),
                    pickError ?: t(R.string.compress_empty_summary),
                    if (loading) t(R.string.audio_opening) else t(R.string.compress_choose_photos), { if (!loading) chooseFor(2) },
                    secondary = t(R.string.compress_choose_video) to { if (!loading) chooseFor(0) },
                    more = listOf(t(R.string.compress_choose_audio) to { if (!loading) chooseFor(1) }),
                )
            }
        }
        return
    }

    com.tools.app.ui.OneUiScaffold(
        title = t(R.string.home_compressor), onBack = onBack,
        actions = {
            if (!running) ToolbarIcon(OneUiIcons.Add, t(R.string.compress_empty_title)) { startOpen = true }
            com.tools.app.ui.TipsMenu(tips)
        },
        bottomBar = {
            if (running) PillButton(
                t(R.string.ui_cancel), tonal = true, modifier = Modifier.fillMaxWidth(),
                onClick = when (mode) { 0 -> jobs::cancelVideo; 1 -> jobs::cancelAudio; else -> jobs::cancelPhotos },
            ) else PillButton(
                t(R.string.compress_compress), modifier = Modifier.fillMaxWidth(), enabled = hasFile,
                onClick = { when (mode) { 0 -> jobs.startVideo(context); 1 -> jobs.startAudio(context); else -> jobs.startPhotos(context) } },
            )
        },
    ) {
        card("file") {
            when (mode) {
                0 -> video?.let { VideoHeader(it) }
                1 -> audio?.let { AudioHeader(it) }
                else -> photos?.let { PhotoHeader(it) }
            }
            // A tab with nothing picked yet: its picker, in the file's place.
            if (!hasFile) com.tools.app.ui.ListRow(if (loading) t(R.string.audio_opening) else chooseLabel, onClick = { if (!loading) choose() })
        }
        pickError?.let { e -> item(key = "pick-error") { Text(e, fontSize = 13.sp, color = c.error, modifier = Modifier.padding(horizontal = 28.dp)) } }
        if (work !is CWork.Idle) card("status") { Box(Modifier.padding(18.dp)) { Status(work) } }
        sectionLabel(t(R.string.convert_options), key = "options-label")
        card("options") {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (mode) {
                    0 -> VideoOptions(video, !running)
                    1 -> AudioOptions(audio, !running)
                    else -> PhotoOptions(photos, !running)
                }
            }
        }
    }
}

/** The picked file as one row: a small picture (video, photos), its name, and the facts that matter for size. */
@Composable
private fun FileRow(thumb: android.graphics.Bitmap?, showThumb: Boolean, name: String, facts: String) {
    val c = OneUi.colors
    if (showThumb) {
        // Like Music downloader's cover: 10 dp from the card's edges, corners concentric with the card's.
        val inset = 10.dp
        Row(Modifier.fillMaxWidth().padding(inset), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(92.dp).clip(RoundedCornerShape(OneUi.CardRadius - inset)).background(c.tonal)) {
                thumb?.let { Image(it.asImageBitmap(), null, Modifier.size(92.dp), contentScale = ContentScale.Crop) }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f).padding(top = 10.dp, bottom = 10.dp, end = 10.dp)) {
                Text(name, fontSize = 15.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = c.text, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(facts, fontSize = 13.sp, lineHeight = 17.sp, color = c.textSecondary, modifier = Modifier.padding(top = 2.dp))
            }
        }
        return
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = 15.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(facts, fontSize = 13.sp, lineHeight = 17.sp, color = c.textSecondary, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun VideoHeader(v: VideoSource) = FileRow(
    v.thumb, true, v.name,
    listOf(formatDuration((v.durationMs / 1000).toInt()), "${v.width}×${v.height}", size(v.sizeBytes), mbps(v.bitrate)).joinToString(" · "),
)

@Composable
private fun AudioHeader(a: AudioSource) = FileRow(
    null, false, a.clip.name,
    size(a.sizeBytes) + " · " + t(R.string.compress_kbps, formatDuration((a.clip.durationMs / 1000).toInt()), (a.bitrate / 1000.0).roundToInt(), a.clip.ext.uppercase()),
)

@Composable
private fun VideoOptions(v: VideoSource?, enabled: Boolean) {
    val jobs = CompressJobs
    val c = OneUi.colors
    val short = v?.let { minOf(it.width, it.height) } ?: Int.MAX_VALUE
    OptionLabel(t(R.string.convert_resolution))
    ChipRow {
        ResolutionOptions.filter { (h, _) -> h == 0 || h < short }.forEach { (h, label) ->
            Chip(label, jobs.resolution.intValue == h, { if (enabled) { jobs.resolution.intValue = h; jobs.resetDone() } }, Modifier.weight(1f), horizontalPadding = 4.dp)
        }
    }
    OptionDivider()
    OptionLabel(t(R.string.video_quality))
    ChipRow {
        QualityLabels.forEachIndexed { i, label ->
            Chip(label, jobs.quality.intValue == i, { if (enabled) { jobs.quality.intValue = i; jobs.resetDone() } }, Modifier.weight(1f), horizontalPadding = 4.dp)
        }
    }
    OptionDivider()
    OptionLabel(t(R.string.compress_codec))
    ChipRow {
        Chip(t(R.string.compress_h_264_compatible), !jobs.hevc.value, { if (enabled) { jobs.hevc.value = false; jobs.resetDone() } }, Modifier.weight(1f), horizontalPadding = 4.dp)
        if (CompressJobs.hevcSupported) Chip(t(R.string.compress_hevc_smaller), jobs.hevc.value, { if (enabled) { jobs.hevc.value = true; jobs.resetDone() } }, Modifier.weight(1f), horizontalPadding = 4.dp)
    }
    OptionDivider()
    SwitchRow(t(R.string.compress_remove_audio), jobs.removeAudio.value) { if (enabled) { jobs.removeAudio.value = it; jobs.resetDone() } }
    if (v != null) Estimate(jobs.estimateVideoBytes(v), v.sizeBytes)
}

@Composable
private fun PhotoHeader(p: PhotoSource) {
    val first = p.items.first()
    FileRow(
        p.thumb, true,
        if (p.items.size == 1) first.name else t(R.string.compress_photos, p.items.size),
        (if (p.items.size == 1) "${first.width}×${first.height} · " else "") + size(p.totalBytes),
    )
}

@Composable
private fun PhotoOptions(p: PhotoSource?, enabled: Boolean) {
    val jobs = CompressJobs
    val c = OneUi.colors
    OptionLabel(t(R.string.compress_longest_side_px))
    ChipRow {
        PhotoSizes.forEach { (px, label) ->
            Chip(label, jobs.photoSide.intValue == px, { if (enabled) { jobs.photoSide.intValue = px; jobs.resetDone() } }, Modifier.weight(1f), horizontalPadding = 4.dp)
        }
    }
    OptionDivider()
    OptionLabel(t(R.string.video_quality))
    ChipRow {
        QualityLabels.forEachIndexed { i, label ->
            Chip(label, jobs.photoQuality.intValue == i, { if (enabled) { jobs.photoQuality.intValue = i; jobs.resetDone() } }, Modifier.weight(1f), horizontalPadding = 4.dp)
        }
    }
    OptionDivider()
    OptionLabel(t(R.string.compress_max_file_size))
    ChipRow {
        PhotoLimits.forEach { (kb, label) ->
            Chip(label, jobs.photoLimit.intValue == kb, { if (enabled) { jobs.photoLimit.intValue = kb; jobs.resetDone() } }, Modifier.weight(1f), horizontalPadding = 4.dp)
        }
    }
}

@Composable
private fun AudioOptions(a: AudioSource?, enabled: Boolean) {
    val jobs = CompressJobs
    val c = OneUi.colors
    OptionLabel(t(R.string.video_format))
    ChipRow {
        AudioFormat.entries.forEach { f ->
            Chip(f.label, jobs.format.value == f, {
                if (enabled) { jobs.format.value = f; jobs.kbps.intValue = f.defaultKbps; jobs.resetDone() }
            }, Modifier.weight(1f), horizontalPadding = 4.dp)
        }
    }
    OptionDivider()
    OptionLabel(t(R.string.compress_bitrate))
    ChipRow {
        AudioBitrates.forEach { k -> Chip("$k", jobs.kbps.intValue == k, { if (enabled) { jobs.kbps.intValue = k; jobs.resetDone() } }, Modifier.weight(1f), horizontalPadding = 4.dp) }
        Text("kbps", fontSize = 13.sp, color = c.textSecondary, modifier = Modifier.align(Alignment.CenterVertically))
    }
    OptionDivider()
    SwitchRow(t(R.string.compress_mono), jobs.mono.value) { if (enabled) { jobs.mono.value = it; jobs.resetDone() } }
    OptionDivider()
    SwitchRow(if (jobs.format.value == AudioFormat.Opus) t(R.string.compress_keep_tags) else t(R.string.compress_keep_tags_and_cover_art), jobs.keepMeta.value) { if (enabled) { jobs.keepMeta.value = it; jobs.resetDone() } }
    if (a != null) Estimate(jobs.estimateAudioBytes(a), a.sizeBytes)
}

@Composable
private fun Estimate(est: Long, original: Long) {
    val c = OneUi.colors
    val bigger = original > 0 && est >= original
    Text(
        if (original > 0 && !bigger) t(R.string.compress_estimated_size_about_smaller, size(est), ((1 - est.toDouble() / original) * 100).roundToInt())
        else if (bigger) t(R.string.compress_estimated_size_that_isn_t_smaller_than, size(est))
        else t(R.string.compress_estimated_size, size(est)),
        fontSize = 13.sp, color = if (bigger) c.error else c.textSecondary,
    )
}

@Composable
private fun OptionDivider() = androidx.compose.material3.HorizontalDivider(thickness = 1.dp, color = OneUi.colors.divider)

@Composable
private fun OptionLabel(text: String) = Text(text, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = OneUi.colors.text, modifier = Modifier.padding(bottom = 0.dp))

@Composable
private fun ChipRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth().padding(top = 0.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onChange(!checked) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = OneUi.colors.text, modifier = Modifier.weight(1f))
        OneUiSwitch(checked, onCheckedChange = onChange)
    }
}

@Composable
private fun Status(work: CWork) {
    val c = OneUi.colors
    val context = LocalContext.current
    when (work) {
        is CWork.Running -> Column(Modifier.fillMaxWidth()) {
            Text((work.note ?: t(R.string.compress_compressing)) + " ${(work.progress * 100).roundToInt()}%", fontSize = 14.sp, color = c.textSecondary)
            ThinProgress(work.progress, Modifier.padding(top = 8.dp))
        }
        is CWork.Done -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val saved = if (work.before > 0) ((1 - work.after.toDouble() / work.before) * 100).roundToInt() else 0
                Text(
                    "${size(work.before)} → ${size(work.after)}" + if (saved > 0) t(R.string.compress_saved, saved) else "",
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.success,
                )
                Text(t(R.string.ui_saved_to, Storage.label(work.folder, work.sub), work.fileName), fontSize = 12.sp, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            val uris = work.shareUris.ifEmpty { listOfNotNull(work.shareUri) }
            if (uris.isNotEmpty()) {
                Text(
                    t(R.string.video_share), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.accent,
                    modifier = Modifier.clip(CircleShape).clickable {
                        val send = if (uris.size == 1) Intent(Intent.ACTION_SEND).setType(work.mime).putExtra(Intent.EXTRA_STREAM, uris.first())
                        else Intent(Intent.ACTION_SEND_MULTIPLE).setType(work.mime).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        is CWork.Failed -> Text(work.message, fontSize = 14.sp, color = c.error)
        CWork.Idle -> {}
    }
}

private fun size(bytes: Long): String = when {
    bytes <= 0 -> "—"
    bytes >= 1_000_000_000 -> String.format(Locale.US, "%.2f GB", bytes / 1e9)
    bytes >= 1_000_000 -> String.format(Locale.US, "%.1f MB", bytes / 1e6)
    else -> "${(bytes / 1000.0).roundToInt()} KB"
}

private fun mbps(bps: Long): String = if (bps <= 0) "—" else String.format(Locale.US, "%.1f Mbps", bps / 1e6)
