package io.h8.psi.idea.highlight

import com.intellij.lexer.Lexer
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.fileTypes.SyntaxHighlighter
import com.intellij.openapi.fileTypes.SyntaxHighlighterBase
import com.intellij.openapi.fileTypes.SyntaxHighlighterFactory
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.tree.IElementType
import io.h8.psi.idea.lexer.PsiCfgLexer
import io.h8.psi.idea.lexer.PsiCfgTokenTypes as T

class PsiCfgSyntaxHighlighter : SyntaxHighlighterBase() {
    override fun getHighlightingLexer(): Lexer = PsiCfgLexer()

    override fun getTokenHighlights(tokenType: IElementType): Array<TextAttributesKey> =
        pack(ATTRIBUTES[tokenType])

    companion object {
        /** The colour of a token of type `type`, if it has one. */
        fun colour(type: IElementType): TextAttributesKey? = ATTRIBUTES[type]

        private val ATTRIBUTES: Map<IElementType, TextAttributesKey> = mapOf(
            T.KEY to PsiCfgColors.KEY,
            T.QUOTED_KEY to PsiCfgColors.KEY,
            T.SCALAR to PsiCfgColors.SCALAR,
            T.NULL to PsiCfgColors.NULL,
            T.STRING to PsiCfgColors.STRING,
            T.RAW_STRING to PsiCfgColors.STRING,
            T.TEXT_BLOCK to PsiCfgColors.STRING,
            T.RAW_TEXT_BLOCK to PsiCfgColors.STRING,
            T.SUBSTITUTION to PsiCfgColors.SUBSTITUTION,
            T.TAG to PsiCfgColors.TAG,
            T.SECRET to PsiCfgColors.SECRET,
            T.DIRECTIVE to PsiCfgColors.DIRECTIVE,
            T.COLON to PsiCfgColors.OPERATOR,
            T.REPLACE to PsiCfgColors.OPERATOR,
            T.STAR to PsiCfgColors.SPREAD,
            T.DASH to PsiCfgColors.OPERATOR,
            T.DOT to PsiCfgColors.DOT,
            T.COMMA to PsiCfgColors.COMMA,
            T.LBRACE to PsiCfgColors.BRACES,
            T.RBRACE to PsiCfgColors.BRACES,
            T.LBRACKET to PsiCfgColors.BRACKETS,
            T.RBRACKET to PsiCfgColors.BRACKETS,
            T.LPAREN to PsiCfgColors.PARENTHESES,
            T.RPAREN to PsiCfgColors.PARENTHESES,
            T.LINE_COMMENT to PsiCfgColors.LINE_COMMENT,
            T.BLOCK_COMMENT to PsiCfgColors.BLOCK_COMMENT,
            T.DOC_COMMENT to PsiCfgColors.DOC_COMMENT,
            T.BAD_CHARACTER to PsiCfgColors.BAD_CHARACTER,
        )
    }
}

class PsiCfgSyntaxHighlighterFactory : SyntaxHighlighterFactory() {
    override fun getSyntaxHighlighter(project: Project?, virtualFile: VirtualFile?): SyntaxHighlighter =
        PsiCfgSyntaxHighlighter()
}
