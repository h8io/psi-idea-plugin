package io.h8.psi.idea.lexer

import com.intellij.openapi.util.TextRange
import com.intellij.psi.tree.IElementType
import io.h8.psi.idea.lexer.PsiCfgTokenTypes as T

/** One step of a substitution's path: a key, unquoted, or an index, negative from the end; its range in the text. */
data class PathStep(val range: TextRange, val key: String?, val index: Int?)

/**
 * A substitution found in a text: its whole range, whether it is optional (`$?…`), how many dots start its path (0 for
 * one from the root, 1 for `$.x`, which starts at the container the value stands in), the steps of its path, and the
 * range of the formatter's name after the `;`, if any.
 */
data class Substitution(
    val range: TextRange,
    val optional: Boolean,
    val up: Int,
    val path: List<PathStep>,
    val formatter: TextRange?,
)

/**
 * A call in quotes, `{#name(…)}` or `{#name(…); f(…)}`: its whole range, the directive's `#name`, its arguments with
 * their parentheses if written, and the range of the formatter's name, if any.
 */
data class Call(val range: TextRange, val directive: TextRange, val arguments: TextRange?, val formatter: TextRange?)

/** Substitutions, calls and escapes inside the text of a token. */
object Interpolation {
    /** Where a substitution `$path` or `$?path` starting at `p` ends, short of `q`; `-1` when the text from `p` is none. */
    fun wholeSubstitution(s: CharSequence, p: Int, q: Int): Int {
        if (p >= q || s[p] != '$') return -1
        val start = if (Scan.at(s, p + 1, q, '?')) p + 2 else p + 1
        val e = Scan.path(s, start, q)
        return if (e == start) -1 else e
    }

    private fun quoted(type: IElementType): Boolean = type == T.STRING || type == T.TEXT_BLOCK

    /**
     * The substitutions in `text`, a token of type `type`, those in the arguments of its calls included: in an unquoted
     * scalar or a substitution every `$` with a path after it is one; in `"…"` and `"""…"""` every `{$…}`; in a raw
     * string none. Those in calls are left out when not `nested`.
     */
    fun find(text: CharSequence, type: IElementType, nested: Boolean = true): List<Substitution> {
        val found = mutableListOf<Substitution>()
        if (type == T.SCALAR || type == T.SUBSTITUTION) {
            var p = 0
            while (p < text.length) {
                val e = if (text[p] == '$') wholeSubstitution(text, p, text.length) else -1
                if (e > p) {
                    found += bare(text, p, e)
                    p = e
                } else p++
            }
        } else if (quoted(type)) {
            scan(text, type, { s -> found += s }, { call ->
                if (nested) call.arguments?.let { arguments -> inside(text, arguments) { t, tt, at -> found += find(t, tt).map { it.shift(at) } } }
            })
        }
        return found
    }

    /** The calls `{#…}` in `text`, a token of type `type`; nested ones, in their arguments, left out. */
    fun calls(text: CharSequence, type: IElementType): List<Call> {
        val found = mutableListOf<Call>()
        if (quoted(type)) scan(text, type, {}, { found += it })
        return found
    }

    /** Each token of the arguments of a call at `range` in `text`, lexed as outside quotes, with where it starts. */
    fun inside(text: CharSequence, range: TextRange, each: (CharSequence, IElementType, Int) -> Unit) {
        val lexer = PsiCfgLexer()
        lexer.start(text, range.startOffset, range.endOffset, PsiCfgLexer.INITIAL)
        while (true) {
            val type = lexer.tokenType ?: break
            each(text.subSequence(lexer.tokenStart, lexer.tokenEnd), type, lexer.tokenStart)
            lexer.advance()
        }
    }

    /** The substitutions and the calls in a quoted token, in order, escapes and a block's markers passed over. */
    private fun scan(text: CharSequence, type: IElementType, substitution: (Substitution) -> Unit, call: (Call) -> Unit) {
        val end = text.length
        var p = if (type == T.TEXT_BLOCK) Scan.lineEnd(text, 0, end) else 0
        while (p < end) {
            val c = text[p]
            if (c == '\\') p += 2
            else if (c == '{' && Scan.at(text, p + 1, end, '$')) {
                val close = Scan.closing(text, p + 2, end)
                if (close >= 0) {
                    substitution(braced(text, p, close + 1))
                    p = close + 1
                } else p += 2
            } else if (c == '{' && Scan.at(text, p + 1, end, '#')) {
                val close = Scan.call(text, p + 2, end)
                if (close >= 0) {
                    call(call(text, p, close + 1))
                    p = close + 1
                } else p += 2
            } else p++
        }
    }

    private fun bare(text: CharSequence, p: Int, e: Int): Substitution {
        val optional = Scan.at(text, p + 1, e, '?')
        val start = if (optional) p + 2 else p + 1
        val up = dots(text, start, e)
        return Substitution(TextRange(p, e), optional, up, steps(text, start + up, e), null)
    }

    private fun dots(text: CharSequence, p: Int, q: Int): Int {
        var k = p
        while (k < q && text[k] == '.') k++
        return k - p
    }

    /** `{$…}` from `p` to `close`, after its `}`. */
    private fun braced(text: CharSequence, p: Int, close: Int): Substitution {
        val optional = Scan.at(text, p + 2, close, '?')
        val start = if (optional) p + 3 else p + 2
        val e = Scan.path(text, start, close)
        val up = dots(text, start, e)
        return Substitution(TextRange(p, close), optional, up, steps(text, start + up, e), formatter(text, e, close))
    }

    /** `{#…}` from `p` to `close`, after its `}`. */
    private fun call(text: CharSequence, p: Int, close: Int): Call {
        val name = p + 1
        val nameEnd = if (Scan.at(text, name + 1, close, '`') || (name + 1 < close && Scan.isKeyStart(text[name + 1])))
            Scan.keyEnd(text, name + 1, close) else name + 1
        var arguments: TextRange? = null
        var q = nameEnd
        if (Scan.at(text, q, close, '(')) {
            // the `)` closing them: a call's own scanning, with the parenthesis as its opening bracket
            var depth = 0
            var k = q
            while (k < close - 1) {
                when (text[k]) {
                    '"' -> k = Scan.string(text, k + 1, close - 1)
                    '\'' -> k = Scan.rawString(text, k + 1, close - 1)
                    '`' -> k = Scan.keyEnd(text, k, close - 1)
                    '(', '[', '{' -> {
                        depth++
                        k++
                    }
                    ')', ']', '}' -> {
                        depth--
                        k++
                        if (depth == 0) break
                    }
                    else -> k++
                }
            }
            arguments = TextRange(q, k)
            q = k
        }
        return Call(TextRange(p, close), TextRange(name, nameEnd), arguments, formatter(text, q, close))
    }

    /** The name of a formatter after a `;` from `p` on, before `close`; `null` if none. */
    private fun formatter(text: CharSequence, p: Int, close: Int): TextRange? {
        var q = p
        while (q < close && text[q] != ';' && text[q] != '}') q++
        if (q >= close || text[q] != ';') return null
        var f = q + 1
        while (f < close && (text[f] == ' ' || text[f] == '\t')) f++
        return if (f < close && (Scan.isKeyStart(text[f]) || text[f] == '`')) TextRange(f, Scan.keyEnd(text, f, close)) else null
    }

    private fun Substitution.shift(by: Int): Substitution =
        copy(
            range = range.shiftRight(by),
            path = path.map { it.copy(range = it.range.shiftRight(by)) },
            formatter = formatter?.shiftRight(by),
        )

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
    fun escapes(text: CharSequence, type: IElementType): List<TextRange> {
        val raw = type == T.RAW_STRING || type == T.RAW_TEXT_BLOCK
        val cooked = type == T.STRING || type == T.TEXT_BLOCK ||
            type == T.QUOTED_KEY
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
