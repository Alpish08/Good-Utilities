package com.tools.app.home

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tools.app.R
import com.tools.app.Storage
import com.tools.app.idcards.IdStore
import com.tools.app.ui.theme.OneUi
import com.tools.app.ui.OneUiDialog
import com.tools.app.ui.OneUiSwitch
import com.tools.app.ui.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * About › Details › Backup: settings, pins, counters, App lock, Card balance and (only if you ask, after your
 * fingerprint) Virtual cards, in one file locked with a password you choose. The key is made from that password
 * (PBKDF2, 310 000 rounds) and stored nowhere, so without the password the file is unreadable, to anyone and to us.
 * Logins (Briefs' mail account, YouTube cookies) never go in: you sign in again after a restore.
 */
object Backup {
    /** The app's own settings files. Not "briefs_account" (a mail password). */
    private val PREFS = listOf(
        "applock", "autobypass", "briefs", "briefs_reading", "chargelimit", "colors", "counters", "home", "iconmaker",
        "japanese", "music", "print", "reader", "samsung_battery", "scan", "settings", "tabs_widget", "texteditor", "ui", "video",
    )
    /** App lock's list and PIN (as stored: salted hash), Card balance. */
    private val FILES = listOf("applock.conf", "applock_pin", "applock_scramble", "cards.json")

    private val MAGIC = "GUBACKUP".toByteArray()
    private const val ROUNDS = 310_000

    class WrongPassword : Exception()

    /** Writes the backup to Good Utilities/Backup and returns its name. */
    fun export(c: Context, password: String, withCards: Boolean): String {
        val o = JSONObject().put("v", 1).put("made", System.currentTimeMillis())
        val prefs = JSONObject()
        PREFS.forEach { name ->
            val all = c.getSharedPreferences(name, Context.MODE_PRIVATE).all
            if (all.isEmpty()) return@forEach
            val p = JSONObject()
            all.forEach { (k, v) ->
                p.put(k, when (v) {
                    is String -> JSONArray().put("s").put(v)
                    is Int -> JSONArray().put("i").put(v)
                    is Long -> JSONArray().put("l").put(v)
                    is Float -> JSONArray().put("f").put(v.toDouble())
                    is Boolean -> JSONArray().put("b").put(v)
                    is Set<*> -> JSONArray().put("set").put(JSONArray(v.map { it.toString() }))
                    else -> return@forEach
                })
            }
            prefs.put(name, p)
        }
        o.put("prefs", prefs)
        val files = JSONObject()
        FILES.forEach { name -> File(c.filesDir, name).takeIf { it.isFile }?.let { files.put(name, b64(it.readBytes())) } }
        o.put("files", files)
        if (withCards) {
            IdStore.load(c)
            o.put("cards", JSONArray().apply {
                IdStore.cards.value.forEach { card ->
                    val front = IdStore.bytes(c, card.id, false) ?: return@forEach
                    put(JSONObject().put("t", card.title).put("a", card.added).put("z", card.blur).put("f", b64(front))
                        .apply { if (card.hasBack) IdStore.bytes(c, card.id, true)?.let { put("b", b64(it)) } })
                }
            })
        }
        val sealed = seal(o.toString().toByteArray(), password)
        val day = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        return Storage.save(c, Storage.Folder.Backup, null, "Good_Utilities_$day.backup") { it.write(sealed) }
    }

    /** Reads a backup; throws [WrongPassword] for a wrong password or a file that isn't one. Returns the cards it added. */
    fun restore(c: Context, uri: Uri, password: String): Int {
        val raw = c.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw WrongPassword()
        val o = JSONObject(String(open(raw, password)))
        val prefs = o.optJSONObject("prefs") ?: JSONObject()
        PREFS.forEach { name ->
            val p = prefs.optJSONObject(name) ?: return@forEach
            val e = c.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
            p.keys().forEach { k ->
                val a = p.getJSONArray(k)
                when (a.getString(0)) {
                    "s" -> e.putString(k, a.getString(1))
                    "i" -> e.putInt(k, a.getInt(1))
                    "l" -> e.putLong(k, a.getLong(1))
                    "f" -> e.putFloat(k, a.getDouble(1).toFloat())
                    "b" -> e.putBoolean(k, a.getBoolean(1))
                    "set" -> e.putStringSet(k, a.getJSONArray(1).let { s -> (0 until s.length()).map { s.getString(it) }.toSet() })
                }
            }
            e.commit()
        }
        val files = o.optJSONObject("files") ?: JSONObject()
        FILES.forEach { name -> if (files.has(name)) File(c.filesDir, name).writeBytes(unb64(files.getString(name))) }
        var added = 0
        o.optJSONArray("cards")?.let { a ->
            IdStore.load(c)
            for (i in 0 until a.length()) {
                val card = a.getJSONObject(i)
                val added0 = card.getLong("a")
                if (IdStore.cards.value.any { it.added == added0 && it.title == card.getString("t") }) continue
                IdStore.restore(c, card.getString("t"), added0, unb64(card.getString("f")), card.optString("b").ifEmpty { null }?.let(::unb64), card.optBoolean("z"))
                added++
            }
        }
        return added
    }

    /** Starts Good Utilities again, so every tool reads the restored settings. */
    fun restart(c: Context) {
        val launch = c.packageManager.getLaunchIntentForPackage(c.packageName) ?: return
        c.startActivity(android.content.Intent.makeRestartActivityTask(launch.component))
        Runtime.getRuntime().exit(0)
    }

    // File: "GUBACKUP" · rounds (4) · salt (16) · iv (12) · AES-256-GCM of the JSON.
    private fun seal(plain: ByteArray, password: String): ByteArray {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key(password, salt, ROUNDS)) }
        return MAGIC + ByteBuffer.allocate(4).putInt(ROUNDS).array() + salt + cipher.iv + cipher.doFinal(plain)
    }

    private fun open(sealed: ByteArray, password: String): ByteArray {
        val head = MAGIC.size
        if (sealed.size < head + 4 + 16 + 12 + 16 || !sealed.copyOfRange(0, head).contentEquals(MAGIC)) throw WrongPassword()
        val rounds = ByteBuffer.wrap(sealed, head, 4).int
        if (rounds !in 10_000..10_000_000) throw WrongPassword()
        val salt = sealed.copyOfRange(head + 4, head + 20)
        return runCatching {
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, key(password, salt, rounds), GCMParameterSpec(128, sealed, head + 20, 12))
            }.doFinal(sealed, head + 32, sealed.size - head - 32)
        }.getOrElse { throw WrongPassword() }
    }

    private fun key(password: String, salt: ByteArray, rounds: Int) = SecretKeySpec(
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(password.toCharArray(), salt, rounds, 256)).encoded,
        "AES",
    )

    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)
    private fun unb64(s: String) = Base64.decode(s, Base64.NO_WRAP)
}

/** Back up: a password (twice) and whether to include Virtual cards (your fingerprint first). */
@Composable
fun BackupDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = OneUi.colors
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var cards by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val toast = { s: String -> Toast.makeText(context, s, Toast.LENGTH_SHORT).show() }
    OneUiDialog(
        t(R.string.backup_export), onDismiss = { if (!busy) onDismiss() }, dismissible = !busy,
        buttons = listOf(
            t(R.string.ui_cancel) to { if (!busy) onDismiss() },
            (if (busy) t(R.string.backup_working) else t(R.string.backup_export)) to {
                when {
                    busy -> Unit
                    password.length < 6 -> toast(t(R.string.backup_too_short))
                    password != again -> toast(t(R.string.backup_mismatch))
                    else -> {
                        busy = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { runCatching { Backup.export(context, password, cards) } }
                            busy = false
                            result.onSuccess { toast(t(R.string.video_saved_to, Storage.label(Storage.Folder.Backup))); onDismiss() }
                                .onFailure { toast(if (!Storage.hasAccess()) Storage.NoAccess().message ?: "" else t(R.string.backup_failed)) }
                        }
                    }
                }
            },
        ),
    ) {
        Text(t(R.string.backup_export_note), fontSize = 14.sp, color = c.textSecondary, modifier = Modifier.padding(bottom = 12.dp))
        com.tools.app.pdf.DialogField(password, { password = it }, t(R.string.backup_password), password = true)
        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 8.dp))
        com.tools.app.pdf.DialogField(again, { again = it }, t(R.string.backup_password_again), password = true, autoFocus = false)
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(12.dp)).clickable {
                if (cards) cards = false
                else (context as? androidx.fragment.app.FragmentActivity)?.let {
                    com.tools.app.applock.confirmIdentity(it, t(R.string.backup_include_cards)) { cards = true }
                }
            }.padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(t(R.string.backup_include_cards), fontSize = 16.sp, color = c.text, modifier = Modifier.weight(1f))
            OneUiSwitch(cards)
        }
    }
}

/** Restore: the backup's password, then everything is replaced and Good Utilities starts again. */
@Composable
fun RestoreDialog(uri: Uri, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = OneUi.colors
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    OneUiDialog(
        t(R.string.backup_restore), onDismiss = { if (!busy) onDismiss() }, dismissible = !busy,
        buttons = listOf(
            t(R.string.ui_cancel) to { if (!busy) onDismiss() },
            (if (busy) t(R.string.backup_working) else t(R.string.backup_restore)) to {
                if (!busy && password.isNotEmpty()) {
                    busy = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { runCatching { Backup.restore(context, uri, password) } }
                        busy = false
                        result.onSuccess {
                            Toast.makeText(context, t(R.string.backup_restored), Toast.LENGTH_SHORT).show()
                            Backup.restart(context)
                        }.onFailure {
                            Toast.makeText(context, t(if (it is Backup.WrongPassword) R.string.backup_wrong else R.string.backup_failed), Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
        ),
    ) {
        Text(t(R.string.backup_restore_note), fontSize = 14.sp, color = c.textSecondary, modifier = Modifier.padding(bottom = 12.dp))
        com.tools.app.pdf.DialogField(password, { password = it }, t(R.string.backup_password), password = true)
    }
}
