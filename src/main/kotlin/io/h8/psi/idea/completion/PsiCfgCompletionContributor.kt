package io.h8.psi.idea.completion

import com.intellij.codeInsight.completion.CompletionContributor
import com.intellij.codeInsight.completion.CompletionInitializationContext
import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionProvider
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.completion.CompletionType
import com.intellij.codeInsight.completion.CompletionUtilCore
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.patterns.PlatformPatterns
import com.intellij.util.ProcessingContext
import io.h8.psi.idea.PsiCfgLanguage
import io.h8.psi.idea.lexer.PsiCfgTokenTypes

/**
 * Completes a directive's name after `#`, the built-in ones and those of cfg-psi-yaml and cfg-psi-hocon; keys in a
 * substitution's path come from its references.
 */
class PsiCfgCompletionContributor : CompletionContributor() {
    init {
        extend(
            CompletionType.BASIC,
            PlatformPatterns.psiElement(PsiCfgTokenTypes.DIRECTIVE).withLanguage(PsiCfgLanguage),
            object : CompletionProvider<CompletionParameters>() {
                override fun addCompletions(
                    parameters: CompletionParameters,
                    context: ProcessingContext,
                    result: CompletionResultSet,
                ) {
                    val typed = parameters.position.text
                        .substring(1, parameters.offset - parameters.position.textRange.startOffset)
                    val set = result.withPrefixMatcher(typed)
                    for ((name, text) in DIRECTIVES) {
                        set.addElement(LookupElementBuilder.create(name).withPresentableText("#$name").withTailText(text, true))
                    }
                }
            },
        )
    }

    /** No space in what completion puts at the caret: a space would end an unquoted scalar or a path. */
    override fun beforeCompletion(context: CompletionInitializationContext) {
        context.dummyIdentifier = CompletionUtilCore.DUMMY_IDENTIFIER_TRIMMED
    }

    companion object {
        val DIRECTIVES = listOf(
            "include" to "(file: …) — another Psi source",
            "text" to "(file: …) — a file's text as one string",
            "base64" to "(file: …) — a file's bytes in Base64",
            "prop" to "(\"db.host\") — a system property, or those under it",
            "env" to "(HOME) — an environment variable",
            "now" to "(UTC) — the moment of the load, in ISO 8601",
            "yaml" to "(file: …) — a YAML file, with cfg-psi-yaml",
            "hocon" to "(file: …) — a HOCON file, with cfg-psi-hocon",
        )
    }
}
