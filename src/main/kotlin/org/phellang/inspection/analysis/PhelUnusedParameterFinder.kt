package org.phellang.inspection.analysis

import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelBindingVector
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer
import org.phellang.language.psi.utils.PhelPsiUtils

/** Finds parameters a function declares and never reads, as [PhelUnusedBindingFinder] does for the names of a `let`. */
internal object PhelUnusedParameterFinder {

    /** Heads whose second form is a parameter vector followed by a body. */
    private val PARAMETERISED_FORMS = setOf("defn", "defn-", "fn", "defmacro", "defmacro-")

    fun unusedParameters(list: PhelList): List<PhelSymbol> {
        val forms = PhelPsiUtils.activeForms(list)
        if (forms.size < 2) return emptyList()

        val head = PhelPsiUtils.asSymbol(forms[0])?.text ?: return emptyList()
        if (head !in PARAMETERISED_FORMS) return emptyList()

        val vectorIndex = forms.indexOfFirst { it is PhelVec }
        if (vectorIndex < 1) return emptyList()

        val parameters = forms[vectorIndex] as PhelVec
        val body = forms.drop(vectorIndex + 1)
        // A declaration with no body reads nothing, so every parameter would look unused.
        if (body.isEmpty()) return emptyList()

        val patterns = PhelDestructuringAnalyzer.parameterPatterns(parameters)
            .map { PhelBindingVector.Entry(it, isPattern = true) }

        return PhelUnusedBindingFinder.findUnused(patterns, PhelSymbolTexts.of(body))
    }
}
