package io.h8.psi.idea.highlight

import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.Annotator
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.impl.source.tree.LeafPsiElement
import io.h8.psi.idea.lexer.Interpolation
import io.h8.psi.idea.lexer.Scan
import io.h8.psi.idea.lexer.Substitution
import io.h8.psi.idea.lexer.PsiCfgTokenTypes as T

/** What a token holds inside it: the parts of its substitutions, the escapes in quotes, a block's markers. */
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
        for (s in Interpolation.find(text, type)) for ((range, key) in parts(text, s)) paint(range, key)
        val markers = if (type == T.TEXT_BLOCK) Interpolation.markers(text) else null
        for (escape in Interpolation.escapes(text, type)) {
            if (markers == null || !markers.intersects(escape)) paint(escape, PsiCfgColors.ESCAPE)
        }
    }

    companion object {
        /**
         * A substitution cut into ranges that do not overlap, each with its colour: the keys of its path, the dots
         * between them, the formatter's name and the strings among its arguments; the rest is what it is written with.
         */
        fun parts(text: CharSequence, s: Substitution): List<Pair<TextRange, TextAttributesKey>> {
            val own = mutableListOf<Pair<TextRange, TextAttributesKey>>()
            s.path.forEachIndexed { i, step ->
                if (i > 0) {
                    val dot = s.path[i - 1].range.endOffset
                    if (dot < step.range.startOffset && text[dot] == '.') own += TextRange(dot, dot + 1) to PsiCfgColors.DOT
                }
                own += step.range to PsiCfgColors.SUBSTITUTION_PATH
            }
            s.formatter?.let { formatter ->
                own += formatter to PsiCfgColors.FORMATTER
                val end = s.range.endOffset
                var q = formatter.endOffset
                while (q < end) {
                    val e = when (text[q]) {
                        '"' -> Scan.string(text, q + 1, end)
                        '\'' -> Scan.rawString(text, q + 1, end)
                        else -> -1
                    }
                    if (e > q) {
                        own += TextRange(q, e) to PsiCfgColors.STRING
                        q = e
                    } else q++
                }
            }
            val parts = mutableListOf<Pair<TextRange, TextAttributesKey>>()
            var p = s.range.startOffset
            for (part in own) {
                if (p < part.first.startOffset) parts += TextRange(p, part.first.startOffset) to PsiCfgColors.SUBSTITUTION
                parts += part
                p = part.first.endOffset
            }
            if (p < s.range.endOffset) parts += TextRange(p, s.range.endOffset) to PsiCfgColors.SUBSTITUTION
            return parts
        }
    }
}
