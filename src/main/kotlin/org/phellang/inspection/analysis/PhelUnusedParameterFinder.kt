package org.phellang.inspection.analysis

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelBindingVector
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.utils.PhelPsiUtils

/** Finds parameters a function declares and never reads, as [PhelUnusedBindingFinder] does for the names of a `let`. */
internal object PhelUnusedParameterFinder {

    fun unusedParameters(list: PhelList): List<PhelSymbol> {
        if (PhelFormWalker.headText(list) !in PhelSpecialForms.FUNCTION_DEFINING) return emptyList()

        return PhelParameterAnalyzer.parameterVectorsOf(list).flatMap(::unusedIn)
    }

    /** The unused ones of a single arity: [parameters] and what follows them in their own list. */
    private fun unusedIn(parameters: PhelVec): List<PhelSymbol> {
        val arity = PhelFormWalker.enclosingLists(parameters).first()
        val body = PhelPsiUtils.activeForms(arity).dropWhile { !PsiTreeUtil.isAncestor(it, parameters, false) }.drop(1)
        // A declaration with no body reads nothing, so every parameter would look unused.
        if (body.isEmpty()) return emptyList()

        val patterns = PhelDestructuringAnalyzer.parameterPatterns(parameters)
            .map { PhelBindingVector.Entry(it, isPattern = true) }

        return PhelUnusedBindingFinder.findUnused(patterns, PhelSymbolTexts.of(body))
    }
}
