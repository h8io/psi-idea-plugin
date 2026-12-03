package io.h8.psi.idea.parser

import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.IFileElementType
import io.h8.psi.idea.PsiCfgLanguage

class PsiCfgElementType(debugName: String) : IElementType(debugName, PsiCfgLanguage)

object PsiCfgElementTypes {
    @JvmField val FILE = IFileElementType(PsiCfgLanguage)

    /** A field: its key path, `:` or `:=` and a value, or the block form `key { … }`. */
    @JvmField val FIELD = PsiCfgElementType("FIELD")

    /** The keys of a field, joined by dots. */
    @JvmField val KEY_PATH = PsiCfgElementType("KEY_PATH")

    /** One key of a key path, or the name of a directive's argument. */
    @JvmField val KEY = PsiCfgElementType("KEY")

    /** A map: `{ … }`, or fields in a block opened by indentation. */
    @JvmField val MAP = PsiCfgElementType("MAP")

    /** A sequence: `[ … ]`, or `- ` elements in a block opened by indentation. */
    @JvmField val SEQUENCE = PsiCfgElementType("SEQUENCE")

    /** A `- ` element and its value. */
    @JvmField val ELEMENT = PsiCfgElementType("ELEMENT")

    /** A scalar, quoted or not, or `null`. */
    @JvmField val SCALAR = PsiCfgElementType("SCALAR")

    /** A substitution standing as a whole value. */
    @JvmField val SUBSTITUTION = PsiCfgElementType("SUBSTITUTION")

    /** A substitution or a directive marked with `*`. */
    @JvmField val INJECTION = PsiCfgElementType("INJECTION")

    /** `#name`, with its arguments if any. */
    @JvmField val DIRECTIVE = PsiCfgElementType("DIRECTIVE")

    /** A directive's `( … )`. */
    @JvmField val ARGUMENTS = PsiCfgElementType("ARGUMENTS")

    /** One argument: `name: value`, `name { … }` or a value alone. */
    @JvmField val ARGUMENT = PsiCfgElementType("ARGUMENT")
}
