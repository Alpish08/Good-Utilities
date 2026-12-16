package com.tools.app.video

import androidx.compose.foundation.layout.height

import androidx.compose.foundation.layout.aspectRatio

import androidx.compose.foundation.layout.fillMaxHeight

import androidx.compose.foundation.layout.heightIn

import com.tools.app.R
import androidx.compose.foundation.layout.imePadding
import com.tools.app.ui.t
import androidx.compose.foundation.layout.widthIn
import android.content.ClipboardManager
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.tools.app.Storage
import com.tools.app.music.MusicDownloader
import com.tools.app.music.engine.EngineState
import com.tools.app.ui.*
import com.tools.app.ui.theme.OneUi
import java.util.Locale

@Composable
fun VideoDownloaderScreen(onBack: () -> Unit, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        VideoDownloader.attach(context)
        VideoSettings.load(context)
        MusicDownloader.prepareEngine()
    }
    val s by VideoDownloader.state.collectAsState()
    val engine by MusicDownloader.state.collectAsState()
    val busy = s.phase == VPhase.Downloading
    val focus = androidx.compose.ui.platform.LocalFocusManager.current

    OneUiScaffold(
        title = t(R.string.home_video_downloader),
        onBack = onBack,
        expandedTitle = true,
        actions = { com.tools.app.ui.OverflowMenu(listOf(t(R.string.music_settings) to onOpenSettings, com.tools.app.ui.tipsItem(VIDEO_TIPS))) },
        bottomBar = bottomBar(s, engine.engine is EngineState.Ready, onOpen = { focus.clearFocus(); VideoDownloader.fetch(s.link) }),
    ) {
        item(key = "link") { LinkCard(s) }

        val error = s.error
        if (error != null && !s.noAccess) item(key = "error") {
            Text(error, color = OneUi.colors.error, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(horizontal = 28.dp, vertical = 6.dp))
        }
        if (s.noAccess) card("noaccess") {
            ListRow(
                t(R.string.video_storage_access_needed),
                summary = Storage.NoAccess().message,
                summaryColor = OneUi.colors.error,
            )
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                val c = LocalContext.current
                PillButton(t(R.string.video_open_settings), onClick = { c.startActivity(Storage.accessIntent(c)) }, modifier = Modifier.fillMaxWidth())
            }
        }

        when (val e = engine.engine) {
            EngineState.Preparing -> card("engine") {
                ListRow(
                    t(R.string.music_preparing_download_engine),
                    summary = t(R.string.music_unpacking_yt_dlp_and_ffmpeg_only_happe),
                    trailing = { com.tools.app.ui.OneUiSpinner(Modifier.size(24.dp), color = OneUi.colors.accent, strokeWidth = 2.5.dp) },
                )
            }
            is EngineState.Failed -> card("engine") {
                ListRow(t(R.string.music_download_engine_failed_to_start), summary = e.message, summaryColor = OneUi.colors.error)
            }
            else -> Unit
        }

        val info = s.info
        when {
            // Reading the link: a spinner and one line under the link card (no card, no link repeated), as in Music downloader.
            s.phase == VPhase.Fetching -> item(key = "fetching") {
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    com.tools.app.ui.OneUiSpinner(Modifier.size(20.dp), color = OneUi.colors.accent, strokeWidth = 2.5.dp)
                    Text(t(R.string.music_reading_link), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = OneUi.colors.textSecondary, modifier = Modifier.padding(start = 12.dp))
                }
            }

            info == null -> Unit

            else -> {
                // As in Music downloader: what's happening, as a label close to the card.
                sectionLabel(
                    when (s.phase) {
                        VPhase.Downloading -> t(R.string.video_downloading) + "…"
                        VPhase.Finished -> t(R.string.music_saved)
                        else -> if (info.multi && info.items.size > 1) t(R.string.video_n_of_m_selected, s.selected.size, info.items.size) else t(R.string.music_ready_to_download)
                    },
                    key = "status",
                )
                item(key = "preview") { PreviewCard(info, s) }
                when (s.phase) {
                    VPhase.Downloading -> item(key = "progress") { ProgressCard(s) }
                    VPhase.Finished -> item(key = "finished") { FinishedCard(s) }
                    else -> Unit
                }
                if (info.multi && info.items.size > 1 && s.phase != VPhase.Finished) {
                    val allSelected = s.selected.size == info.items.size
                    sectionLabel(t(R.string.video_videos), key = "videos-label", trailing = if (s.phase == VPhase.Ready) {
                        {
                            Text(
                                if (allSelected) t(R.string.music_deselect_all) else t(R.string.music_select_all),
                                color = OneUi.colors.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { VideoDownloader.selectAll(!allSelected) }.padding(8.dp),
                            )
                        }
                    } else null)
                    cardList(info.items, key = { "item-${it.index}" }, dividerStart = 86.dp) { ItemRow(it, s) }
                }
            }
        }
    }
}

private val VIDEO_TIPS get() = listOf(
    com.tools.app.ui.Tip(t(R.string.video_supported_sites), t(R.string.video_youtube_tiktok_instagram_x_reddit_face)),
    com.tools.app.ui.Tip(t(R.string.video_share_from_any_app), t(R.string.video_tap_share_video_downloader_on_a_video)),
    com.tools.app.ui.Tip(t(R.string.video_saved_to, Storage.label(Storage.Folder.Videos)), t(R.string.video_ready_in_samsung_gallery_and_any_playe)),
)

@Composable
private fun LinkCard(s: VState) {
    val c = OneUi.colors
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val busy = s.phase == VPhase.Downloading
    RoundCard {
        Column(Modifier.padding(start = 20.dp, end = 14.dp, top = 6.dp, bottom = 6.dp)) {
            // As tall as the ✕ / paste button even while it is hidden (downloading), so the card doesn't shrink.
            Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = s.link,
                    onValueChange = VideoDownloader::setLink,
                    enabled = !busy,
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = com.tools.app.ui.theme.SamsungFont, fontSize = 16.sp, color = c.text),
                    cursorBrush = SolidColor(c.accent),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { focus.clearFocus(); VideoDownloader.fetch(s.link) }),
                    modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                    decorationBox = { inner ->
                        Box {
                            if (s.link.isEmpty()) Text(t(R.string.video_paste_a_link), fontSize = 16.sp, color = c.textSecondary.copy(alpha = 0.7f))
                            inner()
                        }
                    },
                )
                if (s.link.isNotEmpty() && !busy) ToolbarIcon(OneUiIcons.Close, t(R.string.about_clear)) { VideoDownloader.reset() }
                else if (!busy) ToolbarIcon(OneUiIcons.ContentPaste, t(R.string.music_paste)) {
                    val clip = context.getSystemService(ClipboardManager::class.java).primaryClip
                    val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                    if (!text.isNullOrBlank()) { focus.clearFocus(); VideoDownloader.fetch(text) }
                }
            }
        }
    }
}

/**
 * The video: its picture across the top (16:9, inset evenly from the card's edges with concentric corners), then the
 * title, channel, and what will be saved (site, length, quality and size).
 */
@Composable
private fun PreviewCard(info: VInfo, s: VState) {
    val c = OneUi.colors
    val inset = 10.dp
    RoundCard {
        AsyncImage(
            model = info.thumbnail, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.padding(inset).fillMaxWidth().aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(OneUi.CardRadius - inset)).background(c.divider),
        )
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 18.dp)) {
            Text(info.title, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (info.uploader.isNotBlank()) Text(info.uploader, fontSize = 14.sp, lineHeight = 18.sp, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            val meta = listOfNotNull(
                info.site.ifBlank { null },
                if (info.multi && info.items.size > 1) t(R.string.video_videos_2, info.items.size) else null,
                info.durationSec?.takeIf { it > 0 }?.let(::formatDuration),
                qualityLabel(info, s),
            ).joinToString(" · ")
            if (meta.isNotEmpty()) Text(meta, fontSize = 14.sp, lineHeight = 18.sp, color = c.textSecondary, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** "1080p ~115 MB": the quality that will be saved and its size, when the site says. */
private fun qualityLabel(info: VInfo, s: VState): String? {
    val heights = info.heights
    if (heights.isEmpty()) return null
    val fmt = heights.firstOrNull { it.height == s.quality } ?: heights.first()
    val sizes = info.items.filter { it.index in s.selected }.map { item ->
        val f = item.formats.filter { it.height == fmt.height }.maxByOrNull { it.size ?: 0L }
        f?.size?.let { it + if (f.hasAudio) 0L else (item.audioSize ?: 0L) }
    }
    val size = if (sizes.isNotEmpty() && sizes.all { it != null }) "~" + formatSize(sizes.sumOf { it!! }) else null
    return listOfNotNull("${fmt.shortSide}p", size).joinToString(" ")
}

@Composable
private fun ItemRow(item: VItem, s: VState) {
    val c = OneUi.colors
    val selecting = s.phase == VPhase.Ready
    ListRow(
        title = item.title,
        summary = listOfNotNull(item.uploader.ifBlank { null }, item.durationSec?.takeIf { it > 0 }?.let(::formatDuration)).joinToString(" · ").ifBlank { null },
        dimmed = selecting && item.index !in s.selected,
        leadingMedia = true,
        onClick = if (selecting) ({ VideoDownloader.toggle(item.index) }) else null,
        // A row with a thumbnail on the left keeps its selection circle on the right.
        leading = {
            AsyncImage(
                model = item.thumbnail, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(c.divider),
            )
        },
        trailing = if (selecting) ({ RoundCheck(item.index in s.selected) }) else null,
    )
}

@Composable
private fun ProgressCard(s: VState) {
    val c = OneUi.colors
    RoundCard {
        Column(Modifier.padding(20.dp)) {
            Text(
                if (s.total > 1) t(R.string.music_downloading_of, s.current, s.total) else s.status.removeSuffix("…").ifBlank { t(R.string.video_downloading) } + "…",
                fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = c.text,
            )
            ThinProgress(s.progress, Modifier.padding(top = 12.dp))
            Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Text(
                    listOfNotNull(if (s.total > 1) s.status.removeSuffix("…") else null, s.speed.ifBlank { null }).joinToString(" · "),
                    fontSize = 13.sp, color = c.textSecondary, modifier = Modifier.weight(1f),
                )
                Text("${(s.progress * 100).toInt()}%", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary)
            }
        }
    }
}

@Composable
private fun FinishedCard(s: VState) {
    val c = OneUi.colors
    val context = LocalContext.current
    RoundCard {
        ListRow(
            t(R.string.video_saved_to, s.savedLabel),
            summary = (s.saved.map { it.name } + listOfNotNull(if (s.failed > 0) t(R.string.video_failed, s.failed) + (s.error?.let { ": $it" } ?: "") else null)).joinToString("\n"),
            leading = { Icon(OneUiIcons.CheckCircle, null, tint = c.accent, modifier = Modifier.size(32.dp)) },
        )
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val uris = s.saved.mapNotNull { it.uri }
            if (s.saved.size == 1 && uris.size == 1) PillButton(t(R.string.video_open), tonal = true, icon = OneUiIcons.PlayArrow, modifier = Modifier.weight(1f), onClick = {
                val f = s.saved[0]
                val intent = Intent(Intent.ACTION_VIEW).setDataAndType(f.uri, f.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                runCatching { context.startActivity(intent) }.onFailure { Toast.makeText(context, t(R.string.video_no_app_can_open_this_file), Toast.LENGTH_SHORT).show() }
            })
            if (uris.isNotEmpty()) PillButton(t(R.string.video_share), tonal = true, icon = OneUiIcons.Share, modifier = Modifier.weight(1f), onClick = {
                val mime = s.saved.map { it.mime.substringBefore('/') }.distinct().singleOrNull()?.let { "$it/*" } ?: "*/*"
                val intent = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
                else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                intent.setType(if (uris.size == 1) s.saved[0].mime else mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                runCatching { context.startActivity(Intent.createChooser(intent, null)) }
            })
        }
    }
}

private fun bottomBar(s: VState, engineReady: Boolean, onOpen: () -> Unit): (@Composable () -> Unit)? = when (s.phase) {
    // Always there before a video loads, greyed out until there's a link (the keyboard's Go does the same).
    VPhase.Idle, VPhase.Fetching -> {
        {
            PillButton(
                t(R.string.music_open_link), onClick = onOpen,
                // Above the keyboard while you type a link.
                modifier = Modifier.fillMaxWidth().imePadding(),
                enabled = s.phase == VPhase.Idle && s.link.isNotBlank() && engineReady,
            )
        }
    }
    VPhase.Ready -> {
        {
            val n = s.selected.size
            PillButton(
                if (n > 1) t(R.string.video_download_videos, n) else t(R.string.video_download),
                onClick = VideoDownloader::download, enabled = n > 0 && engineReady,
                icon = OneUiIcons.Download, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    VPhase.Downloading -> {
        { PillButton(t(R.string.ui_cancel), onClick = VideoDownloader::cancel, tonal = true, modifier = Modifier.fillMaxWidth()) }
    }
    VPhase.Finished -> {
        { PillButton(t(R.string.music_new_link), onClick = VideoDownloader::reset, modifier = Modifier.fillMaxWidth()) }
    }
}

private fun formatSize(bytes: Long): String {
    val mb = bytes / 1048576.0
    return if (mb >= 1000) String.format(Locale.US, "%.1f GB", mb / 1024) else String.format(Locale.US, "%.0f MB", mb.coerceAtLeast(1.0))
}
