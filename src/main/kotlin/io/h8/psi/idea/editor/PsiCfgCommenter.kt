package io.h8.psi.idea.editor

import com.intellij.lang.Commenter

/** `//` and `/* … */`, which nest, so commenting out a block that holds a comment is safe. */
class PsiCfgCommenter : Commenter {
    override fun getLineCommentPrefix(): String = "//"

    override fun getBlockCommentPrefix(): String = "/*"

    override fun getBlockCommentSuffix(): String = "*/"

    override fun getCommentedBlockCommentPrefix(): String? = null

    override fun getCommentedBlockCommentSuffix(): String? = null
}
