package com.tools.app.home

import com.tools.app.ui.t
import com.tools.app.ui.tp
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.tools.app.R
import com.tools.app.ui.ListRow
import com.tools.app.ui.OneUiDialog
import com.tools.app.ui.OneUiSpinner
import com.tools.app.ui.ThinProgress
import com.tools.app.ui.fadingEdges
import com.tools.app.ui.OneUiIcons
import com.tools.app.ui.ToolPage
import com.tools.app.ui.cardList
import com.tools.app.ui.sectionLabel
import com.tools.app.ui.theme.OneUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

private data class Credit(val name: String, val role: String, val url: String, val image: Int? = null, val imageBg: Color = Color.Transparent)

private fun developers() = listOf(
    Credit("Alpish08", t(R.string.about_developer_github), "https://github.com/Alpish08", R.drawable.avatar_alpish08),
    Credit("Claude", t(R.string.about_developer_ai_by_anthropic), "https://claude.ai", R.drawable.ic_claude, Color(0xFFF5F4EE)),
)

private fun libraries() = listOf(
    Credit("yt-dlp", t(R.string.home_music_downloader), "https://github.com/yt-dlp/yt-dlp"),
    Credit("FFmpeg", t(R.string.about_audio_conversion_merging_and_trimming), "https://ffmpeg.org"),
    Credit("Google ML Kit", t(R.string.home_background_remover), "https://developers.google.com/ml-kit/vision/subject-segmentation"),
    Credit("ARSCLib", t(R.string.about_apk_merging), "https://github.com/REAndroid/ARSCLib"),
    Credit("ZXing", t(R.string.about_qr_codes), "https://github.com/zxing/zxing"),
    Credit("Shizuku", t(R.string.about_shizuku_role), "https://github.com/RikkaApps/Shizuku"),
    Credit("JMdict (EDRDG), CC BY-SA 4.0", t(R.string.about_japanese_dictionary), "https://www.edrdg.org/jmdict/j_jmdict.html"),
    Credit("jmdict-simplified", t(R.string.about_jmdict_as_json), "https://github.com/scriptin/jmdict-simplified"),
    Credit("Kuromoji", t(R.string.about_japanese_word_splitting_ipadic), "https://github.com/atilika/kuromoji"),
    Credit("ML Kit", t(R.string.about_japanese_text_recognition_and_translat), "https://developers.google.com/ml-kit"),
    Credit("youtubedl-android", t(R.string.about_ytdl_android_role), "https://github.com/JunkFood02/youtubedl-android"),
    Credit("PdfBox-Android (Apache PDFBox)", t(R.string.about_pdfbox_role), "https://github.com/TomRoush/PdfBox-Android"),
    Credit("jsoup", t(R.string.about_jsoup_role), "https://jsoup.org"),
    Credit("JavaMail for Android", t(R.string.about_javamail_role), "https://javaee.github.io/javamail/Android"),
    Credit("apksig", t(R.string.about_apksig_role), "https://android.googlesource.com/platform/tools/apksig"),
    Credit("AndroidX Media3", t(R.string.about_media3_role), "https://github.com/androidx/media"),
    Credit("Coil", t(R.string.about_coil_role), "https://github.com/coil-kt/coil"),
    Credit("OkHttp", t(R.string.about_okhttp_role), "https://github.com/square/okhttp"),
    Credit("Haze", t(R.string.about_haze_role), "https://github.com/chrisbanes/haze"),
    Credit("Jetpack Compose & Material 3", t(R.string.about_compose_role), "https://developer.android.com/jetpack/compose"),
    Credit("AndroidX", t(R.string.about_androidx_role), "https://github.com/androidx/androidx"),
    Credit("Kotlin coroutines", t(R.string.about_coroutines_role), "https://github.com/Kotlin/kotlinx.coroutines"),
)

@Composable
private fun opener(): (String) -> Unit {
    val context = LocalContext.current
    return { url -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/**
 * Samsung's About page (Samsung Music, Samsung Internet): the app's name and version near the top, an empty middle,
 * and grey pill buttons stacked at the bottom (Ko-fi, the Discord, the GitHub repository), all as wide as the widest. The ⓘ at the top opens [AboutDetailsScreen].
 */
@Composable
fun AboutScreen(onBack: () -> Unit, onDetails: () -> Unit) {
    val context = LocalContext.current
    val c = OneUi.colors
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    val icon = remember { context.packageManager.getApplicationIcon(context.packageName).toBitmap(256, 256).asImageBitmap() }
    val open = opener()
    // Update check: runs when About opens (or on "Try again"), never in the background, and only for the package
    // this app publishes under — the -Pbridge build must not offer to install a different package's APK.
    val supported = remember { AppUpdater.isSupported(context) }
    var update by remember { mutableStateOf<UpdateState>(if (supported) UpdateState.Checking else UpdateState.Hidden) }
    var attempts by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    val startDownload: (AppRelease) -> Unit = { release ->
        downloadJob?.cancel()
        downloadJob = scope.launch {
            update = UpdateState.Downloading(release, 0L, release.apkBytes)
            try {
                val apk = AppUpdater.download(context, release) { done, total ->
                    update = UpdateState.Downloading(release, done, total)
                }
                AppUpdater.install(context, apk)
                // Back to the pill: if installing needed permission, tapping Update again reuses the downloaded APK.
                update = UpdateState.Available(release)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isActive) update = UpdateState.Failed(release)
            }
        }
    }
    LaunchedEffect(attempts) {
        if (!supported) return@LaunchedEffect
        update = UpdateState.Checking
        AppUpdater.cleanCache(context)
        update = try {
            AppUpdater.check(AppUpdater.installedVersion(context))?.let { UpdateState.Available(it) } ?: UpdateState.UpToDate
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            UpdateState.Failed(null)
        }
    }
    DisposableEffect(Unit) { onDispose { downloadJob?.cancel() } }
    ToolPage("", onBack, actions = { // A touch smaller than other toolbar icons, like Samsung Music's ⓘ.
        com.tools.app.ui.ToolbarIcon(OneUiIcons.Info, t(R.string.about_details), iconSize = 21.dp, onClick = onDetails) }, expandable = false) {
        val identity: @Composable (Dp) -> Unit = { iconSize ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(icon, null, Modifier.size(iconSize))
                Text(
                    context.getString(R.string.app_name), fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold,
                    color = c.text, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 18.dp),
                )
                Text(
                    t(R.string.about_version, version), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary,
                    modifier = Modifier.padding(top = 10.dp),
                )
                AboutUpdate(
                    state = update,
                    onRetry = { attempts++ },
                    onDownload = startDownload,
                    onCancel = {
                        downloadJob?.cancel()
                        (update as? UpdateState.Downloading)?.let { update = UpdateState.Available(it.release) }
                    },
                )
            }
        }
        val pills: @Composable () -> Unit = {
            Column(
                Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Max).widthIn(min = 240.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AboutPill(t(R.string.about_support_on_kofi)) { open("https://ko-fi.com/Alpish08") }
                AboutPill(t(R.string.about_send_feedback)) { open("https://discord.gg/SWw2ZNF95") }
                AboutPill(t(R.string.about_get_updates_github)) { open("https://github.com/Alpish08/Good-Utilities/releases/latest") }
            }
        }
        val wide = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        if (wide) {
            // Landscape, like Samsung Internet's: the app on the left half, the pills on the right, both centred on the
            // same line (the screen's middle, so the toolbar above doesn't push them down).
            androidx.compose.foundation.layout.Row(
                Modifier.weight(1f).fillMaxWidth().padding(bottom = 64.dp)
                    .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.Companion.navigationBars.only(androidx.compose.foundation.layout.WindowInsetsSides.Bottom)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { identity(64.dp) }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { pills() }
            }
        } else {
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(32.dp))
                identity(88.dp)
                Spacer(Modifier.weight(1f))
                pills()
                Spacer(Modifier.height(40.dp))
                Spacer(Modifier.windowInsetsBottomHeight(androidx.compose.foundation.layout.WindowInsets.Companion.navigationBars))
            }
        }
    }
}

/** One of About's pills: bold label, and the press shrinks it like One UI's buttons. [accent] is the update pill. */
@Composable
private fun AboutPill(text: String, modifier: Modifier = Modifier.fillMaxWidth(), accent: Boolean = false, onClick: () -> Unit) {
    val c = OneUi.colors
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val scale by com.tools.app.ui.pressScale(source, true, to = 0.961f)
    Box(
        modifier.height(52.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape).background(if (accent) c.accent else c.tonal)
            .clickable(source, androidx.compose.foundation.LocalIndication.current, onClick = onClick)
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 15.6.sp, fontWeight = FontWeight.Bold, color = if (accent) c.onAccent else c.text, maxLines = 1)
    }
}

/**
 * The update row under the version: the four-dot spinner while checking, "The latest version is already installed."
 * when there is nothing to do, an accent pill and the version badge when there is, an inline bar with Cancel while
 * it downloads, and a quiet "Try again" when the network is out.
 */
@Composable
private fun AboutUpdate(state: UpdateState, onRetry: () -> Unit, onDownload: (AppRelease) -> Unit, onCancel: () -> Unit) {
    if (state is UpdateState.Hidden) return
    val c = OneUi.colors
    var notes by remember { mutableStateOf<AppRelease?>(null) }
    Column(
        Modifier.padding(top = 16.dp).widthIn(max = 300.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (state) {
            UpdateState.Hidden -> {}
            UpdateState.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                OneUiSpinner(Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(t(R.string.updater_checking), fontSize = 13.5.sp, color = c.textSecondary, maxLines = 1)
            }
            UpdateState.UpToDate -> Text(
                t(R.string.updater_up_to_date), fontSize = 13.5.sp, color = c.textSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            is UpdateState.Available -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        t(R.string.updater_available), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold,
                        color = c.text, maxLines = 1,
                    )
                    Spacer(Modifier.width(8.dp))
                    VersionBadge(state.release.version)
                }
                Spacer(Modifier.height(12.dp))
                AboutPill(t(R.string.updater_update), Modifier.width(200.dp), accent = true) { onDownload(state.release) }
                if (state.release.notes.isNotBlank()) {
                    Text(
                        t(R.string.updater_whats_new), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.accent,
                        modifier = Modifier.padding(top = 6.dp).clip(CircleShape)
                            .clickable { notes = state.release }.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
            is UpdateState.Downloading -> {
                ThinProgress(if (state.total > 0) state.done.toFloat() / state.total else 0f, Modifier.width(200.dp))
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (state.total > 0) t(R.string.home_downloading_of, formatMb(state.done), formatMb(state.total))
                        else t(R.string.updater_downloading, formatMb(state.done)),
                        fontSize = 12.5.sp, color = c.textSecondary, maxLines = 1,
                    )
                    Text(
                        t(R.string.updater_cancel), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = c.accent,
                        modifier = Modifier.clip(CircleShape).clickable(onClick = onCancel)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            is UpdateState.Failed -> {
                Text(
                    t(R.string.updater_failed), fontSize = 13.5.sp, color = c.textSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Text(
                    t(R.string.updater_retry), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.accent,
                    modifier = Modifier.padding(top = 2.dp).clip(CircleShape)
                        .clickable { if (state.release != null) onDownload(state.release) else onRetry() }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
    notes?.let { release ->
        OneUiDialog(
            title = t(R.string.updater_whats_new_title, release.version),
            onDismiss = { notes = null },
            buttons = listOf(t(R.string.updater_close) to { notes = null }),
        ) {
            Text(release.notes, fontSize = 14.sp, lineHeight = 20.sp, color = c.textSecondary)
        }
    }
}

/** The release number as a small tinted pill beside "A newer version is available." */
@Composable
private fun VersionBadge(version: String) {
    val c = OneUi.colors
    Box(Modifier.clip(CircleShape).background(c.accentContainer).padding(horizontal = 10.dp, vertical = 3.dp)) {
        Text(version, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = c.accent, maxLines = 1)
    }
}

/** "820 KB" / "12.4 MB", as the rest of the app writes file sizes. */
private fun formatMb(bytes: Long): String =
    if (bytes < 1_000_000) "${(bytes / 1000).coerceAtLeast(1)} KB"
    else String.format(Locale.US, if (bytes < 10_000_000) "%.1f MB" else "%.0f MB", bytes / 1e6)

/** About › ⓘ: the developers, the crash log and the open-source credits. */
@Composable
fun AboutDetailsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val c = OneUi.colors
    var crashes by remember { androidx.compose.runtime.mutableIntStateOf(com.tools.app.CrashLog.count(context)) }
    val open = opener()
    val libraries = libraries()
    val developers = developers()
    var backingUp by remember { androidx.compose.runtime.mutableStateOf(false) }
    var restoring by remember { androidx.compose.runtime.mutableStateOf<Uri?>(null) }
    val pickBackup = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { restoring = it }
    com.tools.app.ui.OneUiScaffold(title = t(R.string.about_details), onBack = onBack) {
        sectionLabel(t(R.string.about_developers))
        cardList(developers, key = { "dev-" + it.name }, dividerStart = 72.dp) { d ->
            ListRow(
                d.name, summary = d.role,
                leading = { Avatar(d.image!!, d.imageBg) },
                trailing = { Icon(OneUiIcons.OpenExternal, null, tint = c.textSecondary, modifier = Modifier.size(20.dp)) },
                onClick = { open(d.url) },
            )
        }
        sectionLabel(t(R.string.about_diagnostics))
        cardList(listOf(Unit), key = { "crash-log" }) {
            val n = crashes
            ListRow(
                t(R.string.about_crash_log),
                summary = if (n == 0) t(R.string.about_no_crashes_recorded)
                else tp(R.plurals.about_crashes, n, n, com.tools.app.CrashLog.lastTime(context)),
                trailing = if (n == 0) null else ({
                    Text(
                        t(R.string.about_clear), color = c.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(CircleShape).clickable { com.tools.app.CrashLog.clear(context); crashes = 0 }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }),
                onClick = if (n == 0) null else ({ com.tools.app.CrashLog.share(context) }),
            )
        }
        // Backup: everything in one password-locked file, and back again (see Backup.kt).
        sectionLabel(t(R.string.backup_title))
        cardList(listOf(0, 1), key = { "backup-$it" }) { i ->
            if (i == 0) ListRow(t(R.string.backup_export), summary = t(R.string.backup_export_summary), onClick = { backingUp = true })
            else ListRow(t(R.string.backup_restore), summary = t(R.string.backup_restore_summary), onClick = { pickBackup.launch(arrayOf("*/*")) })
        }
        sectionLabel(t(R.string.about_open_source))
        cardList(libraries, key = { "lib-" + it.name }) { l ->
            ListRow(l.name, summary = l.role, onClick = { open(l.url) })
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
    if (backingUp) BackupDialog(onDismiss = { backingUp = false })
    restoring?.let { RestoreDialog(it, onDismiss = { restoring = null }) }
}

/** Round profile picture; logos sit inset on a soft background so they read like an avatar. */
@Composable
private fun Avatar(image: Int, background: Color) {
    val logo = background != Color.Transparent
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(background),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            androidx.compose.ui.res.painterResource(image), null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = if (logo) Modifier.size(24.dp) else Modifier.size(40.dp),
        )
    }
}
