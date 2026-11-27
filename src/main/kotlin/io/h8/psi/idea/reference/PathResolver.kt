package io.h8.psi.idea.reference

import com.intellij.psi.PsiElement
import io.h8.psi.idea.lexer.PathStep
import io.h8.psi.idea.psi.PsiCfgContainer
import io.h8.psi.idea.psi.PsiCfgElement
import io.h8.psi.idea.psi.PsiCfgField
import io.h8.psi.idea.psi.PsiCfgFile
import io.h8.psi.idea.psi.PsiCfgMap
import io.h8.psi.idea.psi.PsiCfgSequence
import io.h8.psi.idea.psi.PsiCfgValue

/**
 * Looks a substitution's path up in the source it is written in, as cfg-psi looks it up in the merged tree: a key in
 * every field that defines it, dotted keys and repeated blocks alike, since they merge. What only merging other
 * sources, an include or resolution would add is not found; a path that finds nothing here is not an error.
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
    fun walk(file: PsiCfgFile, path: List<PathStep>): List<List<Node>> {
        var nodes: List<Node> = listOf(Container(file))
        val result = mutableListOf<List<Node>>()
        for (step in path) {
            nodes = if (step.key != null) children(nodes, step.key) else index(nodes, step.index)
            result += nodes
        }
        return result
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
