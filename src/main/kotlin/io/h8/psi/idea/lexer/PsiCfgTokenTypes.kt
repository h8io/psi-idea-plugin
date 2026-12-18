package io.h8.psi.idea.lexer

import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.TokenSet
import io.h8.psi.idea.PsiCfgLanguage

class PsiCfgTokenType(debugName: String) : IElementType(debugName, PsiCfgLanguage) {
    override fun toString(): String = "PsiCfgTokenType." + super.toString()
}

object PsiCfgTokenTypes {
    /** A bare key, in a field, a dotted key or a directive's named argument. */
    @JvmField val KEY = PsiCfgTokenType("KEY")

    /** A key in backticks. */
    @JvmField val QUOTED_KEY = PsiCfgTokenType("QUOTED_KEY")

    /** The `.` of a dotted key. */
    @JvmField val DOT = PsiCfgTokenType("DOT")
    @JvmField val COLON = PsiCfgTokenType("COLON")

    /** `:=`, the replacing form of `:`. */
    @JvmField val REPLACE = PsiCfgTokenType("REPLACE")
    @JvmField val LBRACE = PsiCfgTokenType("LBRACE")
    @JvmField val RBRACE = PsiCfgTokenType("RBRACE")
    @JvmField val LBRACKET = PsiCfgTokenType("LBRACKET")
    @JvmField val RBRACKET = PsiCfgTokenType("RBRACKET")
    @JvmField val LPAREN = PsiCfgTokenType("LPAREN")
    @JvmField val RPAREN = PsiCfgTokenType("RPAREN")
    @JvmField val COMMA = PsiCfgTokenType("COMMA")

    /** The `*` that makes a substitution or a directive an injection. */
    @JvmField val STAR = PsiCfgTokenType("STAR")

    /** The `- ` of a sequence element. */
    @JvmField val DASH = PsiCfgTokenType("DASH")

    /** `@name`, the name included. */
    @JvmField val TAG = PsiCfgTokenType("TAG")

    /** `!`, the mark of a secret, before what it marks: a quoted string, a substitution, a call, a block or a sequence. */
    @JvmField val SECRET = PsiCfgTokenType("SECRET")

    /** `#name`, the name included; its arguments follow as tokens of their own. */
    @JvmField val DIRECTIVE = PsiCfgTokenType("DIRECTIVE")

    /** An unquoted scalar, which may hold substitutions: `jdbc:$host/db`. */
    @JvmField val SCALAR = PsiCfgTokenType("SCALAR")

    /** `null` in value position, the one reserved word. */
    @JvmField val NULL = PsiCfgTokenType("NULL")

    /** A substitution standing alone as a value: `$a.b`, `$?a`, `$.x`. */
    @JvmField val SUBSTITUTION = PsiCfgTokenType("SUBSTITUTION")

    /** `"…"`, one line, with escapes, substitutions `{$…}` and calls `{#…}`. */
    @JvmField val STRING = PsiCfgTokenType("STRING")

    /** `'…'`, one line, raw. */
    @JvmField val RAW_STRING = PsiCfgTokenType("RAW_STRING")

    /** `"""…"""`, a block, its markers and its closing delimiter included. */
    @JvmField val TEXT_BLOCK = PsiCfgTokenType("TEXT_BLOCK")

    /** `'''…'''`, a raw block. */
    @JvmField val RAW_TEXT_BLOCK = PsiCfgTokenType("RAW_TEXT_BLOCK")

    @JvmField val LINE_COMMENT = PsiCfgTokenType("LINE_COMMENT")

    /** `/* … */`, nested ones included. */
    @JvmField val BLOCK_COMMENT = PsiCfgTokenType("BLOCK_COMMENT")

    /** `/** … */`, reserved for documentation. */
    @JvmField val DOC_COMMENT = PsiCfgTokenType("DOC_COMMENT")

    @JvmField val WHITE_SPACE: IElementType = TokenType.WHITE_SPACE
    @JvmField val BAD_CHARACTER: IElementType = TokenType.BAD_CHARACTER

    @JvmField val COMMENTS = TokenSet.create(LINE_COMMENT, BLOCK_COMMENT, DOC_COMMENT)
    @JvmField val WHITESPACES = TokenSet.create(WHITE_SPACE)
    @JvmField val STRINGS = TokenSet.create(STRING, RAW_STRING, TEXT_BLOCK, RAW_TEXT_BLOCK)
    @JvmField val KEYS = TokenSet.create(KEY, QUOTED_KEY)
    @JvmField val SCALARS = TokenSet.create(SCALAR, NULL, STRING, RAW_STRING, TEXT_BLOCK, RAW_TEXT_BLOCK)

    /** Tokens whose text may hold substitutions. */
    @JvmField val INTERPOLATED = TokenSet.create(SCALAR, STRING, TEXT_BLOCK, SUBSTITUTION)
}
