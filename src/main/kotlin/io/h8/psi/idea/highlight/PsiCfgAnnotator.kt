package io.h8.psi.idea.highlight

import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.Annotator
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.impl.source.tree.LeafPsiElement
import io.h8.psi.idea.lexer.Interpolation
import io.h8.psi.idea.lexer.PsiCfgTokenTypes as T

/** What a token holds inside it: the substitutions in a scalar, the escapes in quotes, a block's markers. */
class PsiCfgAnnotator : Annotator {
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        if (element !is LeafPsiElement) return
        val type = element.elementType
        val text = element.text
        val start = element.textRange.startOffset
        fun paint(range: TextRange, key: TextAttributesKey) =
            holder.newSilentAnnotation(HighlightSeverity.INFORMATION).range(range.shiftRight(start))
                .textAttributes(key).create()
        if (type == T.TEXT_BLOCK || type == T.RAW_TEXT_BLOCK) Interpolation.markers(text)?.let { paint(it, PsiCfgColors.MARKER) }
        if (type != T.SUBSTITUTION) for (s in Interpolation.find(text, type)) paint(s.range, PsiCfgColors.SUBSTITUTION)
        val markers = if (type == T.TEXT_BLOCK) Interpolation.markers(text) else null
        for (escape in Interpolation.escapes(text, type)) {
            if (markers == null || !markers.intersects(escape)) paint(escape, PsiCfgColors.ESCAPE)
        }
    }
}
