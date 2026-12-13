package io.h8.psi.idea.check

import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.ExternalAnnotator
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.diagnostic.ControlFlowException
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.util.text.StringUtil
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiWhiteSpace
import h8io.cfg.impl.psi.Psi
import h8io.cfg.impl.psi.PsiError
import h8io.cfg.impl.psi.UnknownTransformer
import io.h8.psi.idea.psi.PsiCfgFile

/**
 * The errors cfg-psi finds in the syntax of the source, with its messages and hints, by `Psi.check`: nothing read, no
 * directive run, no substitution resolved, so an unknown directive, a missing include or a substitution that finds
 * nothing is not among them. A transformer that `Psi` does not know may be one of the application's own, and is a
 * warning; the markers of a block are a closed set, and one that is none of them is an error.
 */
class PsiCfgExternalAnnotator : ExternalAnnotator<PsiCfgExternalAnnotator.Input, List<PsiCfgExternalAnnotator.Problem>>(), DumbAware {
    data class Input(val name: String, val text: String)

    /** An error placed in the text: where, how serious, and what it says. */
    data class Problem(val offset: Int, val severity: HighlightSeverity, val message: String, val hint: String?)

    override fun collectInformation(file: PsiFile): Input? =
        (file as? PsiCfgFile)?.let { Input(it.name, it.text) }

    override fun collectInformation(file: PsiFile, editor: Editor, hasErrors: Boolean): Input? =
        (file as? PsiCfgFile)?.let { Input(it.name, editor.document.text) }

    override fun doAnnotate(input: Input): List<Problem> =
        try {
            check(input.name, input.text)
        } catch (e: Throwable) {
            if (e is ControlFlowException) throw e
            LOG.warn("Psi.check failed on " + input.name, e)
            emptyList()
        }

    override fun apply(file: PsiFile, problems: List<Problem>, holder: AnnotationHolder) {
        val length = file.textLength
        for (problem in problems) {
            val range = range(file, problem.offset, length)
            val tooltip = StringUtil.escapeXmlEntities(problem.message) +
                (problem.hint?.let { "<br/><i>" + StringUtil.escapeXmlEntities(it) + "</i>" } ?: "")
            val builder = holder.newAnnotation(problem.severity, problem.message).range(range).tooltip("<html>$tooltip</html>")
            (if (range.isEmpty || problem.offset >= length) builder.afterEndOfLine() else builder).create()
        }
    }

    companion object {
        private val LOG = logger<PsiCfgExternalAnnotator>()

        /** The errors of `text` placed at offsets: a line and a column in code points, as cfg-psi counts them. */
        fun check(name: String, text: String): List<Problem> {
            val errors: List<PsiError> = scala.jdk.javaapi.CollectionConverters.asJava(Psi.check(name, text))
            val lines = lineStarts(text)
            return errors.map { error ->
                val location = error.location()
                val hint = error.hint()
                val severity =
                    if (error is UnknownTransformer) HighlightSeverity.WARNING
                    else HighlightSeverity.ERROR
                Problem(offset(text, lines, location.line(), location.column()), severity, error.message(),
                    if (hint.isDefined) hint.get() else null)
            }
        }

        private fun lineStarts(text: String): IntArray {
            val starts = mutableListOf(0)
            var i = 0
            while (i < text.length) {
                val c = text[i]
                if (c == '\n') starts += i + 1
                else if (c == '\r') {
                    if (i + 1 < text.length && text[i + 1] == '\n') i++
                    starts += i + 1
                }
                i++
            }
            return starts.toIntArray()
        }

        /** The offset of a 1-based line and column, the column counted in code points; clamped to the text. */
        fun offset(text: String, lines: IntArray, line: Int, column: Int): Int {
            if (line < 1) return 0
            if (line > lines.size) return text.length
            val start = lines[line - 1]
            val lineEnd = if (line < lines.size) lines[line] else text.length
            var offset = start
            var remaining = column - 1
            while (remaining > 0 && offset < lineEnd) {
                offset += Character.charCount(text.codePointAt(offset))
                remaining--
            }
            return minOf(offset, text.length)
        }

        /** What to underline for an error at `offset`: the token there, or one character, or the end of the line. */
        fun range(file: PsiFile, offset: Int, length: Int): TextRange {
            if (offset >= length) return TextRange(length, length)
            val leaf = file.findElementAt(offset)
            if (leaf == null || leaf is PsiWhiteSpace || leaf.textRange.startOffset != offset)
                return TextRange(offset, minOf(offset + 1, length)).let {
                    if (file.text[offset] == '\n') TextRange(offset, offset) else it
                }
            return leaf.textRange
        }
    }
}
