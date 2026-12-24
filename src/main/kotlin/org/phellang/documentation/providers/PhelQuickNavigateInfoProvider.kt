package org.phellang.documentation.providers

import org.phellang.documentation.resolvers.PhelDocHtml
import org.phellang.language.psi.PhelStandardLibraryFunctions
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.language.psi.references.PhelDefinitionSearcher

class PhelQuickNavigateInfoProvider {

    /** The signature of the standard library function that [symbol] names, as HTML. */
    fun getQuickNavigateInfo(symbol: PhelSymbol): String? {
        // `^map` names a type, not the function `map`.
        if (PhelTypeTags.isTypeTag(symbol)) return null
        if (PhelSymbolAnalyzer.isDefinition(symbol) || PhelSymbolAnalyzer.isLocalBindingOrReference(symbol)) return null
        if (PhelDefinitionSearcher.isOwnName(symbol)) return null

        return PhelStandardLibraryFunctions.namedBy(symbol)?.let { PhelDocHtml.plain("${symbol.text} ${it.signature}") }
    }
}
