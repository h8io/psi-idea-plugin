package io.h8.psi.idea.lexer

import com.intellij.openapi.util.TextRange

/** One step of a substitution's path: a key, unquoted, or an index, negative from the end; its range in the text. */
data class PathStep(val range: TextRange, val key: String?, val index: Int?)

/**
 * A substitution found in a text: its whole range, whether it is optional (`${?…}`), the steps of its path, and the
 * range of the formatter's name after the `;`, if any.
 */
data class Substitution(
    val range: TextRange,
    val optional: Boolean,
    val path: List<PathStep>,
    val formatter: TextRange?,
)

/** Substitutions and escapes inside the text of a token. */
object Interpolation {
    /**
     * Where a substitution starting at `p` ends if it runs to `q` or one before it: `${…}`, or `$path`, `$?path`; `-1`
     * when the text from `p` is none.
     */
    fun wholeSubstitution(s: CharSequence, p: Int, q: Int): Int {
        if (p >= q || s[p] != '$') return -1
        if (Scan.at(s, p + 1, q, '{')) return Scan.substitution(s, p + 2, q)
        val start = if (Scan.at(s, p + 1, q, '?')) p + 2 else p + 1
        val e = Scan.path(s, start, q)
        return if (e == start) -1 else e
    }

    /**
     * The substitutions in `text`, a token of type `type`: in an unquoted scalar or a substitution every `$` opens one,
     * `${…}` or `$path`; in `"…"` and `"""…"""` only `${`, an escaped `\${` being text; in a raw string none.
     */
    fun find(text: CharSequence, type: com.intellij.psi.tree.IElementType): List<Substitution> {
        val quoted = type == PsiCfgTokenTypes.STRING || type == PsiCfgTokenTypes.TEXT_BLOCK
        val unquoted = type == PsiCfgTokenTypes.SCALAR || type == PsiCfgTokenTypes.SUBSTITUTION
        if (!quoted && !unquoted) return emptyList()
        val end = text.length
        val found = mutableListOf<Substitution>()
        var p = if (type == PsiCfgTokenTypes.TEXT_BLOCK) Scan.lineEnd(text, 0, end) else 0
        while (p < end) {
            val c = text[p]
            if (quoted && c == '\\') {
                p += 2
            } else if (c == '$' && Scan.at(text, p + 1, end, '{')) {
                val close = Scan.substitution(text, p + 2, end)
                found += braced(text, p, close)
                p = close
            } else if (unquoted && c == '$') {
                val optional = Scan.at(text, p + 1, end, '?')
                val start = if (optional) p + 2 else p + 1
                val e = Scan.path(text, start, end)
                if (e > start) found += Substitution(TextRange(p, e), optional, steps(text, start, e), null)
                p = maxOf(e, p + 1)
            } else p++
        }
        return found
    }

    private fun braced(text: CharSequence, p: Int, close: Int): Substitution {
        val optional = Scan.at(text, p + 2, close, '?')
        val start = if (optional) p + 3 else p + 2
        val e = Scan.path(text, start, close)
        var q = e
        while (q < close && text[q] != ';' && text[q] != '}') q++
        var formatter: TextRange? = null
        if (q < close && text[q] == ';') {
            var f = q + 1
            while (f < close && (text[f] == ' ' || text[f] == '\t')) f++
            if (f < close && (Scan.isKeyStart(text[f]) || text[f] == '`')) {
                val fe = Scan.keyEnd(text, f, close)
                formatter = TextRange(f, fe)
            }
        }
        return Substitution(TextRange(p, close), optional, steps(text, start, e), formatter)
    }

    /** The steps of a path written from `p` to `q`, as [Scan.path] scanned it. */
    fun steps(text: CharSequence, p: Int, q: Int): List<PathStep> {
        val steps = mutableListOf<PathStep>()
        var k = p
        while (k < q) {
            when (text[k]) {
                '.' -> k++
                '[' -> {
                    val close = text.indexOf(']', k).let { if (it < 0 || it > q) q else it }
                    val index = text.subSequence(k + 1, close).toString().toIntOrNull()
                    steps += PathStep(TextRange(k, minOf(close + 1, q)), null, index)
                    k = close + 1
                }
                else -> {
                    val e = Scan.keyEnd(text, k, q)
                    steps += PathStep(TextRange(k, e), unquote(text.subSequence(k, e)), null)
                    k = e
                }
            }
        }
        return steps
    }

    private fun CharSequence.indexOf(c: Char, from: Int): Int {
        for (i in from until length) if (this[i] == c) return i
        return -1
    }

    /** The name a key stands for: a bare key as written, a quoted one without its backticks and its escapes read. */
    fun unquote(key: CharSequence): String {
        if (key.isEmpty() || key[0] != '`') return key.toString()
        val end = if (key.length >= 2 && key[key.length - 1] == '`') key.length - 1 else key.length
        val out = StringBuilder()
        var i = 1
        while (i < end) {
            val c = key[i]
            if (c == '\\' && i + 1 < end) {
                when (val e = key[i + 1]) {
                    'b' -> out.append('\b')
                    'f' -> out.append('\u000C')
                    'n' -> out.append('\n')
                    'r' -> out.append('\r')
                    't' -> out.append('\t')
                    'u' -> if (i + 6 <= end) {
                        val code = key.subSequence(i + 2, i + 6).toString().toIntOrNull(16)
                        if (code != null) {
                            out.append(code.toChar())
                            i += 6
                            continue
                        } else out.append(e)
                    } else out.append(e)
                    else -> out.append(e)
                }
                i += 2
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }

    /** The ranges of the escapes in `text`, a token of type `type`: every `\x` in `"…"`, `"""…"""` and backticks, `\'` and `\\` in a raw one. */
    fun escapes(text: CharSequence, type: com.intellij.psi.tree.IElementType): List<TextRange> {
        val raw = type == PsiCfgTokenTypes.RAW_STRING || type == PsiCfgTokenTypes.RAW_TEXT_BLOCK
        val cooked = type == PsiCfgTokenTypes.STRING || type == PsiCfgTokenTypes.TEXT_BLOCK ||
            type == PsiCfgTokenTypes.QUOTED_KEY
        if (!raw && !cooked) return emptyList()
        val ranges = mutableListOf<TextRange>()
        var i = 0
        while (i < text.length - 1) {
            if (text[i] == '\\') {
                val next = text[i + 1]
                if (cooked) {
                    val len = if (next == 'u') minOf(6, text.length - i) else 2
                    ranges += TextRange(i, i + len)
                    i += len
                    continue
                } else if (next == '\'' || next == '\\') {
                    ranges += TextRange(i, i + 2)
                    i += 2
                    continue
                }
            }
            i++
        }
        return ranges
    }

    /** The range of a block's markers, between its opening delimiter and the end of its line; `null` if none. */
    fun markers(text: CharSequence): TextRange? {
        if (text.length < 3) return null
        val e = Scan.lineEnd(text, 3, text.length)
        return if (e > 3) TextRange(3, e) else null
    }
}
