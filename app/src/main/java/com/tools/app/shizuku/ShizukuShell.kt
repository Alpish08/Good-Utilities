package com.tools.app.shizuku

import kotlin.system.exitProcess

/**
 * Shizuku's user service: a separate process that Shizuku starts with adb's (shell) rights while Good Utilities is
 * bound to it, and that ends as soon as the app unbinds (it is never a daemon). It can only run the commands below.
 */
class ShizukuShell : IShizukuShell.Stub() {
    override fun destroy() { exitProcess(0) }

    override fun run(command: Int): String {
        val line = COMMANDS[command] ?: return "unknown command"
        val p = ProcessBuilder("sh", "-c", line).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        val code = p.waitFor()
        return if (code == 0) out else "exit $code: $out"
    }

    companion object {
        const val GRANT_SECURE_SETTINGS = 1
        const val ALLOW_RESTRICTED_SETTINGS = 2
        const val BATTERY_REPORT = 3

        private const val PKG = com.tools.app.BuildConfig.APPLICATION_ID
        private val COMMANDS = mapOf(
            // Charge limit and Private DNS write Samsung's / Android's protected settings.
            GRANT_SECURE_SETTINGS to "pm grant $PKG android.permission.WRITE_SECURE_SETTINGS",
            // Android 13+: lets App lock's accessibility service be switched on for an app installed from a file.
            ALLOW_RESTRICTED_SETTINGS to "appops set $PKG ACCESS_RESTRICTED_SETTINGS allow",
            // Samsung's battery health and lifetime cycles (read only).
            BATTERY_REPORT to "dumpsys battery",
        )
    }
}
