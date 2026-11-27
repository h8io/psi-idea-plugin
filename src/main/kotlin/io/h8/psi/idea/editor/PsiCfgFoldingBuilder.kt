package io.h8.psi.idea.editor

import com.intellij.lang.ASTNode
import com.intellij.lang.folding.FoldingBuilderEx
import com.intellij.lang.folding.FoldingDescriptor
import com.intellij.openapi.editor.Document
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import io.h8.psi.idea.lexer.PsiCfgTokenTypes as T
import io.h8.psi.idea.psi.PsiCfgMap
import io.h8.psi.idea.psi.PsiCfgSequence

/**
 * Folds what spans lines: a map or a sequence, in braces or opened by indentation, a block string, a comment. A block
 * opened by indentation folds from the end of the line that opens it, so the key stays in sight.
 */
class PsiCfgFoldingBuilder : FoldingBuilderEx(), DumbAware {
    override fun buildFoldRegions(root: PsiElement, document: Document, quick: Boolean): Array<FoldingDescriptor> {
        val descriptors = mutableListOf<FoldingDescriptor>()
        fun add(node: ASTNode, range: TextRange) {
            if (range.length > 1 && document.getLineNumber(range.startOffset) < document.getLineNumber(range.endOffset))
                descriptors += FoldingDescriptor(node, range)
        }
        for (element in PsiTreeUtil.findChildrenOfAnyType(root, PsiCfgMap::class.java, PsiCfgSequence::class.java)) {
            val braced = (element as? PsiCfgMap)?.braced ?: (element as PsiCfgSequence).bracketed
            if (braced) add(element.node, element.textRange)
            else {
                // a block that starts its line folds from what opens it, its key's `:` or a `-`; a map after `- `
                // from the end of its first line, the element's marker and first field left in sight
                val start = element.textRange.startOffset
                val line = document.getLineNumber(start)
                val startsLine = document.charsSequence.subSequence(document.getLineStartOffset(line), start).isBlank()
                val opener = if (startsLine) PsiTreeUtil.prevLeaf(element, true)?.let { skipBlank(it) } else null
                val from = opener?.textRange?.endOffset ?: document.getLineEndOffset(line)
                add(element.node, TextRange(from, maxOf(from, element.textRange.endOffset)))
            }
        }
        var node: ASTNode? = root.node.firstChildNode
        val stack = ArrayDeque<ASTNode>()
        while (node != null || stack.isNotEmpty()) {
            if (node == null) node = stack.removeLast().treeNext
            if (node == null) continue
            val type = node.elementType
            if (type == T.TEXT_BLOCK || type == T.RAW_TEXT_BLOCK || type == T.BLOCK_COMMENT || type == T.DOC_COMMENT)
                add(node, node.textRange)
            if (node.firstChildNode != null) {
                stack.addLast(node)
                node = node.firstChildNode
            } else node = node.treeNext
        }
        return descriptors.toTypedArray()
    }

    private fun skipBlank(leaf: PsiElement): PsiElement? {
        var current: PsiElement? = leaf
        while (current != null &&
            (current.node.elementType == T.WHITE_SPACE || T.COMMENTS.contains(current.node.elementType))
        ) current = PsiTreeUtil.prevLeaf(current, true)
        return current
    }

    override fun getPlaceholderText(node: ASTNode): String =
        when (node.elementType) {
            T.TEXT_BLOCK -> "\"\"\"…\"\"\""
            T.RAW_TEXT_BLOCK -> "'''…'''"
            T.BLOCK_COMMENT -> "/*…*/"
            T.DOC_COMMENT -> "/**…*/"
            else -> {
                val psi = node.psi
                when {
                    psi is PsiCfgMap && psi.braced -> "{…}"
                    psi is PsiCfgSequence && psi.bracketed -> "[…]"
                    else -> " …"
                }
            }
        }

    override fun isCollapsedByDefault(node: ASTNode): Boolean = false
}
