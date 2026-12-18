package io.h8.psi.idea.structure

import com.intellij.icons.AllIcons
import com.intellij.ide.structureView.StructureViewBuilder
import com.intellij.ide.structureView.StructureViewModel
import com.intellij.ide.structureView.StructureViewModelBase
import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.structureView.TreeBasedStructureViewBuilder
import com.intellij.ide.util.treeView.smartTree.TreeElement
import com.intellij.lang.PsiStructureViewFactory
import com.intellij.navigation.ItemPresentation
import com.intellij.openapi.editor.Editor
import com.intellij.psi.NavigatablePsiElement
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import io.h8.psi.idea.PsiCfgFileType
import io.h8.psi.idea.psi.PsiCfgDirective
import io.h8.psi.idea.psi.PsiCfgElement
import io.h8.psi.idea.psi.PsiCfgField
import io.h8.psi.idea.psi.PsiCfgFile
import io.h8.psi.idea.psi.PsiCfgInjection
import io.h8.psi.idea.psi.PsiCfgMap
import io.h8.psi.idea.psi.PsiCfgScalar
import io.h8.psi.idea.psi.PsiCfgSequence
import io.h8.psi.idea.psi.PsiCfgSubstitution
import io.h8.psi.idea.psi.PsiCfgValue
import javax.swing.Icon

class PsiCfgStructureViewFactory : PsiStructureViewFactory {
    override fun getStructureViewBuilder(psiFile: PsiFile): StructureViewBuilder? {
        val file = psiFile as? PsiCfgFile ?: return null
        return object : TreeBasedStructureViewBuilder() {
            override fun createStructureViewModel(editor: Editor?): StructureViewModel =
                object : StructureViewModelBase(file, editor, PsiCfgStructureElement(file)),
                    StructureViewModel.ElementInfoProvider {
                    init {
                        withSuitableClasses(PsiCfgField::class.java, PsiCfgElement::class.java, PsiCfgInjection::class.java)
                    }

                    override fun isAlwaysShowsPlus(element: StructureViewTreeElement): Boolean = false

                    override fun isAlwaysLeaf(element: StructureViewTreeElement): Boolean = false
                }
        }
    }
}

/**
 * A node of the structure: the source, a field with its key path and a glimpse of its value, a sequence's element, an
 * injection; a field's children are what its map or sequence holds.
 */
class PsiCfgStructureElement(private val element: PsiElement) : StructureViewTreeElement {
    override fun getValue(): Any = element

    override fun navigate(requestFocus: Boolean) {
        (element as? NavigatablePsiElement)?.navigate(requestFocus)
    }

    override fun canNavigate(): Boolean = (element as? NavigatablePsiElement)?.canNavigate() == true

    override fun canNavigateToSource(): Boolean = canNavigate()

    override fun getPresentation(): ItemPresentation = object : ItemPresentation {
        override fun getPresentableText(): String? =
            when (element) {
                is PsiCfgFile -> element.name
                is PsiCfgField -> element.keyPath.text
                is PsiCfgElement -> "-"
                is PsiCfgInjection -> element.text.lineSequence().first()
                is PsiCfgValue -> glimpse(element)
                else -> element.text
            }

        override fun getLocationString(): String? =
            when (element) {
                is PsiCfgField -> describe(element.tag, element.secret, element.value)
                is PsiCfgElement -> describe(element.tag, element.secret, element.value)
                else -> null
            }

        override fun getIcon(unused: Boolean): Icon? =
            when (element) {
                is PsiCfgFile -> PsiCfgFileType.ICON
                is PsiCfgInjection -> AllIcons.Nodes.Include
                is PsiCfgField, is PsiCfgElement ->
                    when (valueOf(element)) {
                        is PsiCfgMap -> AllIcons.Json.Object
                        is PsiCfgSequence -> AllIcons.Json.Array
                        else -> AllIcons.Nodes.Property
                    }
                else -> AllIcons.Nodes.Property
            }
    }

    override fun getChildren(): Array<TreeElement> =
        children(element).map { PsiCfgStructureElement(it) }.toTypedArray()

    companion object {
        private fun valueOf(element: PsiElement): PsiCfgValue? =
            when (element) {
                is PsiCfgField -> element.value
                is PsiCfgElement -> element.value
                else -> null
            }

        /** What a node holds in the structure: a source's or a map's items, a sequence's elements. */
        fun children(element: PsiElement): List<PsiElement> =
            when (element) {
                is PsiCfgFile, is PsiCfgMap -> element.children.filter { it is PsiCfgField || it is PsiCfgInjection || it is PsiCfgSequence }
                    .flatMap { if (it is PsiCfgSequence) children(it) else listOf(it) }
                is PsiCfgSequence -> element.items.filter { it is PsiCfgElement || it is PsiCfgInjection || it is PsiCfgMap || it is PsiCfgSequence || it is PsiCfgField }
                is PsiCfgField, is PsiCfgElement ->
                    when (val value = valueOf(element)) {
                        is PsiCfgMap, is PsiCfgSequence -> children(value)
                        else -> emptyList()
                    }
                else -> emptyList()
            }

        private fun describe(tag: String?, secret: Boolean, value: PsiCfgValue?): String? {
            val parts = listOfNotNull(tag?.let { "@$it" }, if (secret) "!" else null, value?.let { glimpse(it) })
            return parts.joinToString(" ").ifEmpty { null }
        }

        /** A value in a few characters: a scalar's first line, `{…}`, `[n]`, a directive's name. */
        private fun glimpse(value: PsiCfgValue): String? =
            when (value) {
                is PsiCfgScalar, is PsiCfgSubstitution -> {
                    val line = value.text.lineSequence().first()
                    if (line.length > 40) line.take(39) + "…" else line
                }
                is PsiCfgDirective -> "#" + value.name
                is PsiCfgMap -> null
                is PsiCfgSequence -> "[" + value.items.size + "]"
                is PsiCfgInjection -> value.text.lineSequence().first()
            }
    }
}
