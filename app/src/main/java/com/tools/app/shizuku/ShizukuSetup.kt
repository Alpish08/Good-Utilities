package com.tools.app.shizuku

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.IBinder
import android.widget.Toast
import com.tools.app.R
import com.tools.app.battery.BatteryHealth
import com.tools.app.ui.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import rikka.shizuku.Shizuku
import kotlin.coroutines.resume

/**
 * Shizuku, used only on request and never in the background: the one-time setup (Home's "Set up with Shizuku" card)
 * and Battery info's "Update battery health". Each run starts Shizuku's user service, runs its commands and stops it.
 */
object ShizukuSetup {
    private const val SHIZUKU = "moe.shizuku.privileged.api"
    private const val REQUEST = 4711

    /** Done once the app holds WRITE_SECURE_SETTINGS (the card on Home shows until then). */
    fun isDone(c: Context) = c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /**
     * The installed Shizuku's package. Forks (thedjchi's, stealth mode's renamed package…) use another name, but every
     * one declares Shizuku's API permission, so the permission's owner is the Shizuku to open. Null if there's none.
     */
    private fun shizukuPackage(c: Context): String? =
        runCatching { c.packageManager.getPermissionInfo(rikka.shizuku.ShizukuProvider.PERMISSION, 0).packageName }.getOrNull()
            ?: SHIZUKU.takeIf { runCatching { c.packageManager.getPackageInfo(it, 0) }.isSuccess }

    /** The one-time setup: grant the adb-only permissions, and read battery health while it's there. */
    suspend fun setUp(c: Context) {
        val ok = withShell(c) { shell ->
            val grant = shell.run(ShizukuShell.GRANT_SECURE_SETTINGS)
            if (android.os.Build.VERSION.SDK_INT >= 33) shell.run(ShizukuShell.ALLOW_RESTRICTED_SETTINGS)
            saveBattery(c, shell.run(ShizukuShell.BATTERY_REPORT))
            grant
        } ?: return
        if (isDone(c)) toast(c, t(R.string.shizuku_done)) else toast(c, t(R.string.shizuku_failed, ok.trim().take(120)))
    }

    /** Battery info › Update battery health. */
    suspend fun updateBattery(c: Context) {
        val report = withShell(c) { it.run(ShizukuShell.BATTERY_REPORT) } ?: return
        val asoc = saveBattery(c, report)
        toast(c, if (asoc != null) t(R.string.battery_health_updated, asoc) else t(R.string.battery_no_samsung_health))
    }

    /** Parses `dumpsys battery` like sync-battery.sh did and stores Samsung's figures. Returns the health %, if any. */
    private fun saveBattery(c: Context, report: String): Int? {
        fun v(key: String) = Regex("""$key:\s*\[?\s*(\d+)""").find(report)?.groupValues?.get(1)
        val asoc = v("mSavedBatteryAsoc")?.toIntOrNull()?.takeIf { it in 1..100 } ?: return null
        BatteryHealth.saveSamsung(c, asoc, v("mSavedBatteryUsage")?.toIntOrNull(), v("battery FirstUseDate"), v("LLB MAN"))
        return asoc
    }

    /**
     * Gets Shizuku ready (installed → running → allowed), runs [block] with its shell and always stops the service
     * afterwards. Returns null (after telling you why) if Shizuku isn't ready.
     */
    private suspend fun <T> withShell(c: Context, block: suspend (IShizukuShell) -> T): T? {
        val pkg = shizukuPackage(c)
        if (pkg == null) {
            toast(c, t(R.string.shizuku_not_installed))
            runCatching {
                c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$SHIZUKU")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            return null
        }
        if (!Shizuku.pingBinder()) {
            toast(c, t(R.string.shizuku_not_running))
            c.packageManager.getLaunchIntentForPackage(pkg)?.let { runCatching { c.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
            return null
        }
        if (Shizuku.isPreV11()) { toast(c, t(R.string.shizuku_too_old)); return null }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED && !askPermission()) {
            toast(c, t(R.string.shizuku_denied)); return null
        }
        val args = Shizuku.UserServiceArgs(ComponentName(c.packageName, ShizukuShell::class.java.name))
            .daemon(false).processNameSuffix("shizuku").debuggable(false)
            .version(c.packageManager.getPackageInfo(c.packageName, 0).longVersionCode.toInt())
        var conn: ServiceConnection? = null
        return try {
            val shell = withTimeout(15_000) {
                suspendCancellableCoroutine<IShizukuShell> { cont ->
                    conn = object : ServiceConnection {
                        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                            if (binder != null && binder.pingBinder() && cont.isActive) cont.resume(IShizukuShell.Stub.asInterface(binder))
                        }
                        override fun onServiceDisconnected(name: ComponentName?) {}
                    }
                    Shizuku.bindUserService(args, conn!!)
                }
            }
            withContext(Dispatchers.IO) { block(shell) }
        } catch (e: Exception) {
            toast(c, t(R.string.shizuku_failed, e.message ?: e.javaClass.simpleName)); null
        } finally {
            // remove = true: the service process ends now; nothing of Shizuku's keeps running for Good Utilities.
            conn?.let { runCatching { Shizuku.unbindUserService(args, it, true) } }
        }
    }

    private suspend fun askPermission(): Boolean = suspendCancellableCoroutine { cont ->
        val listener = object : Shizuku.OnRequestPermissionResultListener {
            override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                if (requestCode != REQUEST) return
                Shizuku.removeRequestPermissionResultListener(this)
                if (cont.isActive) cont.resume(grantResult == PackageManager.PERMISSION_GRANTED)
            }
        }
        Shizuku.addRequestPermissionResultListener(listener)
        cont.invokeOnCancellation { Shizuku.removeRequestPermissionResultListener(listener) }
        Shizuku.requestPermission(REQUEST)
    }

    private suspend fun toast(c: Context, s: String) = withContext(Dispatchers.Main) { Toast.makeText(c, s, Toast.LENGTH_LONG).show() }
}
