package io.h8.psi.idea.reference

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import io.h8.psi.idea.lexer.PathStep
import io.h8.psi.idea.psi.PsiCfgArgument
import io.h8.psi.idea.psi.PsiCfgContainer
import io.h8.psi.idea.psi.PsiCfgDirective
import io.h8.psi.idea.psi.PsiCfgElement
import io.h8.psi.idea.psi.PsiCfgField
import io.h8.psi.idea.psi.PsiCfgFile
import io.h8.psi.idea.psi.PsiCfgInjection
import io.h8.psi.idea.psi.PsiCfgMap
import io.h8.psi.idea.psi.PsiCfgSequence
import io.h8.psi.idea.psi.PsiCfgValue

/**
 * Looks a substitution's path up in the source it is written in, as cfg-psi looks it up in the merged tree: a key in
 * every field that defines it, dotted keys and repeated blocks alike, since they merge. What only merging other
 * sources, an include or resolution would add is not found; a path that finds nothing here is not an error.
 *
 * A relative path, `$.x`, starts at the container the value it is written in stands in, and each further dot goes a
 * level up (format.md §9): that container is found as a path from the root, so that every field defining it is
 * looked in. Its arguments stand where a call stands. A source read by `#include` counts from where it is included,
 * which it does not know: here it counts from its own root, and a path going up past it finds nothing.
 */
object PathResolver {
    /** Where a path stands: a source or a map, the node at one key of a field's path, or an element of a sequence. */
    sealed interface Node

    data class Container(val container: PsiCfgContainer) : Node

    data class AtKey(val field: PsiCfgField, val index: Int) : Node

    data class Item(val item: PsiElement) : Node

    /** What a node stands for in the editor: the key that defines it, or the element. */
    fun target(node: Node): PsiElement =
        when (node) {
            is Container -> node.container
            is AtKey -> node.field.keys[node.index]
            is Item -> node.item
        }

    /** The nodes each step of `path` leads to from the root of `file`, one list a step. */
    fun walk(file: PsiCfgFile, path: List<PathStep>): List<List<Node>> = walk(listOf(Container(file)), path)

    /** The nodes each step of `path` leads to from `start`, one list a step. */
    fun walk(start: List<Node>, path: List<PathStep>): List<List<Node>> {
        var nodes: List<Node> = start
        val result = mutableListOf<List<Node>>()
        for (step in path) {
            nodes = if (step.key != null) children(nodes, step.key) else index(nodes, step.index)
            result += nodes
        }
        return result
    }

    /**
     * Where a path written in `value` with `up` dots before it starts: the root for none, the container `value` stands
     * in for one, and one level up for each further dot; `null` where that cannot be told, above the root or below a
     * value that stands in no tree, as a call's argument does.
     */
    fun start(file: PsiCfgFile, value: PsiElement, up: Int): List<Node>? {
        if (up == 0) return listOf(Container(file))
        val container = containerPath(value) ?: return null
        if (container.size < up - 1) return null
        val path = container.subList(0, container.size - (up - 1))
        return if (path.isEmpty()) listOf(Container(file)) else walk(file, path).last()
    }

    private fun key(name: String) = PathStep(TextRange.EMPTY_RANGE, name, null)

    private fun index(index: Int) = PathStep(TextRange.EMPTY_RANGE, null, index)

    private fun keys(field: PsiCfgField): List<PathStep> = field.keys.map { key(it.name) }

    /** The path from the root of the node `value` is, as written: a field's value, or an element of a sequence. */
    private fun nodePath(value: PsiElement): List<PathStep>? =
        when (val parent = value.parent) {
            is PsiCfgInjection, is PsiCfgElement -> nodePath(parent)
            is PsiCfgField -> containerPath(parent)?.plus(keys(parent))
            is PsiCfgSequence -> nodePath(parent)?.plus(index(parent.items.indexOf(value)))
            else -> null
        }

    /** The path from the root of the container `element` stands in: a field's block, or a sequence. */
    private fun containerPath(element: PsiElement): List<PathStep>? =
        when (val parent = element.parent) {
            is PsiCfgFile -> emptyList()
            is PsiCfgInjection -> containerPath(parent)
            is PsiCfgField -> containerPath(parent)?.plus(keys(parent).dropLast(1))
            is PsiCfgElement -> nodePath(parent.parent)
            // a field among elements is a block of its own
            is PsiCfgSequence ->
                if (element is PsiCfgField) nodePath(parent)?.plus(index(parent.items.indexOf(element)))
                else nodePath(parent)
            is PsiCfgMap -> nodePath(parent)
            // an argument stands where its call does
            is PsiCfgArgument -> PsiTreeUtil.getParentOfType(parent, PsiCfgDirective::class.java)?.let { containerPath(it) }
            else -> null
        }

    /** The keys found under `nodes`, for completion. */
    fun keys(nodes: List<Node>): List<Pair<String, PsiElement>> =
        nodes.flatMap { node ->
            when (node) {
                is Container -> node.container.fields.mapNotNull { f -> f.keys.firstOrNull()?.let { it.name to it } }
                is AtKey ->
                    if (node.index < node.field.keys.size - 1) {
                        val key = node.field.keys[node.index + 1]
                        listOf(key.name to key)
                    } else keys(listOfNotNull(asContainer(node)))
                is Item -> keys(listOfNotNull(asContainer(node)))
            }
        }.distinctBy { it.first }

    private fun children(nodes: List<Node>, key: String): List<Node> =
        nodes.flatMap { node ->
            when (node) {
                is Container -> node.container.fields.filter { it.keys.firstOrNull()?.name == key }.map { AtKey(it, 0) }
                is AtKey ->
                    if (node.index < node.field.keys.size - 1) {
                        if (node.field.keys[node.index + 1].name == key) listOf(AtKey(node.field, node.index + 1))
                        else emptyList()
                    } else children(listOfNotNull(asContainer(node)), key)
                is Item -> children(listOfNotNull(asContainer(node)), key)
            }
        }

    private fun index(nodes: List<Node>, index: Int?): List<Node> {
        if (index == null) return emptyList()
        return nodes.mapNotNull { node ->
            val sequence = valueOf(node) as? PsiCfgSequence ?: return@mapNotNull null
            val items = sequence.items
            val i = if (index >= 0) index else items.size + index
            items.getOrNull(i)?.let { Item(it) }
        }
    }

    /** The value a node stands for, if written in this source. */
    private fun valueOf(node: Node): PsiElement? =
        when (node) {
            is Container -> node.container
            is AtKey -> if (node.index == node.field.keys.size - 1) node.field.value else null
            is Item -> (node.item as? PsiCfgElement)?.value ?: node.item as? PsiCfgValue
        }

    private fun asContainer(node: Node): Node? = (valueOf(node) as? PsiCfgMap)?.let { Container(it) }
}
