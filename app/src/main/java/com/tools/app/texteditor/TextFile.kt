package com.tools.app.texteditor

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * A file opened in Text editor, and how it was written: its encoding (and byte-order mark) and line endings are kept,
 * so saving changes only what you edited. A real path is used when one can be found (Good Utilities has All files
 * access), so files picked in My Files or opened from other apps can be saved in place; otherwise the content address.
 */
class TextDoc(
    val file: File?,
    val uri: Uri?,
    val name: String,
    val charset: Charset,
    val bom: Boolean,
    /** "\n", "\r\n" or "\r". The text in the editor always uses "\n". */
    val eol: String,
) {
    val isNew get() = file == null && uri == null
    /** New files are Markdown notes (toolbar, Preview) until saved under another name. */
    val markdown get() = isNew || name.substringAfterLast('.', "").lowercase() in setOf("md", "markdown", "mdown", "mkd")
    /** For the recents list and opening again. */
    val key get() = file?.absolutePath ?: uri?.toString()

    fun encodingLabel() = when (charset.name().uppercase()) {
        "UTF-8" -> if (bom) "UTF-8 BOM" else "UTF-8"
        "UTF-16LE", "UTF-16BE" -> charset.name().uppercase()
        "WINDOWS-1252" -> "Windows-1252"
        else -> charset.displayName()
    }
    fun eolLabel() = when (eol) { "\r\n" -> "CRLF"; "\r" -> "CR"; else -> "LF" }

    companion object {
        fun untitled(name: String) = TextDoc(null, null, name, Charsets.UTF_8, false, "\n")
    }
}

object TextFile {
    /** Bigger files open too, but a phone-sized editor gets slow past this. */
    const val MAX_BYTES = 8 * 1024 * 1024

    class TooBig : Exception()

    class Loaded(val doc: TextDoc, val text: String, val binary: Boolean)

    fun open(c: Context, path: String?, uri: Uri?): Loaded {
        // One spelling per file (/sdcard/… is /storage/emulated/0/…), so it shows once in Recent.
        val file = (path?.let(::File) ?: uri?.let { realPath(c, it) }?.let(::File)?.takeIf { it.canRead() })?.let { runCatching { it.canonicalFile }.getOrDefault(it) }
        val name = file?.name ?: uri?.let { displayName(c, it) } ?: "file.txt"
        val size = file?.length() ?: -1L
        if (size > MAX_BYTES) throw TooBig()
        val bytes = file?.readBytes()
            ?: c.contentResolver.openInputStream(uri!!)?.use { s ->
                val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(64 * 1024); var total = 0
                while (true) { val n = s.read(buf); if (n < 0) break; total += n; if (total > MAX_BYTES) throw TooBig(); out.write(buf, 0, n) }
                out.toByteArray()
            } ?: error("unreadable")
        val (charset, bom) = detect(bytes)
        val body = if (bom) bytes.copyOfRange(if (charset == Charsets.UTF_8) 3 else 2, bytes.size) else bytes
        val raw = String(body, charset)
        val crlf = Regex("\r\n").findAll(raw).count()
        val cr = raw.count { it == '\r' } - crlf
        val lf = raw.count { it == '\n' } - crlf
        val eol = when { crlf > lf && crlf >= cr -> "\r\n"; cr > lf && cr > crlf -> "\r"; else -> "\n" }
        val text = raw.replace("\r\n", "\n").replace('\r', '\n')
        // NUL bytes (outside UTF-16) mean an image, an app or another binary file: saving it as text would break it.
        val binary = charset != Charsets.UTF_16LE && charset != Charsets.UTF_16BE && bytes.take(8192).any { it == 0.toByte() }
        return Loaded(TextDoc(file, if (file == null) uri else null, name, charset, bom, eol), text, binary)
    }

    /** Writes [text] back as the file was: same encoding, mark and line endings. Returns the doc it was saved as. */
    fun save(c: Context, doc: TextDoc, text: String, to: Uri? = null, toName: String? = null): TextDoc {
        // Something typed that the file's old encoding can't hold (an emoji in a Windows-1252 file): UTF-8 from now on.
        val keeps = doc.charset.newEncoder().canEncode(text)
        val charset = if (keeps) doc.charset else Charsets.UTF_8
        val bom = keeps && doc.bom
        val body = text.replace("\n", doc.eol).toByteArray(charset)
        val mark = when { !bom -> ByteArray(0); charset == Charsets.UTF_8 -> byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
            charset == Charsets.UTF_16LE -> byteArrayOf(0xFF.toByte(), 0xFE.toByte()); else -> byteArrayOf(0xFE.toByte(), 0xFF.toByte()) }
        val bytes = mark + body
        val target = to ?: doc.uri
        val file = if (to != null) realPath(c, to)?.let(::File) else doc.file
        if (file != null && runCatching { write(c, file, bytes) }.isSuccess) {
            return TextDoc(file, null, file.name, charset, bom, doc.eol)
        }
        requireNotNull(target) { "no target" }
        c.contentResolver.openOutputStream(target, "wt")?.use { it.write(bytes) } ?: error("unwritable")
        return TextDoc(null, target, toName ?: displayName(c, target) ?: doc.name, charset, bom, doc.eol)
    }

    /** Written beside the file first, then swapped in, so a failed save never leaves half a file. */
    private fun write(c: Context, f: File, bytes: ByteArray) {
        val part = File(f.parentFile, ".${f.name}.part")
        part.writeBytes(bytes)
        if (!part.renameTo(f)) { part.delete(); f.writeBytes(bytes) }
        android.media.MediaScannerConnection.scanFile(c.applicationContext, arrayOf(f.absolutePath), null, null)
    }

    private fun detect(b: ByteArray): Pair<Charset, Boolean> {
        if (b.size >= 3 && b[0] == 0xEF.toByte() && b[1] == 0xBB.toByte() && b[2] == 0xBF.toByte()) return Charsets.UTF_8 to true
        if (b.size >= 2 && b[0] == 0xFF.toByte() && b[1] == 0xFE.toByte()) return Charsets.UTF_16LE to true
        if (b.size >= 2 && b[0] == 0xFE.toByte() && b[1] == 0xFF.toByte()) return Charsets.UTF_16BE to true
        val strict = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
        return try { strict.decode(ByteBuffer.wrap(b)); Charsets.UTF_8 to false }
        catch (_: CharacterCodingException) {
            (runCatching { Charset.forName("windows-1252") }.getOrNull() ?: Charsets.ISO_8859_1) to false
        }
    }

    fun displayName(c: Context, uri: Uri): String? = runCatching {
        c.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')

    /** The file behind a content address, when there is one we may write to directly. */
    fun realPath(c: Context, uri: Uri): String? {
        if (uri.scheme == "file") return uri.path
        val root = Environment.getExternalStorageDirectory().absolutePath
        runCatching {
            c.contentResolver.query(uri, arrayOf("_data"), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull()?.takeIf { it.startsWith("/") && File(it).exists() }?.let { return it }
        val path = Uri.decode(uri.toString())
        // Files: "primary:Documents/notes.txt"; My Files and others carry the full path in theirs.
        Regex("primary:(.+)$").find(path)?.groupValues?.get(1)?.let { File(root, it) }?.takeIf { it.exists() }?.let { return it.absolutePath }
        path.indexOf(root).takeIf { it >= 0 }?.let { File(path.substring(it)) }?.takeIf { it.exists() }?.let { return it.absolutePath }
        return null
    }

    // ---------------------------------------------------------------- recents and options

    class Recent(val key: String, val name: String, val time: Long)

    private fun prefs(c: Context) = c.getSharedPreferences("texteditor", Context.MODE_PRIVATE)

    fun recents(c: Context): List<Recent> = runCatching {
        val a = JSONArray(prefs(c).getString("recents", "[]"))
        (0 until a.length()).map { a.getJSONObject(it).run {
            val k = getString("k")
            Recent(if (k.startsWith("/")) runCatching { File(k).canonicalPath }.getOrDefault(k) else k, getString("n"), getLong("t"))
        } }.distinctBy { it.key }
    }.getOrDefault(emptyList())

    fun remember(c: Context, doc: TextDoc) {
        val key = doc.key ?: return
        val list = listOf(Recent(key, doc.name, System.currentTimeMillis())) + recents(c).filter { it.key != key }
        saveRecents(c, list.take(30))
    }

    fun forget(c: Context, key: String) = saveRecents(c, recents(c).filter { it.key != key })

    private fun saveRecents(c: Context, list: List<Recent>) {
        val a = JSONArray(); list.forEach { a.put(JSONObject().put("k", it.key).put("n", it.name).put("t", it.time)) }
        prefs(c).edit().putString("recents", a.toString()).apply()
    }

    fun wrap(c: Context) = prefs(c).getBoolean("wrap", true)
    fun setWrap(c: Context, on: Boolean) = prefs(c).edit().putBoolean("wrap", on).apply()
    /** ⋮ › Turn on dark mode: the editor's own, light by default whatever the phone uses. */
    fun dark(c: Context) = prefs(c).getBoolean("dark", false)
    fun setDark(c: Context, on: Boolean) = prefs(c).edit().putBoolean("dark", on).apply()
    /** The format bar's last button: WhatsApp's marks (*bold*, _italic_, ~strike~) instead of Markdown's. */
    fun whatsapp(c: Context) = prefs(c).getBoolean("whatsapp", false)
    fun setWhatsapp(c: Context, on: Boolean) = prefs(c).edit().putBoolean("whatsapp", on).apply()
}
