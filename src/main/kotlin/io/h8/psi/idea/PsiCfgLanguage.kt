package io.h8.psi.idea

import com.intellij.lang.Language

/**
 * Ψ (Psi), the configuration format of cfg (https://cfg.h8.io/psi/).
 *
 * Classes are prefixed `PsiCfg` rather than `Psi`: in IntelliJ "PSI" is the Program Structure Interface, and a
 * `PsiFile` of the Psi language would read as either.
 */
object PsiCfgLanguage : Language("Psi") {
    private fun readResolve(): Any = PsiCfgLanguage

    override fun getDisplayName(): String = "Ψ (Psi)"
}
