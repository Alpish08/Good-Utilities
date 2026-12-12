package com.tools.app.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tools.app.R
import com.tools.app.ui.CardDivider
import com.tools.app.ui.PillButton
import com.tools.app.ui.card
import com.tools.app.ui.t
import com.tools.app.ui.theme.OneUi
import kotlinx.coroutines.delay

/**
 * The move to a new package name (6.0). The old app (com.tools.app, last update 5.1) shows "Good Utilities has moved"
 * on Home for good: Export, get the new app, uninstall this one. The new app, while the old one is still installed,
 * offers to Restore that backup and uninstall the old one (or the card's ✕ hides it).
 */
object Move {
    const val OLD = "com.tools.app"
    const val NEW = "dev.alpish08.goodutilities"
    const val RELEASES = "https://github.com/Alpish08/Good-Utilities/releases/latest"

    fun isOld(c: Context) = c.packageName == OLD
    fun installed(c: Context, pkg: String) = runCatching { c.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)
    fun uninstall(c: Context, pkg: String) = runCatching { c.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg"))) }

    // Not one of Backup's files, so a restore doesn't bring the old app's answer back.
    private fun prefs(c: Context) = c.getSharedPreferences("move", Context.MODE_PRIVATE)
    fun dismissed(c: Context) = prefs(c).getBoolean("dismissed", false)
    fun dismiss(c: Context) = prefs(c).edit().putBoolean("dismissed", true).apply()
}

class MoveState {
    /** The other app (new one in the old app, old one in the new app) is installed. */
    var otherInstalled by mutableStateOf(false)
    var dismissed by mutableStateOf(false)
    var exporting by mutableStateOf(false)
    var restoring by mutableStateOf<Uri?>(null)
}

@Composable
fun rememberMoveState(context: Context): MoveState {
    val s = remember { MoveState().apply { dismissed = Move.dismissed(context) } }
    // Install and uninstall happen in other apps: look again every couple of seconds while Home is up.
    LaunchedEffect(Unit) {
        while (true) {
            s.otherInstalled = Move.installed(context, if (Move.isOld(context)) Move.NEW else Move.OLD)
            delay(1500)
        }
    }
    return s
}

fun LazyListScope.moveCard(s: MoveState, context: Context, pickBackup: () -> Unit) {
    val old = Move.isOld(context)
    if (!old && (!s.otherInstalled || s.dismissed)) return
    card(key = "move") {
        val c = OneUi.colors
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = if (old) 18.dp else 6.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                t(if (old) R.string.move_title else R.string.move_new_title),
                fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.text, modifier = Modifier.weight(1f),
            )
            if (!old) com.tools.app.ui.RemoveButton(t(R.string.move_hide)) { Move.dismiss(context); s.dismissed = true }
        }
        Text(
            t(if (old) R.string.move_body else R.string.move_new_body), fontSize = 14.sp, color = c.textSecondary,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 8.dp),
        )
        val steps: List<Triple<String, String, (() -> Unit)?>> = if (old) listOf(
            Triple(t(R.string.move_step_export), t(R.string.backup_export), { s.exporting = true }),
            if (s.otherInstalled) Triple(t(R.string.move_step_get), t(R.string.move_open), {
                context.packageManager.getLaunchIntentForPackage(Move.NEW)?.let { context.startActivity(it) }; Unit
            })
            else Triple(t(R.string.move_step_get), t(R.string.move_get), {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Move.RELEASES))) }; Unit
            }),
            Triple(t(R.string.move_step_remove), t(R.string.move_uninstall), if (s.otherInstalled) ({ Move.uninstall(context, Move.OLD); Unit }) else null),
        ) else listOf(
            Triple(t(R.string.move_step_restore), t(R.string.backup_restore), pickBackup),
            Triple(t(R.string.move_step_remove_old), t(R.string.move_uninstall), { Move.uninstall(context, Move.OLD); Unit }),
        )
        Column {
            steps.forEachIndexed { i, (label, button, action) ->
                CardDivider()
                Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}.  $label", fontSize = 16.sp, color = if (action == null) c.textSecondary else c.text, modifier = Modifier.weight(1f).padding(end = 10.dp))
                    PillButton(button, onClick = { action?.invoke() }, enabled = action != null, tonal = true, height = 36.dp)
                }
            }
        }
    }
}

/** The popups the move card opens. */
@Composable
fun MoveDialogs(s: MoveState) {
    if (s.exporting) BackupDialog(onDismiss = { s.exporting = false })
    s.restoring?.let { RestoreDialog(it, onDismiss = { s.restoring = null }) }
}
