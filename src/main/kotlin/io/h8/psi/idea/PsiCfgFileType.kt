package io.h8.psi.idea

import com.intellij.openapi.fileTypes.LanguageFileType
import com.intellij.openapi.util.IconLoader
import javax.swing.Icon

/** A Psi source: `.psi`, `.ψ` or `.Ψ`, as cfg-psi reads them. */
object PsiCfgFileType : LanguageFileType(PsiCfgLanguage) {
    val ICON: Icon = IconLoader.getIcon("/icons/psi.svg", PsiCfgFileType::class.java)

    override fun getName(): String = "Psi"

    override fun getDescription(): String = "Ψ (Psi) configuration"

    override fun getDefaultExtension(): String = "psi"

    override fun getIcon(): Icon = ICON
}
