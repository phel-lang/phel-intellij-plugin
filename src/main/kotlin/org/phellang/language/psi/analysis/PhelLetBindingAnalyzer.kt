package org.phellang.language.psi.analysis

import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.utils.PhelPsiUtils

internal object PhelLetBindingAnalyzer {

    /** True when a let-like form's binding vector declares [symbol], at any depth of destructuring. */
    fun isLetBinding(symbol: PhelSymbol): Boolean {
        val bindingVector = PhelBindingSites.enclosingBindingVector(symbol) ?: return false
        if (!bindingVector.isLetLike) return false

        return PhelBindingSites.declares(bindingVector, symbol)
    }

    /** True when a let-like form around [symbol] binds [symbolText]. */
    fun isReferenceToLetBinding(symbol: PhelSymbol, symbolText: String): Boolean {
        return PhelFormWalker.enclosingCalls(symbol)
            .filter { PhelFormWalker.headText(it) in PhelSpecialForms.LET_LIKE }
            .mapNotNull { PhelPsiUtils.activeForms(it).getOrNull(1) as? PhelVec }
            .any { bindingVec -> bindsName(bindingVec, symbolText) }
    }

    private fun bindsName(bindingVec: PhelVec, symbolText: String): Boolean =
        symbolText in PhelDestructuringAnalyzer.letBoundNames(bindingVec)
}
