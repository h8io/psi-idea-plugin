package io.h8.psi.idea.highlight

import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.Annotator
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.impl.source.tree.LeafPsiElement
import com.intellij.psi.tree.IElementType
import io.h8.psi.idea.lexer.Call
import io.h8.psi.idea.lexer.Interpolation
import io.h8.psi.idea.lexer.Scan
import io.h8.psi.idea.lexer.Substitution
import io.h8.psi.idea.lexer.PsiCfgTokenTypes as T

/**
 * What a token holds inside it: the parts of its substitutions and of its calls, the escapes in quotes, a block's
 * markers and formatter. A call's arguments are tokens of their own, coloured as outside quotes, and what they hold in
 * turn.
 */
class PsiCfgAnnotator : Annotator {
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        if (element !is LeafPsiElement) return
        val start = element.textRange.startOffset
        for ((range, key) in parts(element.text, element.elementType, null)) {
            holder.newSilentAnnotation(HighlightSeverity.INFORMATION).range(range.shiftRight(start))
                .textAttributes(key).create()
        }
    }

    companion object {
        private typealias Part = Pair<TextRange, TextAttributesKey>

        /**
         * The parts of a token of type `type` that have colours of their own, ranges that do not overlap, in order; the
         * rest of it painted `base`, when given, for a token the lexer did not colour, one inside a call's arguments.
         */
        fun parts(text: CharSequence, type: IElementType, base: TextAttributesKey?): List<Part> {
            val own = mutableListOf<Part>()
            if (type == T.TEXT_BLOCK || type == T.RAW_TEXT_BLOCK) {
                val opening = Interpolation.opening(text)
                opening.markers?.let { own += it to PsiCfgColors.MARKER }
                opening.formatter?.let { range ->
                    own += filled(formatter(text, opening.links, range.endOffset), range, PsiCfgColors.MARKER)
                }
            }
            for (s in Interpolation.find(text, type, nested = false)) own += parts(text, s)
            for (call in Interpolation.calls(text, type)) own += parts(text, call)
            for (escape in Interpolation.escapes(text, type)) {
                if (own.none { it.first.intersectsStrict(escape) }) own += escape to PsiCfgColors.ESCAPE
            }
            own.sortBy { it.first.startOffset }
            return if (base == null) own else filled(own, TextRange(0, text.length), base)
        }

        /** `parts` within `range`, the gaps between them painted `key`. */
        private fun filled(parts: List<Part>, range: TextRange, key: TextAttributesKey): List<Part> {
            val all = mutableListOf<Part>()
            var p = range.startOffset
            for (part in parts) {
                if (p < part.first.startOffset) all += TextRange(p, part.first.startOffset) to key
                all += part
                p = part.first.endOffset
            }
            if (p < range.endOffset) all += TextRange(p, range.endOffset) to key
            return all
        }

        /**
         * A substitution cut into ranges that do not overlap, each with its colour: the keys of its path, the dots
         * between them, the formatter's name and the strings among its arguments; the rest is what it is written with.
         */
        fun parts(text: CharSequence, s: Substitution): List<Part> {
            val own = mutableListOf<Part>()
            s.path.forEachIndexed { i, step ->
                if (i > 0) {
                    val dot = s.path[i - 1].range.endOffset
                    if (dot < step.range.startOffset && text[dot] == '.') own += TextRange(dot, dot + 1) to PsiCfgColors.DOT
                }
                own += step.range to PsiCfgColors.SUBSTITUTION_PATH
            }
            own += formatter(text, s.formatter, s.range.endOffset)
            return filled(own, s.range, PsiCfgColors.SUBSTITUTION)
        }

        /** A call in quotes: `#name` a directive's colour, its arguments as tokens, its formatter as a substitution's. */
        fun parts(text: CharSequence, call: Call): List<Part> {
            val own = mutableListOf<Part>(call.directive to PsiCfgColors.DIRECTIVE)
            call.arguments?.let { arguments ->
                Interpolation.inside(text, arguments) { token, type, at ->
                    val key = PsiCfgSyntaxHighlighter.colour(type)
                    if (key != null) own += parts(token, type, key).map { it.first.shiftRight(at) to it.second }
                }
            }
            own += formatter(text, call.formatter, call.range.endOffset)
            return filled(own, call.range, PsiCfgColors.SUBSTITUTION)
        }

        /** The names of a formatter's links, and the strings among their arguments up to `end`. */
        private fun formatter(text: CharSequence, links: List<TextRange>, end: Int): List<Part> {
            val own = mutableListOf<Part>()
            var next = 0
            var q = links.firstOrNull()?.startOffset ?: end
            while (q < end) {
                if (next < links.size && q == links[next].startOffset) {
                    own += links[next] to PsiCfgColors.FORMATTER
                    q = links[next].endOffset
                    next++
                    continue
                }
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
            return own
        }
    }
}
