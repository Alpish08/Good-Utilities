package com.tools.app.clone

import com.tools.app.ui.cardRim
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tools.app.R
import com.tools.app.print.OneUiField
import com.tools.app.ui.CardMargin
import com.tools.app.ui.EmptyState
import com.tools.app.ui.OneUiIcons
import com.tools.app.ui.PillButton
import com.tools.app.ui.ToolPage
import com.tools.app.ui.ToolbarIcon
import com.tools.app.ui.fadingEdges
import com.tools.app.ui.t
import com.tools.app.ui.theme.IconColors
import com.tools.app.ui.theme.OneUi
import kotlinx.coroutines.launch
import java.io.File

/** What the cloner is working on; kept while you visit Settings or the installer. */
private object ClonerState {
    var src by mutableStateOf<AppCloner.Source?>(null)
    var label by mutableStateOf("")
    var pkg by mutableStateOf("")
    var step by mutableStateOf<String?>(null)
    var error by mutableStateOf<String?>(null)
    var built by mutableStateOf<File?>(null)
    /** The copy is built but "Install unknown apps" was off: install it when you come back. */
    var installOnReturn = false
}

@Composable
fun AppClonerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = OneUi.colors
    val s = ClonerState
    // Bumped when you come back (from Settings, the installer or the copy), to re-check what's installed.
    var resumed by remember { mutableIntStateOf(0) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                resumed++
                val apk = s.built
                if (s.installOnReturn && apk != null && context.packageManager.canRequestPackageInstalls()) {
                    s.installOnReturn = false
                    AppCloner.install(context, apk)
                }
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val pick = rememberLauncherForActivityResult(com.tools.app.ui.FilesPick()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        s.step = t(R.string.audio_opening); s.error = null; s.built = null
        scope.launch {
            runCatching { AppCloner.load(context, uri) }
                .onSuccess { src ->
                    s.src = src
                    s.label = listOf(src.label, src.version).filter { it.isNotBlank() }.distinct().joinToString(" ")
                    s.pkg = AppCloner.suggestPackage(context, src.pkg)
                }
                .onFailure { s.error = it.message }
            s.step = null
        }
    }
    val choose = { pick.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream")) }
    val busy = s.step != null

    ToolPage(
        t(R.string.home_app_cloner), onBack, expandable = false,
        actions = {
            if (s.src != null && !busy) ToolbarIcon(OneUiIcons.Add, t(R.string.clone_choose_another), choose)
            com.tools.app.ui.TipsMenu(listOf(
                com.tools.app.ui.Tip(t(R.string.home_app_cloner), t(R.string.clone_empty_summary)),
                com.tools.app.ui.Tip(t(R.string.clone_tip_split_title), t(R.string.clone_tip_split)),
            ))
        },
    ) {
        val src = s.src
        if (src == null) {
            EmptyState(
                Icons.Rounded.ContentCopy, IconColors.Purple, t(R.string.clone_empty_title),
                s.error ?: t(R.string.clone_empty_summary), s.step ?: t(R.string.clone_choose_apk), { if (!busy) choose() },
            )
            return@ToolPage
        }

        @Suppress("UNUSED_EXPRESSION") resumed // re-read below after coming back
        val pkg = s.pkg.trim()
        val installed = AppCloner.isInstalled(context, pkg)
        val pkgProblem = when {
            !AppCloner.validPackage(pkg) -> t(R.string.clone_package_invalid)
            pkg == src.pkg -> t(R.string.clone_package_same)
            else -> null
        }
        val blocked = src.unsupported

        val scroll = rememberScrollState()
        Column(Modifier.weight(1f).fillMaxWidth().fadingEdges(scroll).verticalScroll(scroll)) {
            // The app being copied.
            Column(Modifier.padding(horizontal = CardMargin, vertical = 6.dp).fillMaxWidth().clip(OneUi.CardShape).background(c.card).cardRim(OneUi.CardShape).padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    src.icon?.let {
                        Image(it.asImageBitmap(), null, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)))
                        Spacer(Modifier.width(14.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(src.label, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOf(src.version, src.pkg).filter { it.isNotBlank() }.joinToString(" · "),
                            fontSize = 13.sp, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (blocked) Text(
                    t(R.string.clone_unsupported_abi, src.abis.joinToString(", ")),
                    fontSize = 14.sp, color = c.error, lineHeight = 19.sp, modifier = Modifier.padding(top = 12.dp),
                )
            }

            // The copy's name and package name.
            Text(t(R.string.clone_the_copy), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary,
                modifier = Modifier.padding(start = 28.dp, top = 14.dp, bottom = 6.dp))
            Column(Modifier.padding(horizontal = CardMargin).fillMaxWidth().clip(OneUi.CardShape).background(c.card).cardRim(OneUi.CardShape).padding(18.dp)) {
                FieldLabel(t(R.string.clone_app_name))
                OneUiField(s.label, { s.label = it; s.built = null }, src.label)
                androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 16.dp), thickness = 1.dp, color = c.divider)
                FieldLabel(t(R.string.clone_package_name))
                OneUiField(s.pkg, { s.pkg = it.replace(" ", ""); s.built = null }, "${src.pkg}.clone", error = pkgProblem != null)
                val note = pkgProblem ?: if (installed) t(R.string.clone_package_installed) else null
                if (note != null) Text(note, fontSize = 13.sp, lineHeight = 18.sp,
                    color = if (pkgProblem != null) c.error else c.textSecondary, modifier = Modifier.padding(top = 8.dp))
            }

            Text(
                t(R.string.clone_how_it_works) + if (src.raisesTarget) "\n\n" + t(R.string.clone_raises_target) else "",
                fontSize = 13.sp, lineHeight = 18.sp, color = c.textSecondary,
                modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 12.dp, bottom = 12.dp),
            )
        }

        // The action, with its progress and result on it (no covering popup).
        Column(Modifier.imePadding().padding(horizontal = 24.dp, vertical = 10.dp)) {
            s.error?.let { Text(it, fontSize = 14.sp, color = c.error, lineHeight = 19.sp, modifier = Modifier.padding(bottom = 10.dp)) }
            val built = s.built
            if (built != null && s.step == null) Text(
                t(R.string.clone_saved, built.name), fontSize = 13.sp, color = c.textSecondary, lineHeight = 18.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 10.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (installed && pkgProblem == null && !busy) PillButton(
                    t(R.string.clone_open), tonal = true, modifier = Modifier.weight(1f),
                    onClick = { AppCloner.launch(context, pkg) },
                )
                PillButton(
                    s.step ?: if (installed) t(R.string.clone_reinstall) else t(R.string.clone_clone_and_install),
                    enabled = !busy && !blocked && pkgProblem == null && s.label.isNotBlank(),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        s.error = null
                        val existing = s.built
                        if (existing != null && existing.exists()) {
                            if (!AppCloner.install(context, existing)) s.installOnReturn = true
                            return@PillButton
                        }
                        s.step = t(R.string.clone_renaming)
                        scope.launch {
                            runCatching { AppCloner.clone(context, src, pkg, s.label) { step -> s.step = step } }
                                .onSuccess { apk ->
                                    s.built = apk
                                    if (!AppCloner.install(context, apk)) s.installOnReturn = true
                                }
                                .onFailure { e ->
                                    // The innermost cause says what actually went wrong.
                                    val root = generateSequence(e) { it.cause }.last()
                                    s.error = t(R.string.clone_failed, root.message ?: root.javaClass.simpleName)
                                }
                            s.step = null
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String) =
    Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = OneUi.colors.text, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
