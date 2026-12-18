package io.h8.psi.idea.psi

import com.intellij.extapi.psi.ASTWrapperPsiElement
import com.intellij.lang.ASTNode
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReference
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import io.h8.psi.idea.lexer.Interpolation
import io.h8.psi.idea.lexer.PsiCfgTokenTypes
import io.h8.psi.idea.parser.PsiCfgElementTypes
import io.h8.psi.idea.reference.SubstitutionReference

/** What holds fields: a source, or a map. */
interface PsiCfgContainer : PsiElement {
    /** The fields of this container, those under an injection or a directive left out. */
    val fields: List<PsiCfgField>
        get() = PsiTreeUtil.getChildrenOfTypeAsList(this, PsiCfgField::class.java)
}

/** A node of the tree as written: a map, a sequence, a scalar, a substitution, a directive, an injection. */
sealed interface PsiCfgValue : PsiElement

/** The tag written before a value, by name only: `@duration` gives `duration`; a secret's `!` may stand between. */
private fun tagBefore(element: PsiElement): String? {
    var sibling = element.prevSibling
    while (sibling != null) {
        val type = sibling.node.elementType
        if (type == PsiCfgTokenTypes.TAG) return Interpolation.unquote(sibling.text.substring(1))
        if (type != PsiCfgTokenTypes.WHITE_SPACE && type != PsiCfgTokenTypes.SECRET &&
            !PsiCfgTokenTypes.COMMENTS.contains(type)
        ) return null
        sibling = sibling.prevSibling
    }
    return null
}

private fun PsiElement.childOf(type: IElementType): PsiElement? = node.findChildByType(type)?.psi

class PsiCfgField(node: ASTNode) : ASTWrapperPsiElement(node) {
    val keyPath: PsiCfgKeyPath get() = findNotNullChildByClass(PsiCfgKeyPath::class.java)

    val keys: List<PsiCfgKey> get() = keyPath.keys

    /** `:=`, which replaces rather than merges. */
    val replaces: Boolean get() = node.findChildByType(PsiCfgTokenTypes.REPLACE) != null

    /** The value: after `:` or `:=`, in a block below, or the block of `key { … }`; `null` if none was written. */
    val value: PsiCfgValue? get() = findChildByClass(PsiCfgValue::class.java)

    /** The tag of the value, written before it or, for a block opened by indentation, after the `:`. */
    val tag: String?
        get() {
            val tag = node.findChildByType(PsiCfgTokenTypes.TAG) ?: return null
            return Interpolation.unquote(tag.text.substring(1))
        }

    /** Whether the value is marked secret, `!` written before it or, for a block opened by indentation, after the `:`. */
    val secret: Boolean get() = node.findChildByType(PsiCfgTokenTypes.SECRET) != null

    override fun getName(): String = keyPath.text

    override fun toString(): String = "PsiCfgField(" + keyPath.text + ")"
}

class PsiCfgKeyPath(node: ASTNode) : ASTWrapperPsiElement(node) {
    val keys: List<PsiCfgKey> get() = PsiTreeUtil.getChildrenOfTypeAsList(this, PsiCfgKey::class.java)
}

/** A key as written; [name] is the key it stands for. */
class PsiCfgKey(node: ASTNode) : ASTWrapperPsiElement(node) {
    override fun getName(): String = Interpolation.unquote(text)

    override fun toString(): String = "PsiCfgKey(" + text + ")"
}

class PsiCfgMap(node: ASTNode) : ASTWrapperPsiElement(node), PsiCfgValue, PsiCfgContainer {
    /** `{ … }` rather than a block opened by indentation. */
    val braced: Boolean get() = node.firstChildNode?.elementType == PsiCfgTokenTypes.LBRACE

    val tag: String? get() = tagBefore(this)

    override fun toString(): String = "PsiCfgMap"
}

class PsiCfgSequence(node: ASTNode) : ASTWrapperPsiElement(node), PsiCfgValue {
    val bracketed: Boolean get() = node.firstChildNode?.elementType == PsiCfgTokenTypes.LBRACKET

    /** The elements: each `- ` element's value, or each value between the brackets. */
    val items: List<PsiElement>
        get() = children.filter { it is PsiCfgValue || it is PsiCfgField || it is PsiCfgElement }

    val tag: String? get() = tagBefore(this)

    override fun toString(): String = "PsiCfgSequence"
}

/** A `- ` element. */
class PsiCfgElement(node: ASTNode) : ASTWrapperPsiElement(node) {
    val value: PsiCfgValue? get() = findChildByClass(PsiCfgValue::class.java)

    val tag: String?
        get() {
            val tag = node.findChildByType(PsiCfgTokenTypes.TAG) ?: return null
            return Interpolation.unquote(tag.text.substring(1))
        }

    /** Whether the value is marked secret, `!` written before it or last on the line of the `- `. */
    val secret: Boolean get() = node.findChildByType(PsiCfgTokenTypes.SECRET) != null

    override fun toString(): String = "PsiCfgElement"
}

/** A scalar: unquoted, in quotes, a block, or `null`; substitutions in it are references. */
class PsiCfgScalar(node: ASTNode) : ASTWrapperPsiElement(node), PsiCfgValue {
    val tokenType: IElementType get() = node.firstChildNode.elementType

    val tag: String? get() = tagBefore(this)

    override fun getReferences(): Array<PsiReference> = SubstitutionReference.of(this, tokenType)

    override fun toString(): String = "PsiCfgScalar"
}

/** A substitution standing as a whole value: `$a.b`, `$?a`, `$.x`. */
class PsiCfgSubstitution(node: ASTNode) : ASTWrapperPsiElement(node), PsiCfgValue {
    val tag: String? get() = tagBefore(this)

    override fun getReferences(): Array<PsiReference> =
        SubstitutionReference.of(this, PsiCfgTokenTypes.SUBSTITUTION)

    override fun toString(): String = "PsiCfgSubstitution"
}

/** A substitution or a directive marked with `*`. */
class PsiCfgInjection(node: ASTNode) : ASTWrapperPsiElement(node), PsiCfgValue {
    val target: PsiElement? get() = firstChild

    override fun toString(): String = "PsiCfgInjection"
}

/** `#name(…)`. */
class PsiCfgDirective(node: ASTNode) : ASTWrapperPsiElement(node), PsiCfgValue {
    override fun getName(): String = Interpolation.unquote(node.firstChildNode.text.substring(1))

    val arguments: List<PsiCfgArgument>
        get() = childOf(PsiCfgElementTypes.ARGUMENTS)?.let {
            PsiTreeUtil.getChildrenOfTypeAsList(it, PsiCfgArgument::class.java)
        } ?: emptyList()

    override fun toString(): String = "PsiCfgDirective(" + name + ")"
}

/** One argument of a directive: `name: value`, `name { … }` or a value alone, any value a field can have. */
class PsiCfgArgument(node: ASTNode) : ASTWrapperPsiElement(node) {
    val key: PsiCfgKey? get() = findChildByClass(PsiCfgKey::class.java)

    val value: PsiCfgValue? get() = findChildByClass(PsiCfgValue::class.java)

    override fun toString(): String = "PsiCfgArgument"
}
