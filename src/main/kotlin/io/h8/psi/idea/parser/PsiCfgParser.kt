package io.h8.psi.idea.parser

import com.intellij.lang.ASTNode
import com.intellij.lang.PsiBuilder
import com.intellij.lang.PsiParser
import com.intellij.psi.tree.IElementType
import io.h8.psi.idea.lexer.PsiCfgTokenTypes as T
import io.h8.psi.idea.parser.PsiCfgElementTypes as E

/**
 * The parser of the editor: it builds the tree that structure, folding and navigation read, and reports nothing. Any
 * input gives a tree, what it cannot place left as tokens where they stand; cfg-psi reports the errors.
 *
 * Indentation is read as cfg-psi reads it (format.md §4): at the top level and inside `{…}`, never inside `[…]` or a
 * directive's `(…)`; a `key:` ending its line opens a block of the lines indented deeper, holding fields, `- `
 * elements or one value; a line starting further left ends it, and a `}` ends every block opened inside its own.
 */
class PsiCfgParser : PsiParser {
    override fun parse(root: IElementType, builder: PsiBuilder): ASTNode {
        val marker = builder.mark()
        Parsing(builder).document()
        marker.done(root)
        return builder.treeBuilt
    }
}

private class Parsing(private val b: PsiBuilder) {
    private val text: CharSequence = b.originalText

    /** Where the items of a block end: at its `}`, at a line starting left of its width, or at the end of the source. */
    private sealed interface Region

    private object Top : Region

    private object Braced : Region

    private class Indented(val width: Int) : Region

    fun document() {
        items(Top)
        while (!b.eof()) b.advanceLexer()
    }

    private val token: IElementType? get() = b.tokenType

    /**
     * The column the current token's item starts at, from 0: that of the first doc comment before the token on its
     * line, if there is one, and of the token otherwise. Any other comment is part of the indentation.
     */
    private fun column(): Int {
        val offset = itemStart()
        var p = offset
        while (p > 0 && text[p - 1] != '\n' && text[p - 1] != '\r') p--
        return offset - p
    }

    private fun itemStart(): Int {
        var start = b.currentOffset
        var i = -1
        while (true) {
            val type = b.rawLookup(i) ?: return start
            if (type == T.WHITE_SPACE) {
                if (breaksLine(i)) return start
            } else if (type == T.DOC_COMMENT) start = b.rawTokenTypeStart(i)
            else if (!T.COMMENTS.contains(type)) return start
            i--
        }
    }

    /** Whether the whitespace `i` tokens from the current one holds a newline. */
    private fun breaksLine(i: Int): Boolean =
        (b.rawTokenTypeStart(i) until b.rawTokenTypeStart(i + 1)).any { text[it] == '\n' || text[it] == '\r' }

    /** Whether the current token starts its line: a newline outside comments between it and the token before it. */
    private fun atLineStart(): Boolean {
        var i = -1
        while (true) {
            val type = b.rawLookup(i) ?: return true
            if (type == T.WHITE_SPACE) {
                if (breaksLine(i)) return true
            } else if (!T.COMMENTS.contains(type)) return false
            i--
        }
    }

    private fun ends(region: Region): Boolean {
        if (b.eof()) return true
        return when (region) {
            Top -> false
            Braced -> token == T.RBRACE
            is Indented ->
                token == T.RBRACE || token == T.RBRACKET || token == T.RPAREN ||
                    (atLineStart() && column() < region.width)
        }
    }

    /** The fields, injections and other items of a block, up to where `region` ends. */
    private fun items(region: Region) {
        while (!ends(region)) {
            val before = b.currentOffset
            when (token) {
                T.COMMA -> b.advanceLexer()
                T.RBRACE, T.RBRACKET, T.RPAREN -> b.advanceLexer()
                T.KEY, T.QUOTED_KEY -> field()
                T.DASH -> indentedSequence(column())
                else -> if (!value()) b.advanceLexer()
            }
            if (b.currentOffset == before && !b.eof()) b.advanceLexer()
        }
    }

    private fun field() {
        val field = b.mark()
        val keyColumn = column()
        keyPath()
        when (token) {
            T.COLON, T.REPLACE -> {
                b.advanceLexer()
                fieldValue(keyColumn)
            }
            T.LBRACE -> map()
            T.TAG, T.SECRET -> fieldValue(keyColumn)
            else -> {}
        }
        field.done(E.FIELD)
    }

    private fun keyPath() {
        val path = b.mark()
        key()
        while (token == T.DOT) {
            b.advanceLexer()
            if (token == T.KEY || token == T.QUOTED_KEY) key() else break
        }
        path.done(E.KEY_PATH)
    }

    private fun key() {
        val key = b.mark()
        b.advanceLexer()
        key.done(E.KEY)
    }

    /** A tag or the mark of a secret, written before a value or last on the line of a block's key or `- `. */
    private fun marked(): Boolean = token == T.TAG || token == T.SECRET

    /** What follows a `:`: a tag and a mark, then a value on the same line, or a block indented deeper than the key below it. */
    private fun fieldValue(keyColumn: Int) {
        while (marked() && !atLineStart()) b.advanceLexer()
        if (b.eof()) return
        if (atLineStart()) {
            val column = column()
            if (column > keyColumn && !closes()) indentedBlock(column)
        } else value()
    }

    private fun closes(): Boolean = token == T.RBRACE || token == T.RBRACKET || token == T.RPAREN

    /** A block opened by indentation at `width`: `- ` elements, fields, or one value. */
    private fun indentedBlock(width: Int) {
        when {
            token == T.DASH -> indentedSequence(width)
            token == T.KEY || token == T.QUOTED_KEY -> indentedMap(width)
            isInjection() && nextLineContinues(width) -> indentedMap(width)
            else -> value()
        }
    }

    private fun indentedMap(width: Int) {
        val map = b.mark()
        items(Indented(width))
        map.done(E.MAP)
    }

    /** Whether the current token is a substitution or a directive followed by `*`, after a mark if any: `!$a*`. */
    private fun isInjection(): Boolean {
        val probe = b.mark()
        while (marked()) b.advanceLexer()
        if (token != T.SUBSTITUTION && token != T.DIRECTIVE) {
            probe.rollbackTo()
            return false
        }
        b.advanceLexer()
        if (token == T.LPAREN) {
            var depth = 0
            while (!b.eof()) {
                if (token == T.LPAREN) depth++
                if (token == T.RPAREN && --depth == 0) {
                    b.advanceLexer()
                    break
                }
                b.advanceLexer()
            }
        }
        val star = token == T.STAR
        probe.rollbackTo()
        return star
    }

    /** Whether, past the current line, another line of the block at `width` follows: two items make a map. */
    private fun nextLineContinues(width: Int): Boolean {
        val probe = b.mark()
        b.advanceLexer()
        while (!b.eof() && !atLineStart()) b.advanceLexer()
        val continues = !b.eof() && column() == width && !closes()
        probe.rollbackTo()
        return continues
    }

    /** `- ` elements, each starting a line at `width`; the first may stand after another `- `. */
    private fun indentedSequence(width: Int) {
        val sequence = b.mark()
        var first = true
        while (token == T.DASH && (first || (atLineStart() && column() == width))) {
            element()
            first = false
        }
        sequence.done(E.SEQUENCE)
    }

    private fun element() {
        val element = b.mark()
        val dashColumn = column()
        b.advanceLexer()
        while (marked() && !atLineStart()) b.advanceLexer()
        when {
            b.eof() -> {}
            atLineStart() -> {
                val column = column()
                if (column > dashColumn && !closes()) indentedBlock(column)
            }
            token == T.DASH -> indentedSequence(column())
            token == T.KEY || token == T.QUOTED_KEY -> indentedMap(column())
            else -> value()
        }
        element.done(E.ELEMENT)
    }

    /** A value with its tag and mark; false, nothing consumed but those, if none starts here. */
    private fun value(): Boolean {
        while (marked()) b.advanceLexer()
        when (token) {
            T.LBRACE -> map()
            T.LBRACKET -> sequence()
            T.SCALAR, T.NULL, T.STRING, T.RAW_STRING, T.TEXT_BLOCK, T.RAW_TEXT_BLOCK -> leaf(E.SCALAR)
            T.SUBSTITUTION -> injectable(leaf(E.SUBSTITUTION))
            T.DIRECTIVE -> injectable(directive())
            T.KEY, T.QUOTED_KEY -> field()
            else -> return false
        }
        return true
    }

    private fun leaf(type: IElementType): PsiBuilder.Marker {
        val marker = b.mark()
        b.advanceLexer()
        marker.done(type)
        return marker
    }

    /** A substitution or a directive, which a `*` right after it makes an injection. */
    private fun injectable(done: PsiBuilder.Marker) {
        if (token == T.STAR) {
            val injection = done.precede()
            b.advanceLexer()
            injection.done(E.INJECTION)
        }
    }

    private fun map() {
        val map = b.mark()
        b.advanceLexer()
        items(Braced)
        if (token == T.RBRACE) b.advanceLexer()
        map.done(E.MAP)
    }

    private fun sequence() {
        val sequence = b.mark()
        b.advanceLexer()
        while (!b.eof() && token != T.RBRACKET && token != T.RBRACE && token != T.RPAREN) {
            val before = b.currentOffset
            when (token) {
                T.COMMA -> b.advanceLexer()
                T.DASH -> b.advanceLexer()
                else -> if (!value()) b.advanceLexer()
            }
            if (b.currentOffset == before && !b.eof()) b.advanceLexer()
        }
        if (token == T.RBRACKET) b.advanceLexer()
        sequence.done(E.SEQUENCE)
    }

    private fun directive(): PsiBuilder.Marker {
        val directive = b.mark()
        b.advanceLexer()
        if (token == T.LPAREN && !atLineStart()) arguments()
        directive.done(E.DIRECTIVE)
        return directive
    }

    /**
     * A directive's arguments: each `name: value`, `name { … }` or a value alone, a value being anything a field can
     * hold; indentation means nothing here, but inside a `{` an argument opens it does as anywhere.
     */
    private fun arguments() {
        val arguments = b.mark()
        b.advanceLexer()
        while (!b.eof() && token != T.RPAREN && token != T.RBRACE && token != T.RBRACKET) {
            val before = b.currentOffset
            when (token) {
                T.COMMA, T.DASH -> b.advanceLexer()
                T.KEY, T.QUOTED_KEY -> {
                    val argument = b.mark()
                    key()
                    when (token) {
                        T.COLON, T.REPLACE -> {
                            b.advanceLexer()
                            value()
                        }
                        T.LBRACE -> map()
                        else -> {}
                    }
                    argument.done(E.ARGUMENT)
                }
                else -> {
                    val argument = b.mark()
                    if (value()) argument.done(E.ARGUMENT) else argument.drop()
                }
            }
            if (b.currentOffset == before && !b.eof()) b.advanceLexer()
        }
        if (token == T.RPAREN) b.advanceLexer()
        arguments.done(E.ARGUMENTS)
    }
}
