package com.tools.app.texteditor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em

/**
 * What the editor draws over the plain text, without changing a character (so the cursor and the file stay exact):
 * Markdown formatting shown as it reads (headings large and bold, **bold**, *italic*, `code`, links, lists, quotes,
 * with their marks faded), and search hits.
 */
class EditorLook(
    private val markdown: Boolean,
    private val accent: Color,
    private val faint: Color,
    private val codeBg: Color,
    private val hits: List<IntRange>,
    private val current: Int,
    /** WhatsApp formatting: *bold*, _italic_, ~strike~ (single marks), styled in any file. */
    private val whatsapp: Boolean = false,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val s = text.text
        val b = AnnotatedString.Builder(s)
        // Styling a whole book on every keystroke would lag: past this, plain text (search hits still show).
        if ((markdown || whatsapp) && s.length < 300_000) style(s, b)
        hits.forEachIndexed { i, r ->
            if (r.last < s.length) b.addStyle(SpanStyle(background = if (i == current) Color(0xFFFF8A00) else Color(0xFFFFE600), color = Color.Black), r.first, r.last + 1)
        }
        return TransformedText(b.toAnnotatedString(), OffsetMapping.Identity)
    }

    private fun style(s: String, b: AnnotatedString.Builder) {
        val mark = SpanStyle(color = faint)
        var at = 0
        var fenced = false
        for (line in s.split('\n')) {
            val end = at + line.length
            val t = line.trimStart()
            val indent = line.length - t.length
            when {
                t.startsWith("```") || t.startsWith("~~~") -> { fenced = !fenced; b.addStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = faint), at, end) }
                fenced -> b.addStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg), at, end)
                !whatsapp && Regex("^#{1,6} ").containsMatchIn(t) -> {
                    val level = t.takeWhile { it == '#' }.length
                    b.addStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = when (level) { 1 -> 1.45.em; 2 -> 1.3.em; 3 -> 1.15.em; else -> 1.05.em }), at, end)
                    b.addStyle(mark, at + indent, at + indent + level)
                }
                t.startsWith(">") -> { b.addStyle(SpanStyle(fontStyle = FontStyle.Italic, color = faint), at, end) }
                Regex("^([-*+]|\\d+[.)]) ").containsMatchIn(t) -> {
                    val m = Regex("^([-*+]|\\d+[.)]) (\\[[ xX]] )?").find(t)!!
                    b.addStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold), at + indent, at + indent + m.value.length)
                    if (m.groupValues[2].lowercase().contains("x")) b.addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = faint), at + indent + m.value.length, end)
                }
                Regex("^(-{3,}|\\*{3,}|_{3,})$").matches(t) -> b.addStyle(mark, at, end)
            }
            if (!fenced && !t.startsWith("```")) inline(line, at, b, mark)
            at = end + 1
        }
    }

    private fun inline(line: String, at: Int, b: AnnotatedString.Builder, mark: SpanStyle) {
        for (m in Regex("`([^`]+)`").findAll(line)) {
            b.addStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg), at + m.range.first, at + m.range.last + 1)
        }
        if (whatsapp) { whatsappInline(line, at, b, mark); return }
        for (m in Regex("(\\*\\*|__)(?=\\S)(.+?)(?<=\\S)\\1").findAll(line)) {
            b.addStyle(SpanStyle(fontWeight = FontWeight.Bold), at + m.range.first, at + m.range.last + 1)
            b.addStyle(mark, at + m.range.first, at + m.range.first + 2); b.addStyle(mark, at + m.range.last - 1, at + m.range.last + 1)
        }
        for (m in Regex("(?<![*\\w])([*_])(?=\\S)([^*_\\n]+?)(?<=\\S)\\1(?![*\\w])").findAll(line)) {
            b.addStyle(SpanStyle(fontStyle = FontStyle.Italic), at + m.range.first, at + m.range.last + 1)
            b.addStyle(mark, at + m.range.first, at + m.range.first + 1); b.addStyle(mark, at + m.range.last, at + m.range.last + 1)
        }
        for (m in Regex("~~(?=\\S)(.+?)(?<=\\S)~~").findAll(line)) {
            b.addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), at + m.range.first, at + m.range.last + 1)
        }
        for (m in Regex("\\[([^\\]]+)]\\(([^)]*)\\)").findAll(line)) {
            val textEnd = at + m.range.first + 1 + m.groupValues[1].length
            b.addStyle(SpanStyle(color = accent), at + m.range.first + 1, textEnd)
            b.addStyle(mark, at + m.range.first, at + m.range.first + 1); b.addStyle(mark, textEnd, at + m.range.last + 1)
        }
    }

    /** WhatsApp's single marks: *bold*, _italic_, ~strike~, each with its marks faded. */
    private fun whatsappInline(line: String, at: Int, b: AnnotatedString.Builder, mark: SpanStyle) {
        fun each(c: Char, style: SpanStyle) {
            val q = Regex.escape(c.toString())
            for (m in Regex("(?<![$q\\w])$q(?=\\S)([^$q\\n]+?)(?<=\\S)$q(?![$q\\w])").findAll(line)) {
                b.addStyle(style, at + m.range.first, at + m.range.last + 1)
                b.addStyle(mark, at + m.range.first, at + m.range.first + 1); b.addStyle(mark, at + m.range.last, at + m.range.last + 1)
            }
        }
        each('*', SpanStyle(fontWeight = FontWeight.Bold))
        each('_', SpanStyle(fontStyle = FontStyle.Italic))
        each('~', SpanStyle(textDecoration = TextDecoration.LineThrough))
    }
}

/** The Markdown bar's buttons: they wrap the selection, or start the cursor's line, the way Markdown writes it. */
object MdFormat {
    fun wrap(v: TextFieldValue, left: String, right: String = left, placeholder: String = ""): TextFieldValue {
        val s = v.selection.min; val e = v.selection.max
        val inner = v.text.substring(s, e).ifEmpty { placeholder }
        // Already wrapped: take the marks off again.
        if (s >= left.length && e + right.length <= v.text.length &&
            v.text.substring(s - left.length, s) == left && v.text.substring(e, e + right.length) == right) {
            val t = v.text.substring(0, s - left.length) + v.text.substring(s, e) + v.text.substring(e + right.length)
            return TextFieldValue(t, TextRange(s - left.length, e - left.length))
        }
        val t = v.text.substring(0, s) + left + inner + right + v.text.substring(e)
        return TextFieldValue(t, TextRange(s + left.length, s + left.length + inner.length))
    }

    /** Puts [prefix] at the start of every selected line, or takes it off if they all have it. */
    fun linePrefix(v: TextFieldValue, prefix: String): TextFieldValue {
        val text = v.text
        val start = text.lastIndexOf('\n', (v.selection.min - 1).coerceAtLeast(-1)).let { if (v.selection.min == 0) 0 else it + 1 }
        val end = text.indexOf('\n', v.selection.max).let { if (it < 0) text.length else it }
        val lines = text.substring(start, end).split('\n')
        val all = lines.all { it.startsWith(prefix) }
        val changed = lines.joinToString("\n") { if (all) it.removePrefix(prefix) else stripLineMarks(it, prefix) }
        val t = text.substring(0, start) + changed + text.substring(end)
        val delta = changed.length - (end - start)
        return if (v.selection.collapsed) TextFieldValue(t, TextRange((v.selection.start + delta).coerceIn(start, start + changed.length)))
        else TextFieldValue(t, TextRange(start, end + delta))
    }

    /** "# " on a "## " line swaps the heading level instead of stacking marks; a list mark swaps for another. */
    private fun stripLineMarks(line: String, prefix: String): String {
        val bare = when {
            prefix.startsWith("#") -> line.replace(Regex("^#{1,6} "), "")
            prefix.startsWith("- [") || prefix == "- " || prefix == "1. " -> line.replace(Regex("^([-*+] \\[[ xX]] |[-*+] |\\d+[.)] )"), "")
            else -> line
        }
        return prefix + bare
    }
}
