package io.h8.psi.idea.lexer

import com.intellij.lexer.LexerBase
import com.intellij.psi.tree.IElementType
import io.h8.psi.idea.lexer.PsiCfgTokenTypes as T

/**
 * The lexer of the editor: lenient, it never fails and reports nothing; cfg-psi's own lexer and parser report the
 * errors (`Psi.check`).
 *
 * cfg-psi's lexer is driven by the parser, which asks for the next token in key mode or in value mode. Here the role
 * of a word is told by looking ahead instead, by the same rule: a key path is keys joined by dots, followed by a `:` or
 * `:=` with whitespace or the end of the line after it, or by a `{`. Anything else in that place is a value, so
 * `url: http://host:8080` stays one scalar. A multi-line string and a nested comment are one token each, so every
 * token can be lexed from its own start; the only state is being inside a dotted key, where `.` is a token. A `!`
 * marking a secret is a token of its own; before a bare word it is text.
 */
class PsiCfgLexer : LexerBase() {
    private var buffer: CharSequence = ""
    private var end = 0
    private var tokenStart = 0
    private var tokenEnd = 0
    private var tokenType: IElementType? = null
    private var state = INITIAL

    override fun start(buffer: CharSequence, startOffset: Int, endOffset: Int, initialState: Int) {
        this.buffer = buffer
        this.end = endOffset
        this.tokenEnd = startOffset
        this.state = initialState
        advance()
    }

    override fun getState(): Int = state

    override fun getTokenType(): IElementType? = tokenType

    override fun getTokenStart(): Int = tokenStart

    override fun getTokenEnd(): Int = tokenEnd

    override fun getBufferSequence(): CharSequence = buffer

    override fun getBufferEnd(): Int = end

    override fun advance() {
        tokenStart = tokenEnd
        if (tokenStart >= end) {
            tokenType = null
            return
        }
        val inKeyPath = state == IN_KEY_PATH
        state = INITIAL
        val p = tokenStart
        val c = buffer[p]
        when {
            isWhitespace(c) -> {
                var q = p + 1
                while (q < end && isWhitespace(buffer[q])) q++
                token(T.WHITE_SPACE, q)
            }
            c == '/' && at(p + 1, '/') -> token(T.LINE_COMMENT, lineEnd(p))
            c == '/' && at(p + 1, '*') -> blockComment(p)
            c == '*' && at(p + 1, '/') -> token(T.BAD_CHARACTER, p + 2)
            inKeyPath && c == '.' -> {
                token(T.DOT, p + 1)
                state = IN_KEY_PATH
            }
            inKeyPath && (isKeyStart(c) || c == '`') -> key(p)
            c == '{' -> token(T.LBRACE, p + 1)
            c == '}' -> token(T.RBRACE, p + 1)
            c == '[' -> token(T.LBRACKET, p + 1)
            c == ']' -> token(T.RBRACKET, p + 1)
            c == '(' -> token(T.LPAREN, p + 1)
            c == ')' -> token(T.RPAREN, p + 1)
            c == ',' -> token(T.COMMA, p + 1)
            c == '*' -> token(T.STAR, p + 1)
            c == ':' && at(p + 1, '=') -> token(T.REPLACE, p + 2)
            c == ':' -> token(T.COLON, p + 1)
            c == '-' && (p + 1 >= end || isWhitespace(buffer[p + 1])) -> token(T.DASH, p + 1)
            c == '!' && marks(p + 1) -> token(T.SECRET, p + 1)
            c == '@' -> token(T.TAG, name(p + 1))
            c == '#' -> token(T.DIRECTIVE, name(p + 1))
            c == '"' && at(p + 1, '"') && at(p + 2, '"') -> token(T.TEXT_BLOCK, textBlock(p + 3, '"'))
            c == '\'' && at(p + 1, '\'') && at(p + 2, '\'') -> token(T.RAW_TEXT_BLOCK, textBlock(p + 3, '\''))
            c == '"' -> token(T.STRING, string(p + 1))
            c == '\'' -> token(T.RAW_STRING, rawString(p + 1))
            c == '`' -> key(p)
            isKeyStart(c) && isKeyPath(p) -> key(p)
            else -> scalar(p)
        }
    }

    private fun token(type: IElementType, tokenEnd: Int) {
        tokenType = type
        this.tokenEnd = tokenEnd
    }

    private fun at(p: Int, c: Char): Boolean = Scan.at(buffer, p, end, c)

    private fun lineEnd(p: Int): Int = Scan.lineEnd(buffer, p, end)

    private fun keyEnd(p: Int): Int = Scan.keyEnd(buffer, p, end)

    private fun string(p: Int): Int = Scan.string(buffer, p, end)

    private fun rawString(p: Int): Int = Scan.rawString(buffer, p, end)

    private fun textBlock(p: Int, quote: Char): Int = Scan.textBlock(buffer, p, end, quote)

    private fun blockComment(p: Int) {
        val doc = at(p + 2, '*') && !at(p + 3, '/')
        var depth = 1
        var q = p + 2
        while (q < end && depth > 0) {
            if (buffer[q] == '/' && at(q + 1, '*')) {
                depth++
                q += 2
            } else if (buffer[q] == '*' && at(q + 1, '/')) {
                depth--
                q += 2
            } else q++
        }
        token(if (doc) T.DOC_COMMENT else T.BLOCK_COMMENT, q)
    }

    /** A key at `p`, bare or in backticks; inside a dotted key if a `.` and another key follow. */
    private fun key(p: Int) {
        val q = keyEnd(p)
        token(if (buffer[p] == '`') T.QUOTED_KEY else T.KEY, q)
        if (at(q, '.') && q + 1 < end && (isKeyStart(buffer[q + 1]) || buffer[q + 1] == '`')) state = IN_KEY_PATH
    }

    /** The end of the name of a tag or a directive, whose sign stands before `p`. */
    private fun name(p: Int): Int =
        if (p < end && (isKeyStart(buffer[p]) || buffer[p] == '`')) keyEnd(p) else p

    /**
     * Whether a `!` before `p` marks what follows it secret, as cfg-psi tells: a value in quotes, a substitution, a call,
     * a block or a sequence touching it, the end of its line, past whitespace and comments or not, or a second `!` or a
     * tag, which cfg-psi reports. Before anything else it is text, as in `!hunter2`.
     */
    private fun marks(p: Int): Boolean {
        if (endsLine(p)) return true
        return when (buffer[p]) {
            '"', '\'', '#', '{', '[', '!', '@' -> true
            '$' -> at(p + 1, '{') || Interpolation.wholeSubstitution(buffer, p, end) >= 0
            else -> false
        }
    }

    /** Whether nothing but whitespace and comments stands between `p` and the end of its line, a doc comment being more. */
    private fun endsLine(p: Int): Boolean {
        var q = p
        while (q < end) {
            val c = buffer[q]
            if (c == '\n' || (c == '\r' && at(q + 1, '\n')) || (c == '/' && at(q + 1, '/'))) return true
            if (c == ' ' || c == '\t') q++
            else if (c == '/' && at(q + 1, '*') && !(at(q + 2, '*') && !at(q + 3, '/'))) {
                q = commentEnd(q)
                // one with no end, which cfg-psi reports, ends nothing
                if (q < 0) return false
            } else return false
        }
        return true
    }

    /** The end of the block comment, nested ones inside it, that starts at `p`, or -1. */
    private fun commentEnd(p: Int): Int {
        var depth = 0
        var q = p
        while (q + 1 < end) {
            if (buffer[q] == '/' && buffer[q + 1] == '*') depth++
            else if (buffer[q] == '*' && buffer[q + 1] == '/') depth--
            else {
                q++
                continue
            }
            q += 2
            if (depth == 0) return q
        }
        return -1
    }

    /**
     * Whether a key path starting at `p` is followed by what makes it one: `:` or `:=` and whitespace, or `{` where a
     * key may stand. After a `:` on its line a word is a value, and a `{` in it ordinary: `a: f{1` is the scalar `f{1`.
     */
    private fun isKeyPath(p: Int): Boolean {
        var q = p
        while (true) {
            if (q >= end || !(isKeyStart(buffer[q]) || buffer[q] == '`')) return false
            val k = keyEnd(q)
            if (!Scan.isWholeKey(buffer, q, k)) return false
            q = k
            if (at(q, '.')) q++ else break
        }
        while (q < end && (buffer[q] == ' ' || buffer[q] == '\t')) q++
        if (q >= end) return false
        return when (buffer[q]) {
            '{' -> !afterColon(p)
            ':' -> {
                val next = if (at(q + 1, '=')) q + 2 else q + 1
                next >= end || isWhitespace(buffer[next])
            }
            else -> false
        }
    }

    /**
     * Whether `:` or `:=` and then spaces or tabs stand right before `p`: a value's position, which the text before it
     * tells without a state, so that lexing can still restart at any token.
     */
    private fun afterColon(p: Int): Boolean {
        var q = p - 1
        while (q >= 0 && (buffer[q] == ' ' || buffer[q] == '\t')) q--
        if (q == p - 1 || q < 0) return false
        return buffer[q] == ':' || (buffer[q] == '=' && q > 0 && buffer[q - 1] == ':')
    }

    /**
     * An unquoted scalar: to whitespace, `,`, `}`, `]`, or a `)` it did not open. A `$path` in it is read whole, a key
     * in backticks included; one standing alone is a substitution.
     */
    private fun scalar(p: Int) {
        var q = p
        var parens = 0
        loop@ while (q < end) {
            when (buffer[q]) {
                ',', '}', ']' -> break@loop
                ')' -> if (parens == 0) break@loop else {
                    parens--
                    q++
                }
                '(' -> {
                    parens++
                    q++
                }
                // `${`, and `{$` or `{#` past the start: braces outside quotes open nothing, and cfg-psi reads them
                // as text up to the `}` closing them on their line
                '$' -> q = if (at(q + 1, '{')) pastBraces(q) else maxOf(Interpolation.wholeSubstitution(buffer, q, end), q + 1)
                '{' -> q = if (q > p && (at(q + 1, '$') || at(q + 1, '#'))) pastBraces(q) else q + 1
                else -> if (isWhitespace(buffer[q])) break@loop else q++
            }
        }
        if (q == p) q = p + 1
        val whole = Interpolation.wholeSubstitution(buffer, p, q)
        when {
            whole == q -> token(T.SUBSTITUTION, q)
            // `$a*`: the star after a substitution makes it an injection
            whole == q - 1 && buffer[q - 1] == '*' -> token(T.SUBSTITUTION, q - 1)
            q - p == 4 && buffer.subSequence(p, q).toString() == "null" -> token(T.NULL, q)
            else -> token(T.SCALAR, q)
        }
    }

    /** After `${`, `{$` or `{#` at `p` in an unquoted scalar: past the `}` closing it on its line, or past the two. */
    private fun pastBraces(p: Int): Int {
        val close = Scan.closing(buffer, p + 2, end)
        return if (close >= 0) close + 1 else p + 2
    }

    companion object {
        const val INITIAL = 0
        const val IN_KEY_PATH = 1

        private fun isWhitespace(c: Char): Boolean = Scan.isWhitespace(c)

        private fun isKeyStart(c: Char): Boolean = Scan.isKeyStart(c)
    }
}
