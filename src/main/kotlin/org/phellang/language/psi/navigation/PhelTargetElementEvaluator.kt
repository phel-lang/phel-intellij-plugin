package org.phellang.language.psi.navigation

import com.intellij.codeInsight.TargetElementEvaluatorEx
import com.intellij.codeInsight.TargetElementEvaluatorEx2
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelSymbolChars
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer

/** Finds the definition at the caret. The platform alone misses `{:keys [user/id]}`, where only `id` is the name. */
class PhelTargetElementEvaluator : TargetElementEvaluatorEx2(), TargetElementEvaluatorEx {

    override fun getNamedElement(element: PsiElement): PsiElement? =
        (element.parent as? PhelSymbol)?.takeIf(PhelSymbolAnalyzer::isDefinition)

    /** The platform alone finds no name when the caret is right behind `valid?`, as no name in Java ends like that. */
    override fun isIdentifierPart(file: PsiFile, text: CharSequence, offset: Int): Boolean =
        PhelSymbolChars.isSymbolPart(text[offset])
}
