package org.phellang.language.psi.analysis

import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol

/** Tells whether a name is a local where a symbol stands, and so hides a function of the same name. */
internal object PhelLocalBindingScope {

    fun resolvesToLocalBinding(symbol: PhelSymbol, name: String): Boolean =
        PhelLetBindingAnalyzer.isReferenceToLetBinding(symbol, name) ||
                PhelNamedLocals.find(symbol, name) != null ||
                PhelFormWalker.enclosingLists(symbol).any { isParameterOf(it, symbol, name) }

    private fun isParameterOf(function: PhelList, symbol: PhelSymbol, name: String): Boolean =
        PhelParameterAnalyzer.parameterVectorsAround(symbol, function).any { name in PhelDestructuringAnalyzer.parameterNames(it) }
}
