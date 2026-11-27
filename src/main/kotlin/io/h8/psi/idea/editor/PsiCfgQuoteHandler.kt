package io.h8.psi.idea.editor

import com.intellij.codeInsight.editorActions.SimpleTokenSetQuoteHandler
import io.h8.psi.idea.lexer.PsiCfgTokenTypes as T

/** Closes `"`, `'` and backticks as they are typed. */
class PsiCfgQuoteHandler : SimpleTokenSetQuoteHandler(T.STRING, T.RAW_STRING, T.QUOTED_KEY)
