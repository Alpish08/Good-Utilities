package com.tools.app.video

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.tools.app.R
import com.tools.app.Storage
import com.tools.app.ui.ListRow
import com.tools.app.ui.OneUiScaffold
import com.tools.app.ui.OneUiSwitch
import com.tools.app.ui.RadioDot
import com.tools.app.ui.card
import com.tools.app.ui.cardList
import com.tools.app.ui.sectionLabel
import com.tools.app.ui.t

/** Video downloader › ⋮ › Settings: what every download uses, on every site. */
@Composable
fun VideoSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { VideoSettings.load(context) }
    // quality (short side, 0 = best), label, summary
    val qualities = listOf(
        Triple(0, t(R.string.video_best_available), t(R.string.video_q_best_summary)),
        Triple(1080, "1080p", t(R.string.video_q_1080_summary)),
        Triple(720, "720p", t(R.string.video_q_720_summary)),
        Triple(480, "480p", t(R.string.video_q_480_summary)),
    )
    OneUiScaffold(title = t(R.string.music_download_settings), onBack = onBack) {
        sectionLabel(t(R.string.video_quality))
        cardList(qualities, key = { "q-${it.first}" }) { (q, label, summary) ->
            ListRow(
                label, summary = summary,
                onClick = { VideoSettings.setMaxQuality(context, q) },
                leading = { RadioDot(VideoSettings.maxQuality == q) },
            )
        }

        sectionLabel(t(R.string.video_format))
        card("format") {
            val on = VideoSettings.compatible
            ListRow(
                t(R.string.video_compatible_format),
                summary = if (on) t(R.string.video_h_264_aac_in_mp4_plays_everywhere_incl) else t(R.string.video_best_quality_in_any_codec_vp9_av1_some),
                onClick = { VideoSettings.setCompatible(context, !on) },
                trailing = { OneUiSwitch(on) },
            )
        }

        sectionLabel(t(R.string.home_about))
        card("about") {
            ListRow(t(R.string.music_save_location), summary = Storage.label(Storage.Folder.Videos))
            com.tools.app.ui.CardDivider()
            ListRow(t(R.string.music_for_personal_use), summary = t(R.string.music_only_download_content_you_have_the_rig))
        }
    }
}
