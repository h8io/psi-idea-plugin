package io.h8.psi.idea.psi

import com.intellij.extapi.psi.PsiFileBase
import com.intellij.openapi.fileTypes.FileType
import com.intellij.psi.FileViewProvider
import io.h8.psi.idea.PsiCfgFileType
import io.h8.psi.idea.PsiCfgLanguage

class PsiCfgFile(viewProvider: FileViewProvider) : PsiFileBase(viewProvider, PsiCfgLanguage), PsiCfgContainer {
    override fun getFileType(): FileType = PsiCfgFileType

    override fun toString(): String = "Psi file"
}
