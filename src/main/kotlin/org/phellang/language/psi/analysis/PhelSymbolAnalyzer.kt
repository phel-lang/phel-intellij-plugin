package org.phellang.language.psi.analysis

import org.phellang.language.psi.PhelSymbol

/** Tells what a symbol is: a definition, a local, or a reference to one. */
object PhelSymbolAnalyzer {

    /** True when [symbol] declares a name, local or top-level. */
    fun isDefinition(symbol: PhelSymbol): Boolean = isLocalBinding(symbol) || PhelFormWalker.isDefinedName(symbol)

    /** True when [symbol] introduces a local: a parameter, a `let` name, the `e` of a `catch`. */
    fun isLocalBinding(symbol: PhelSymbol): Boolean = PhelLocals.of(symbol)?.binder === symbol

    /** True when [symbol] means a top-level function of its file, except where that is defined. */
    fun isLocalFunctionReference(symbol: PhelSymbol): Boolean =
        PhelLocalFunctionIndex.namesLocalFunction(symbol) &&
                !PhelFormWalker.isDefinedName(symbol) &&
                PhelLocals.of(symbol) == null

    /** True for a local, for a reference to one, and for a reference to a top-level function of the file. */
    fun isLocalBindingOrReference(symbol: PhelSymbol): Boolean =
        PhelLocals.of(symbol) != null || isLocalFunctionReference(symbol)
}
