package org.phellang.language.psi.navigation

import com.intellij.codeInsight.TargetElementEvaluatorEx2
import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer

/** Finds the definition at the caret. The platform alone misses `{:keys [user/id]}`, where only `id` is the name. */
class PhelTargetElementEvaluator : TargetElementEvaluatorEx2() {

    override fun getNamedElement(element: PsiElement): PsiElement? =
        (element.parent as? PhelSymbol)?.takeIf(PhelSymbolAnalyzer::isDefinition)
}
