package io.h8.psi.idea.reference

import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementResolveResult
import com.intellij.psi.PsiPolyVariantReferenceBase
import com.intellij.psi.PsiReference
import com.intellij.psi.ResolveResult
import com.intellij.psi.tree.IElementType
import io.h8.psi.idea.PsiCfgFileType
import io.h8.psi.idea.lexer.Interpolation
import io.h8.psi.idea.lexer.PathStep
import io.h8.psi.idea.psi.PsiCfgFile

/**
 * One step of a substitution's path, `server` or `port` in `$server.port`, resolving to the keys that define the node
 * it leads to in this source; a relative path, `$.port`, from where the value it is written in stands. Soft: what
 * another source defines is not found, and is no error.
 */
class SubstitutionReference(
    element: PsiElement,
    range: TextRange,
    private val up: Int,
    private val path: List<PathStep>,
    private val step: Int,
) : PsiPolyVariantReferenceBase<PsiElement>(element, range, true) {
    private val file: PsiCfgFile? get() = element.containingFile as? PsiCfgFile

    private fun start(file: PsiCfgFile): List<PathResolver.Node> = PathResolver.start(file, element, up) ?: emptyList()

    override fun multiResolve(incompleteCode: Boolean): Array<ResolveResult> {
        val file = file ?: return ResolveResult.EMPTY_ARRAY
        val nodes = PathResolver.walk(start(file), path.subList(0, step + 1)).last()
        return nodes.map { PsiElementResolveResult(PathResolver.target(it)) }.toTypedArray()
    }

    override fun getVariants(): Array<Any> {
        val file = file ?: return emptyArray()
        val parents =
            if (step == 0) start(file)
            else PathResolver.walk(start(file), path.subList(0, step)).last()
        return PathResolver.keys(parents)
            .map { (name, key) ->
                LookupElementBuilder.create(key, quoted(name)).withIcon(PsiCfgFileType.ICON).withTypeText("key")
            }
            .toTypedArray()
    }

    companion object {
        /** The references of the substitutions in `element`, whose text is one token of type `type`. */
        fun of(element: PsiElement, type: IElementType): Array<PsiReference> {
            val references = mutableListOf<PsiReference>()
            for (substitution in Interpolation.find(element.text, type)) {
                substitution.path.forEachIndexed { i, step ->
                    references += SubstitutionReference(element, step.range, substitution.up, substitution.path, i)
                }
            }
            return references.toTypedArray()
        }

        /** A key as a path writes it: bare if it can be, in backticks otherwise. */
        fun quoted(name: String): String =
            if (Regex("^[\\p{L}_][\\p{L}\\p{N}_-]*$").matches(name)) name
            else "`" + name.replace("\\", "\\\\").replace("`", "\\`") + "`"
    }
}
