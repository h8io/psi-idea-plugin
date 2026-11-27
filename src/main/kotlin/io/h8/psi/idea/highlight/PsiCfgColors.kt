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
    @JvmField val NULL = createTextAttributesKey("PSI_NULL", D.KEYWORD)
    @JvmField val TAG = createTextAttributesKey("PSI_TAG", D.METADATA)
    @JvmField val DIRECTIVE = createTextAttributesKey("PSI_DIRECTIVE", D.PREDEFINED_SYMBOL)
    @JvmField val SUBSTITUTION = createTextAttributesKey("PSI_SUBSTITUTION", D.TEMPLATE_LANGUAGE_COLOR)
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
