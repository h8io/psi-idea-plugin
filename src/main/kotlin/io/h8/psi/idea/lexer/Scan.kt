package io.h8.psi.idea.lexer

/**
 * Scanning shared by the lexer and by what reads substitutions inside a token: each function takes the text, where to
 * start and where the text ends, and gives where what it scans ends. None fails: an unterminated construct ends at the
 * end of its line, or of the text for a block.
 */
object Scan {
    fun at(s: CharSequence, p: Int, end: Int, c: Char): Boolean = p < end && s[p] == c

    /** Whitespace and what cfg-psi reports and then reads as whitespace: CR, other Unicode spaces, controls. */
    fun isWhitespace(c: Char): Boolean =
        c == ' ' || c == '\t' || c == '\n' || c == '\r' || Character.isSpaceChar(c) || Character.isISOControl(c)

    /** `Id.SafeKeyPattern`: `^[\p{L}_][\p{L}\p{N}_-]*$`. */
    fun isKeyStart(c: Char): Boolean = c == '_' || Character.isLetter(c)

    fun isKeyPart(c: Char): Boolean = c == '_' || c == '-' || Character.isLetterOrDigit(c)

    fun lineEnd(s: CharSequence, p: Int, end: Int): Int {
        var q = p
        while (q < end && s[q] != '\n' && s[q] != '\r') q++
        return q
    }

    /** The end of a key at `p`, bare or in backticks; a quoted key not closed ends at its line's end. */
    fun keyEnd(s: CharSequence, p: Int, end: Int): Int =
        if (s[p] == '`') {
            var q = p + 1
            while (q < end && s[q] != '`' && s[q] != '\n' && s[q] != '\r') q += if (s[q] == '\\') 2 else 1
            if (q < end && s[q] == '`') q + 1 else minOf(q, end)
        } else {
            var q = p + 1
            while (q < end && isKeyPart(s[q])) q++
            q
        }

    /** Whether the key from `p` to `q` is one: bare, or in backticks closed. */
    fun isWholeKey(s: CharSequence, p: Int, q: Int): Boolean =
        if (s[p] == '`') q - p >= 2 && s[q - 1] == '`' else q > p

    /** `"…"` from after its quote, to after the closing one or to its line's end. */
    fun string(s: CharSequence, p: Int, end: Int): Int {
        var q = p
        while (q < end) {
            when (s[q]) {
                '\n', '\r' -> return q
                '\\' -> q += 2
                '"' -> return q + 1
                '$' -> q = if (at(s, q + 1, end, '{')) substitution(s, q + 2, end) else q + 1
                else -> q++
            }
        }
        return end
    }

    /** `'…'` from after its quote. */
    fun rawString(s: CharSequence, p: Int, end: Int): Int {
        var q = p
        while (q < end) {
            when (s[q]) {
                '\n', '\r' -> return q
                '\\' -> q += if (at(s, q + 1, end, '\'') || at(s, q + 1, end, '\\')) 2 else 1
                '\'' -> return q + 1
                else -> q++
            }
        }
        return end
    }

    /** A block from after its opening delimiter, to after the last of the run of quotes that closes it. */
    fun textBlock(s: CharSequence, p: Int, end: Int, quote: Char): Int {
        var q = p
        while (q < end) {
            val c = s[q]
            when {
                c == '\\' -> q += if (quote == '"' || at(s, q + 1, end, '\'') || at(s, q + 1, end, '\\')) 2 else 1
                c == quote && at(s, q + 1, end, quote) && at(s, q + 2, end, quote) -> {
                    q += 3
                    while (at(s, q, end, quote)) q++
                    return q
                }
                quote == '"' && c == '$' && at(s, q + 1, end, '{') -> q = substitution(s, q + 2, end)
                else -> q++
            }
        }
        return end
    }

    /** A `${…}` from after its `${`, to after its `}`, quotes inside skipped; one line. */
    fun substitution(s: CharSequence, p: Int, end: Int): Int {
        var q = p
        var depth = 0
        while (q < end) {
            when (s[q]) {
                '\n', '\r' -> return q
                '"' -> q = string(s, q + 1, end)
                '\'' -> q = rawString(s, q + 1, end)
                '`' -> q = keyEnd(s, q, end)
                '{' -> {
                    depth++
                    q++
                }
                '}' -> if (depth == 0) return q + 1 else {
                    depth--
                    q++
                }
                else -> q++
            }
        }
        return end
    }

    /**
     * A path as `Id.path` writes it, from `p`: a key, then `.key` and `[index]` as long as they follow, an index from
     * the end with a `-`; `p` itself when no key starts there. What does not continue the path, a `.` with no key after
     * it, is left out.
     */
    fun path(s: CharSequence, p: Int, end: Int): Int {
        if (p >= end || !(isKeyStart(s[p]) || s[p] == '`')) return p
        var q = keyEnd(s, p, end)
        if (!isWholeKey(s, p, q)) return q
        while (q < end) {
            if (s[q] == '.' && q + 1 < end && (isKeyStart(s[q + 1]) || s[q + 1] == '`')) {
                val k = keyEnd(s, q + 1, end)
                if (!isWholeKey(s, q + 1, k)) return k
                q = k
            } else if (s[q] == '[') {
                var k = q + 1
                if (at(s, k, end, '-')) k++
                val digits = k
                while (k < end && s[k].isDigit()) k++
                if (k == digits || !at(s, k, end, ']')) return q
                q = k + 1
            } else return q
        }
        return q
    }
}
