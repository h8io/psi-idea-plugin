package io.h8.psi.idea.parser

import com.intellij.lang.ASTNode
import com.intellij.lang.ParserDefinition
import com.intellij.lang.PsiParser
import com.intellij.lexer.Lexer
import com.intellij.openapi.project.Project
import com.intellij.psi.FileViewProvider
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.tree.IFileElementType
import com.intellij.psi.tree.TokenSet
import io.h8.psi.idea.lexer.PsiCfgLexer
import io.h8.psi.idea.lexer.PsiCfgTokenTypes
import io.h8.psi.idea.psi.PsiCfgArgument
import io.h8.psi.idea.psi.PsiCfgDirective
import io.h8.psi.idea.psi.PsiCfgElement
import io.h8.psi.idea.psi.PsiCfgField
import io.h8.psi.idea.psi.PsiCfgFile
import io.h8.psi.idea.psi.PsiCfgInjection
import io.h8.psi.idea.psi.PsiCfgKey
import io.h8.psi.idea.psi.PsiCfgKeyPath
import io.h8.psi.idea.psi.PsiCfgMap
import io.h8.psi.idea.psi.PsiCfgScalar
import io.h8.psi.idea.psi.PsiCfgSequence
import io.h8.psi.idea.psi.PsiCfgSubstitution
import com.intellij.extapi.psi.ASTWrapperPsiElement
import io.h8.psi.idea.parser.PsiCfgElementTypes as E

class PsiCfgParserDefinition : ParserDefinition {
    override fun createLexer(project: Project?): Lexer = PsiCfgLexer()

    override fun createParser(project: Project?): PsiParser = PsiCfgParser()

    override fun getFileNodeType(): IFileElementType = E.FILE

    override fun getWhitespaceTokens(): TokenSet = PsiCfgTokenTypes.WHITESPACES

    override fun getCommentTokens(): TokenSet = PsiCfgTokenTypes.COMMENTS

    override fun getStringLiteralElements(): TokenSet = PsiCfgTokenTypes.STRINGS

    override fun createFile(viewProvider: FileViewProvider): PsiFile = PsiCfgFile(viewProvider)

    override fun createElement(node: ASTNode): PsiElement =
        when (node.elementType) {
            E.FIELD -> PsiCfgField(node)
            E.KEY_PATH -> PsiCfgKeyPath(node)
            E.KEY -> PsiCfgKey(node)
            E.MAP -> PsiCfgMap(node)
            E.SEQUENCE -> PsiCfgSequence(node)
            E.ELEMENT -> PsiCfgElement(node)
            E.SCALAR -> PsiCfgScalar(node)
            E.SUBSTITUTION -> PsiCfgSubstitution(node)
            E.INJECTION -> PsiCfgInjection(node)
            E.DIRECTIVE -> PsiCfgDirective(node)
            E.ARGUMENT -> PsiCfgArgument(node)
            else -> ASTWrapperPsiElement(node)
        }
}
