package org.phellang.language.psi.analysis

import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol

/**
 * Whether a name is bound locally — by an enclosing `let`/`loop`/`for`/`binding`, or as a function
 * parameter — at the point [symbol] appears.
 *
 * Both the arity inspection and the parameter-hint provider need this to suppress output for a name
 * that shadows a same-named core function, and had identical copies of it.
 */
internal object PhelLocalBindingScope {

    fun resolvesToLocalBinding(symbol: PhelSymbol, name: String): Boolean =
        PhelLetBindingAnalyzer.isReferenceToLetBinding(symbol, name) ||
                PhelNamedLocals.find(symbol, name) != null ||
                PhelFormWalker.enclosingLists(symbol).any { isParameterOf(it, symbol, name) }

    private fun isParameterOf(function: PhelList, symbol: PhelSymbol, name: String): Boolean =
        PhelParameterAnalyzer.parameterVectorsAround(symbol, function).any { name in PhelDestructuringAnalyzer.parameterNames(it) }
}
