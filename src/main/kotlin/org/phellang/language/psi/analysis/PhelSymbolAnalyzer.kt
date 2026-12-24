package org.phellang.language.psi.analysis

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.utils.PhelPsiUtils

/** Tells what a symbol is: a definition, a parameter, a binding, or a reference to one. */
object PhelSymbolAnalyzer {

    /** True when [symbol] declares a name, local or top-level. */
    fun isDefinition(symbol: PhelSymbol): Boolean = isLocalBinding(symbol) || isDefinedName(symbol)

    /**
     * True when [symbol] declares a name that only its own form sees: a parameter, a `let` name, the `e` of a `catch`.
     */
    fun isLocalBinding(symbol: PhelSymbol): Boolean =
        isFunctionParameter(symbol) || isLetBinding(symbol) || PhelNamedLocals.isIntroducedAt(symbol)

    /** True for the `f` of `(defn f ...)`. */
    private fun isDefinedName(symbol: PhelSymbol): Boolean {
        val forms = PhelPsiUtils.activeForms(PsiTreeUtil.getParentOfType(symbol, PhelList::class.java) ?: return false)
        // `t/deftest` defines a name like a referred `deftest` does.
        val head = PhelPsiUtils.asSymbol(forms.firstOrNull())?.let(PhelPsiUtils::getName)

        return head in PhelSpecialForms.DEFINITION_FORMS && PhelPsiUtils.asSymbol(forms.getOrNull(1)) === symbol
    }

    fun isInParameterVector(symbol: PhelSymbol): Boolean =
        PhelBindingSites.isFunctionParameter(symbol, excludeSymbols = emptySet())

    /** `&` marks the rest parameter and names none, so it is left out by default. */
    fun isFunctionParameter(symbol: PhelSymbol, excludeSymbols: Set<String> = setOf("&")): Boolean =
        PhelBindingSites.isFunctionParameter(symbol, excludeSymbols)

    fun isLetBinding(symbol: PhelSymbol): Boolean = PhelLetBindingAnalyzer.isLetBinding(symbol)

    /** True when [symbol] reads a parameter or a `let` name. The place that declares it is no reference. */
    fun isParameterReference(symbol: PhelSymbol): Boolean {
        val symbolText = symbol.text
        if (isFunctionParameter(symbol) || isLetBinding(symbol)) return false

        return symbolText in PhelParameterAnalyzer.parametersInScopeOf(symbol) ||
                PhelLetBindingAnalyzer.isReferenceToLetBinding(symbol, symbolText)
    }

    /** True when [symbol] has the name of a top-level function of its file, except where that is defined. */
    fun isLocalFunctionReference(symbol: PhelSymbol): Boolean =
        PhelLocalFunctionIndex.namesLocalFunction(symbol) && !isDefinedName(symbol)

    /** True for a local, for a reference to one, and for a reference to a top-level function of the file. */
    fun isLocalBindingOrReference(symbol: PhelSymbol): Boolean {
        val symbolText = symbol.text
        if (isFunctionParameter(symbol) || isLetBinding(symbol)) return true

        return isLocalReference(symbol, symbolText)
    }

    /** [symbol] must not be a declaration. */
    private fun isLocalReference(symbol: PhelSymbol, symbolText: String): Boolean {
        if (symbolText in PhelParameterAnalyzer.parametersInScopeOf(symbol)) return true
        if (PhelLetBindingAnalyzer.isReferenceToLetBinding(symbol, symbolText)) return true
        if (PhelNamedLocals.find(symbol, symbolText) != null) return true

        return isLocalFunctionReference(symbol)
    }
}
