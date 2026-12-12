package com.tools.app.clone

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import com.reandroid.apk.ApkModule
import com.reandroid.arsc.chunk.xml.ResXmlAttribute
import com.reandroid.arsc.chunk.xml.ResXmlElement
import com.tools.app.R
import com.tools.app.Storage
import com.tools.app.apk.ApkTools
import com.tools.app.ui.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile

/**
 * App cloner: gives an APK a new package name (and app name) so it installs beside the app it came from, with its own
 * data. The code and resources are left as they are; only the manifest changes, then it's re-signed with Good
 * Utilities' key (the same one APK extractor uses).
 */
object AppCloner {
    class Source(
        val file: File,
        val label: String,
        val pkg: String,
        val version: String,
        val icon: Bitmap?,
        /** Native code folders inside (empty = no native code). */
        val abis: List<String>,
        val targetSdk: Int,
    ) {
        /** Native code this device can't run (e.g. 32-bit only on a 64-bit-only phone). */
        val unsupported get() = abis.isNotEmpty() && abis.none { it in Build.SUPPORTED_ABIS }
        /** Android 14+ refuses apps built for Android 5.1 or older; the copy gets raised to Android 6. */
        val raisesTarget get() = Build.VERSION.SDK_INT >= 34 && targetSdk in 1..22
    }

    // android: attribute IDs (framework resource IDs, stable across versions).
    private const val ID_LABEL = 0x01010001
    private const val ID_NAME = 0x01010003
    private const val ID_MANAGE_SPACE = 0x01010004
    private const val ID_SHARED_USER = 0x0101000b
    private const val ID_AUTHORITIES = 0x01010018
    private const val ID_TARGET_ACTIVITY = 0x01010202
    private const val ID_BACKUP_AGENT = 0x0101027f

    private val CLASS_TAGS = setOf("application", "activity", "activity-alias", "service", "receiver", "provider", "instrumentation")

    private fun work(context: Context) = File(context.cacheDir, "clone").apply { mkdirs() }

    /** Copies the picked APK in and reads its name, icon, version and native code. */
    suspend fun load(context: Context, uri: Uri): Source = withContext(Dispatchers.IO) {
        val dir = work(context).apply { listFiles()?.forEach { it.delete() } }
        val file = File(dir, "source.apk")
        val input = context.contentResolver.openInputStream(uri) ?: error(t(R.string.audio_couldn_t_open_that_file))
        input.use { i -> file.outputStream().use { i.copyTo(it) } }
        val abis = runCatching {
            ZipFile(file).use { z ->
                if (z.getEntry("AndroidManifest.xml") == null) error("bundle")
                z.entries().asSequence().map { it.name }.filter { it.startsWith("lib/") && it.count { c -> c == '/' } >= 2 }
                    .map { it.split('/')[1] }.distinct().toList()
            }
        }.getOrElse { file.delete(); error(t(R.string.clone_not_an_apk)) }
        val pm = context.packageManager
        val info = pm.getPackageArchiveInfo(file.path, 0) ?: run { file.delete(); error(t(R.string.clone_not_an_apk)) }
        val app = info.applicationInfo!!.apply { sourceDir = file.path; publicSourceDir = file.path }
        Source(
            file = file,
            label = app.loadLabel(pm).toString(),
            pkg = info.packageName,
            version = info.versionName.orEmpty(),
            icon = runCatching { app.loadIcon(pm).toBitmap(144, 144) }.getOrNull(),
            abis = abis,
            targetSdk = app.targetSdkVersion,
        )
    }

    fun isInstalled(context: Context, pkg: String) =
        runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess

    /** "com.example.app.clone", or .clone2, .clone3… when that's taken. */
    fun suggestPackage(context: Context, pkg: String): String {
        var n = 1
        while (true) {
            val name = "$pkg.clone" + if (n == 1) "" else n
            if (!isInstalled(context, name)) return name
            n++
        }
    }

    private val PACKAGE = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")
    fun validPackage(name: String) = PACKAGE.matches(name)

    /** Builds the renamed, signed copy and returns it (also saved to Good Utilities/APKs when allowed). */
    suspend fun clone(context: Context, src: Source, newPkg: String, newLabel: String, onStep: (String) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = work(context)
            val unsigned = File(dir, "clone-unsigned.apk")
            onStep(t(R.string.clone_renaming))
            val module = ApkModule.loadApkFile(src.file)
            try {
                val manifest = module.androidManifest ?: error(t(R.string.clone_not_an_apk))
                rename(manifest.manifestElement ?: error(t(R.string.clone_not_an_apk)), src.pkg, newPkg, newLabel.trim())
                if (src.raisesTarget) manifest.setTargetSdkVersion(23)
                manifest.setPackageName(newPkg)
                ApkTools.sanitizeManifest(module)
                manifest.refresh()
                module.refreshManifest()
                module.setExtractNativeLibs(manifest.isExtractNativeLibs)
                module.writeApk(unsigned)
            } finally { module.close() }

            onStep(t(R.string.apk_signing))
            val signed = File(dir, "clone.apk")
            ApkTools.sign(unsigned, signed)
            unsigned.delete()

            // A copy to keep (and to reinstall later), next to APK extractor's.
            if (Storage.hasAccess()) runCatching {
                onStep(t(R.string.video_saving))
                val name = Storage.saveFile(context, Storage.Folder.APKs, null, "${newLabel.trim()} ($newPkg).apk", signed)
                return@withContext File(Storage.dir(Storage.Folder.APKs), name)
            }
            signed
        }

    private fun ResXmlElement.attr(id: Int): ResXmlAttribute? = searchAttributeByResourceId(id)

    @Suppress("UNCHECKED_CAST")
    private fun ResXmlElement.all(): List<ResXmlElement> = (recursiveElements() as Iterator<ResXmlElement>).asSequence().toList()

    private fun rename(root: ResXmlElement, old: String, new: String, label: String) {
        val elements = listOf(root) + root.all()
        // 1. Class names written relative to the package (".MainActivity") would follow it to the new name,
        //    where the classes aren't: write them out in full first.
        for (e in elements) if (e.name in CLASS_TAGS) {
            for (id in listOf(ID_NAME, ID_TARGET_ACTIVITY, ID_BACKUP_AGENT, ID_MANAGE_SPACE)) {
                if (e.name == "provider" && id != ID_NAME) continue
                val a = e.attr(id) ?: continue
                val v = a.valueAsString ?: continue
                if (v.startsWith(".")) a.setValueAsString(old + v)
                else if (v.isNotEmpty() && '.' !in v) a.setValueAsString("$old.$v")
            }
        }
        // 2. Names that must be unique on the phone: the app's own permissions, and content provider authorities.
        fun moved(name: String) = if (name.startsWith("$old.") || name == old) new + name.removePrefix(old) else "$new.$name"
        val permissions = elements.filter { it.name == "permission" || it.name == "permission-tree" || it.name == "permission-group" }
            .mapNotNull { it.attr(ID_NAME)?.valueAsString }.associateWith(::moved)
        if (permissions.isNotEmpty()) for (e in elements) {
            for (i in 0 until e.attributeCount) {
                val a = e.getAttributeAt(i)
                val v = a.valueAsString ?: continue
                permissions[v]?.let { a.setValueAsString(it) }
            }
        }
        for (e in elements) if (e.name == "provider") {
            val a = e.attr(ID_AUTHORITIES) ?: continue
            val v = a.valueAsString ?: continue
            a.setValueAsString(v.split(';').filter { it.isNotBlank() }.joinToString(";") { moved(it.trim()) })
        }
        // 3. A shared user ID would tie the copy to the original's data.
        root.removeAttributesWithId(ID_SHARED_USER)
        // 4. The new name, on the app and on its launcher entries (which often carry their own label).
        if (label.isNotEmpty()) for (e in elements) {
            val launcher = (e.name == "activity" || e.name == "activity-alias") && e.all().any { c ->
                c.name == "category" && c.attr(ID_NAME)?.valueAsString == "android.intent.category.LAUNCHER"
            }
            if (e.name == "application") (e.attr(ID_LABEL) ?: e.getOrCreateAndroidAttribute("label", ID_LABEL)).setValueAsString(label)
            else if (launcher) e.attr(ID_LABEL)?.setValueAsString(label)
        }
    }

    /** Opens Android's installer for [apk], or the "Install unknown apps" switch first if it's off. */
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

    fun launch(context: Context, pkg: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }
}
