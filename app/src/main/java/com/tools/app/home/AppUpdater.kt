package com.tools.app.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** What GitHub says about the newest release, once it is newer than the installed build. */
data class AppRelease(
    /** "7.1.0": the release's tag without its leading v. */
    val version: String,
    /** The release page: "What's new" reads it, and phones that won't install an APK get sent to it. */
    val pageUrl: String,
    /** The release notes as written on GitHub. */
    val notes: String,
    /** The attached Good_Utilities.apk, or null when that release has none. */
    val apkUrl: String?,
    /** Its size in bytes, 0 when GitHub doesn't say. */
    val apkBytes: Long,
)

/** About's update row: one of these at a time. */
sealed interface UpdateState {
    /** The -Pbridge build, or a package this check doesn't belong to: nothing to show. */
    data object Hidden : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: AppRelease) : UpdateState
    data class Downloading(val release: AppRelease, val done: Long, val total: Long) : UpdateState
    /** [release] is set when the check worked and the download failed, so "Try again" can retry the download. */
    data class Failed(val release: AppRelease?) : UpdateState
}

/**
 * About's update check: GitHub's newest release compared with the installed version, and, only when the user asks,
 * that release's APK downloaded and handed to Android's installer.
 *
 * It follows the rest of the app's network work: HttpURLConnection with timeouts, off the main thread, and nothing
 * runs outside the About page. No dependency, no polling, no background service, no telemetry.
 */
object AppUpdater {

    private const val OWNER = "Alpish08"
    private const val REPO = "Good-Utilities"
    private const val APK_NAME = "Good_Utilities.apk"
    private const val LATEST = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"
    private const val TIMEOUT_MS = 10_000

    /**
     * The package this check belongs to. The `-Pbridge` build keeps the old package name (com.tools.app) to walk
     * people over to the new app; the APK it would find is a different package, so it must not offer to install it.
     */
    fun isSupported(context: Context): Boolean = context.packageName == "dev.alpish08.goodutilities"

    fun installedVersion(context: Context): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()

    /** The newest release when it is newer than [installed]; null when this build is already the latest. */
    suspend fun check(installed: String): AppRelease? = withContext(Dispatchers.IO) {
        val json = getJson(LATEST)
        val version = json.optString("tag_name").trim().removePrefix("v").removePrefix("V")
        if (version.isEmpty()) throw IOException("no tag_name")
        if (compareVersions(version, installed) <= 0) return@withContext null
        var apkUrl: String? = null
        var apkBytes = 0L
        val assets = json.optJSONArray("assets")
        for (i in 0 until (assets?.length() ?: 0)) {
            val asset = assets?.optJSONObject(i) ?: continue
            if (asset.optString("name") == APK_NAME) {
                apkUrl = asset.optString("browser_download_url").ifEmpty { null }
                apkBytes = asset.optLong("size")
                break
            }
        }
        AppRelease(
            version = version,
            pageUrl = json.optString("html_url"),
            notes = json.optString("body"),
            apkUrl = apkUrl,
            apkBytes = apkBytes,
        )
    }

    /** Where the APK is kept while it downloads: cacheDir, which file_paths.xml already shares with the installer. */
    fun cacheFile(context: Context): File = File(File(context.cacheDir, "updates"), APK_NAME)

    /** Anything left from an earlier attempt goes before a new one starts. */
    fun cleanCache(context: Context) {
        File(context.cacheDir, "updates").listFiles()?.forEach { it.delete() }
    }

    /**
     * Downloads [release]'s APK into the cache and returns it. Progress is reported as (bytes done, total); total is 0
     * when neither GitHub nor the server says how big the file is. Cancelling the calling coroutine closes the
     * connection, and a short or empty file is deleted rather than handed to the installer.
     */
    suspend fun download(context: Context, release: AppRelease, onProgress: (Long, Long) -> Unit): File =
        withContext(Dispatchers.IO) {
            val url = release.apkUrl ?: throw IOException("release has no $APK_NAME")
            val file = cacheFile(context)
            // A previous attempt already fetched the whole file (the install-permission detour): use it as it is.
            if (release.apkBytes > 0 && file.isFile && file.length() == release.apkBytes) {
                onProgress(file.length(), release.apkBytes)
                return@withContext file
            }
            file.parentFile?.mkdirs()
            file.delete()
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/octet-stream")
                setRequestProperty("User-Agent", "Good-Utilities")
            }
            // Cancelling the job (the Cancel button, or leaving About) unblocks a read that is already waiting.
            val closeOnCancel = kotlin.coroutines.coroutineContext[Job]?.invokeOnCompletion { connection.disconnect() }
            try {
                val code = connection.responseCode
                if (code !in 200..299) throw IOException("HTTP $code")
                val total = connection.contentLengthLong.takeIf { it > 0 } ?: release.apkBytes
                var done = 0L
                connection.inputStream.use { input ->
                    file.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            done += read
                            onProgress(done, total)
                        }
                    }
                }
                if (file.length() == 0L || (total > 0 && file.length() != total)) {
                    file.delete()
                    throw IOException("incomplete download")
                }
                file
            } finally {
                closeOnCancel?.dispose()
                connection.disconnect()
            }
        }

    /**
     * Hands [apk] to Android's installer, or opens the "Install unknown apps" switch first when it is off (the same
     * detour the app cloner takes). Returns false when the user has to allow installing first.
     */
    fun install(context: Context, apk: File): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return false
        }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return true
    }

    private fun getJson(url: String): JSONObject {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Good-Utilities")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Semantic version order, tolerant of what release tags actually look like: "v7.1.0", "7.1", "7.1.0-beta.2",
     * "7.0.2+build". Missing parts count as 0 ("7.1" = "7.1.0"), and a pre-release sorts before its release, with
     * numeric identifiers before alphanumeric ones ("7.1.0-beta.2" < "7.1.0-beta.10" < "7.1.0").
     * Returns <0, 0 or >0 for [a] before, equal to, or after [b].
     */
    fun compareVersions(a: String, b: String): Int {
        val (coreA, preA) = splitVersion(a)
        val (coreB, preB) = splitVersion(b)
        for (i in 0 until maxOf(coreA.size, coreB.size)) {
            val diff = coreA.getOrElse(i) { 0 } - coreB.getOrElse(i) { 0 }
            if (diff != 0) return if (diff > 0) 1 else -1
        }
        if (preA.isEmpty() && preB.isEmpty()) return 0
        if (preA.isEmpty()) return 1   // a release is newer than its own pre-releases
        if (preB.isEmpty()) return -1
        for (i in 0 until minOf(preA.size, preB.size)) {
            val x = preA[i]
            val y = preB[i]
            val nx = x.toIntOrNull()
            val ny = y.toIntOrNull()
            if (nx != null && ny != null) {
                if (nx != ny) return if (nx > ny) 1 else -1
                continue
            }
            if (nx != null) return -1  // numeric identifiers sort before alphanumeric ones
            if (ny != null) return 1
            val compared = x.compareTo(y, ignoreCase = true)
            if (compared != 0) return if (compared > 0) 1 else -1
        }
        return when {
            preA.size == preB.size -> 0
            preA.size > preB.size -> 1
            else -> -1
        }
    }

    private fun splitVersion(version: String): Pair<List<Int>, List<String>> {
        val clean = version.trim().removePrefix("v").removePrefix("V")
        val core = clean.substringBefore('-').substringBefore('+')
        val pre = if (clean.contains('-')) {
            clean.substringAfter('-').substringBefore('+').split('.').filter { it.isNotEmpty() }
        } else {
            emptyList()
        }
        return core.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 } to pre
    }
}
