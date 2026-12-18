package io.h8.psi.idea.highlight

import com.intellij.openapi.editor.DefaultLanguageHighlighterColors as D
import com.intellij.openapi.editor.HighlighterColors
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.editor.colors.TextAttributesKey.createTextAttributesKey

/** The colours of Psi, each falling back to the scheme's colour for its kind of token. */
object PsiCfgColors {
    @JvmField val KEY = createTextAttributesKey("PSI_KEY", D.INSTANCE_FIELD)
    @JvmField val SCALAR = createTextAttributesKey("PSI_SCALAR", D.IDENTIFIER)
    @JvmField val STRING = createTextAttributesKey("PSI_STRING", D.STRING)
    /** A literal, as a number is, which Psi does not colour: CONSTANT is the key's colour in italics, KEYWORD a directive's. */
    @JvmField val NULL = createTextAttributesKey("PSI_NULL", D.NUMBER)
    @JvmField val TAG = createTextAttributesKey("PSI_TAG", D.METADATA)
    /** The `!` that marks a secret: a mark on a value, as a tag is. */
    @JvmField val SECRET = createTextAttributesKey("PSI_SECRET", D.METADATA)
    // The keys below fall back to colours the bundled schemes give a foreground (the classic Default aside, for the
    // formatter): TEMPLATE_LANGUAGE_COLOR and PREDEFINED_SYMBOL, the obvious ones, are a faint background and an italic
    // there, the text left plain.
    @JvmField val DIRECTIVE = createTextAttributesKey("PSI_DIRECTIVE", D.KEYWORD)
    /**
     * What a substitution is written with, `$`, `{$`, `?`, `;`, `}`, and the braces of a call in quotes; its path, its
     * formatter and the call's directive and arguments have their own.
     */
    @JvmField val SUBSTITUTION = createTextAttributesKey("PSI_SUBSTITUTION", D.KEYWORD)
    /** A key of a substitution's path, a key as much as the one it refers to. */
    @JvmField val SUBSTITUTION_PATH = createTextAttributesKey("PSI_SUBSTITUTION_PATH", KEY)
    /** A formatter's name: called, but FUNCTION_CALL is the plain text in every bundled scheme, so a declaration's colour. */
    @JvmField val FORMATTER = createTextAttributesKey("PSI_FORMATTER", D.FUNCTION_DECLARATION)
    /** The `*` that spreads a substitution or a directive among fields or elements. */
    @JvmField val SPREAD = createTextAttributesKey("PSI_SPREAD", D.KEYWORD)
    @JvmField val MARKER = createTextAttributesKey("PSI_MARKER", D.METADATA)
    @JvmField val ESCAPE = createTextAttributesKey("PSI_ESCAPE", D.VALID_STRING_ESCAPE)
    @JvmField val OPERATOR = createTextAttributesKey("PSI_OPERATOR", D.OPERATION_SIGN)
    @JvmField val DOT = createTextAttributesKey("PSI_DOT", D.DOT)
    @JvmField val COMMA = createTextAttributesKey("PSI_COMMA", D.COMMA)
    @JvmField val BRACES = createTextAttributesKey("PSI_BRACES", D.BRACES)
    @JvmField val BRACKETS = createTextAttributesKey("PSI_BRACKETS", D.BRACKETS)
    @JvmField val PARENTHESES = createTextAttributesKey("PSI_PARENTHESES", D.PARENTHESES)
    @JvmField val LINE_COMMENT = createTextAttributesKey("PSI_LINE_COMMENT", D.LINE_COMMENT)
    @JvmField val BLOCK_COMMENT = createTextAttributesKey("PSI_BLOCK_COMMENT", D.BLOCK_COMMENT)
    @JvmField val DOC_COMMENT = createTextAttributesKey("PSI_DOC_COMMENT", D.DOC_COMMENT)
    @JvmField val BAD_CHARACTER = createTextAttributesKey("PSI_BAD_CHARACTER", HighlighterColors.BAD_CHARACTER)
}
