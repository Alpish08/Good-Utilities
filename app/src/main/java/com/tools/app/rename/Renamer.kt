package com.tools.app.rename

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Batch rename: files picked in My Files keep their folders and extensions; only the part of the name before the
 * extension changes. Renaming needs All files access (files are renamed in place, .lrc and other non-media too).
 */
object Renamer {
    enum class Mode { Add, Number, Replace }

    /** The number placeholder in Number mode. */
    const val MARK = '#'

    val files = mutableStateListOf<File>()
    var mode by mutableStateOf(Mode.Add)
    var before by mutableStateOf("")
    var after by mutableStateOf("")
    var pattern by mutableStateOf("")
    var startText by mutableStateOf("") // empty: start from 1 (the box shows "Start from")
    var zeros by mutableStateOf(false)
    var find by mutableStateOf("")
    var replaceWith by mutableStateOf("")
    var busy by mutableStateOf(false)
    /** The last batch, newest name → old name, for Undo; null once anything changes. */
    var undo by mutableStateOf<List<Pair<File, File>>?>(null)
    var result by mutableStateOf<String?>(null)

    enum class Problem { Empty, BadChar, Clash, Exists }
    data class Row(val file: File, val newName: String, val problem: Problem?) {
        val changed get() = newName != file.name
    }

    private val BAD = Regex("[\\\\/:*?\"<>|]")

    fun start(): Int = startText.toIntOrNull()?.coerceAtLeast(0) ?: 1

    private fun split(name: String): Pair<String, String> {
        val dot = name.lastIndexOf('.')
        return if (dot > 0) name.substring(0, dot) to name.substring(dot) else name to ""
    }

    fun newName(file: File, index: Int): String {
        val (base, ext) = split(file.name)
        val stem = when (mode) {
            Mode.Add -> before + base + after
            Mode.Number -> {
                if (pattern.isBlank()) return file.name
                val last = start() + files.size - 1
                val n = (start() + index).toString().let { if (zeros) it.padStart(maxOf(2, last.toString().length), '0') else it }
                if (MARK in pattern) pattern.replace(MARK.toString(), n) else "${pattern.trimEnd()} $n"
            }
            Mode.Replace -> if (find.isEmpty()) base else base.replace(find, replaceWith, ignoreCase = true)
        }
        return stem.trim() + ext
    }

    /** New names for every file, each with what's wrong with it (if anything). */
    fun preview(): List<Row> {
        val names = files.mapIndexed { i, f -> f to newName(f, i) }
        // Android's shared storage ignores case: "Song.lrc" and "song.lrc" are the same file.
        val counts = names.groupingBy { (f, n) -> (f.parentFile?.path ?: "") + "/" + n.lowercase() }.eachCount()
        val batch = files.map { it.path.lowercase() }.toSet()
        return names.map { (f, n) ->
            val key = (f.parentFile?.path ?: "") + "/" + n.lowercase()
            val problem = when {
                split(n).first.isBlank() -> Problem.Empty
                BAD.containsMatchIn(n) -> Problem.BadChar
                (counts[key] ?: 0) > 1 -> Problem.Clash
                n != f.name && n.lowercase() != f.name.lowercase() && File(f.parentFile, n).exists() &&
                    File(f.parentFile, n).path.lowercase() !in batch -> Problem.Exists
                else -> null
            }
            Row(f, n, problem)
        }
    }

    fun edited() { undo = null; result = null }

    fun add(context: Context, uris: List<Uri>): Int {
        var missed = 0
        for (u in uris) {
            val f = fileFor(context, u)
            if (f == null) { missed++; continue }
            if (files.none { it.path == f.path }) files += f
        }
        files.sortWith(naturalOrder)
        edited()
        return missed
    }

    fun sortByName() { files.sortWith(naturalOrder); edited() }
    fun sortByDate() { files.sortBy { it.lastModified() }; edited() }
    fun reverse() { files.reverse(); edited() }
    fun clear() { files.clear(); edited() }

    /** Renames everything in [rows] that changes; returns how many were renamed. */
    suspend fun rename(context: Context, rows: List<Row>): Int {
        val moves = rows.filter { it.changed && it.problem == null }.map { it.file to File(it.file.parentFile, it.newName) }
        val done = move(context, moves)
        // Keep the list pointing at the renamed files, so you can rename again (or undo).
        val byOld = done.associate { (from, to) -> from.path to to }
        for (i in files.indices) byOld[files[i].path]?.let { files[i] = it }
        undo = done.map { (from, to) -> to to from }.takeIf { it.isNotEmpty() }
        // Clear the text that was just applied, so the list doesn't offer to add it a second time.
        if (done.isNotEmpty()) when (mode) {
            Mode.Add -> { before = ""; after = "" }
            Mode.Replace -> { find = ""; replaceWith = "" }
            Mode.Number -> Unit // numbering again gives the same names: nothing to rename
        }
        return done.size
    }

    suspend fun undo(context: Context): Int {
        val moves = undo ?: return 0
        val done = move(context, moves)
        val byOld = done.associate { (from, to) -> from.path to to }
        for (i in files.indices) byOld[files[i].path]?.let { files[i] = it }
        undo = null
        return done.size
    }

    /**
     * Two steps, through temporary names first, so swaps and chains ("2" → "3" while "3" → "4") never collide.
     * Returns the moves that went through.
     */
    private suspend fun move(context: Context, moves: List<Pair<File, File>>): List<Pair<File, File>> = withContext(Dispatchers.IO) {
        val staged = ArrayList<Triple<File, File, File>>()
        for ((from, to) in moves) {
            val tmp = File(from.parentFile, ".gu-rename-${System.nanoTime()}-${from.name}")
            if (from.renameTo(tmp)) staged += Triple(from, tmp, to)
        }
        val done = ArrayList<Pair<File, File>>()
        for ((from, tmp, to) in staged) {
            if (!to.exists() && tmp.renameTo(to)) done += from to to
            else tmp.renameTo(from) // put it back as it was
        }
        val paths = done.flatMap { listOf(it.first.path, it.second.path) }.toTypedArray()
        if (paths.isNotEmpty()) MediaScannerConnection.scanFile(context.applicationContext, paths, null, null)
        done
    }

    /** The real file behind a link from My Files, Gallery or the system picker. */
    fun fileFor(context: Context, uri: Uri): File? {
        fun ok(f: File?) = f?.takeIf { it.isFile }
        if (uri.scheme == "file") return ok(uri.path?.let(::File))
        val cr = context.contentResolver
        runCatching {
            cr.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.let { p -> ok(File(p))?.let { return it } }
            }
        }
        if (runCatching { DocumentsContract.isDocumentUri(context, uri) }.getOrDefault(false)) {
            val id = DocumentsContract.getDocumentId(uri)
            when {
                id.startsWith("primary:") -> ok(File(Environment.getExternalStorageDirectory(), id.removePrefix("primary:")))?.let { return it }
                id.startsWith("raw:") -> ok(File(id.removePrefix("raw:")))?.let { return it }
                id.startsWith("msf:") || id.contains(':') -> {
                    val n = id.substringAfter(':').toLongOrNull()
                    if (n != null) runCatching {
                        cr.query(MediaStore.Files.getContentUri("external"), arrayOf(MediaStore.MediaColumns.DATA),
                            "${MediaStore.MediaColumns._ID}=?", arrayOf(n.toString()), null)?.use { c ->
                            if (c.moveToFirst()) c.getString(0)?.let { p -> ok(File(p))?.let { return it } }
                        }
                    }
                }
            }
        }
        // Providers that put the storage path in the link (My Files' own, among others).
        val decoded = Uri.decode(uri.toString())
        val at = decoded.indexOf("/storage/")
        if (at >= 0) ok(File(decoded.substring(at)))?.let { return it }
        val root = Environment.getExternalStorageDirectory()
        val segs = uri.pathSegments
        for (i in segs.indices) ok(File(root, segs.drop(i).joinToString("/")))?.let { return it }
        return null
    }

    /** "Episode 2" before "Episode 10". */
    val naturalOrder: Comparator<File> = Comparator { a, b -> natural(a.name, b.name) }

    private fun natural(a: String, b: String): Int {
        val ra = Regex("\\d+|\\D+").findAll(a.lowercase()).map { it.value }.toList()
        val rb = Regex("\\d+|\\D+").findAll(b.lowercase()).map { it.value }.toList()
        for (i in 0 until minOf(ra.size, rb.size)) {
            val x = ra[i]; val y = rb[i]
            val c = if (x[0].isDigit() && y[0].isDigit()) {
                val nx = x.trimStart('0'); val ny = y.trimStart('0')
                if (nx.length != ny.length) nx.length - ny.length else nx.compareTo(ny)
            } else x.compareTo(y)
            if (c != 0) return c
        }
        return ra.size - rb.size
    }
}
