package org.phellang.documentation.providers

import com.intellij.psi.PsiElement
import org.phellang.documentation.resolvers.PhelDocHtml
import org.phellang.language.psi.PhelStandardLibraryFunctions
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.language.psi.references.PhelDefinitionSearcher
import org.phellang.language.psi.utils.PhelPsiUtils

class PhelQuickNavigateInfoProvider {

    /** The signature of the standard library function that [element] names, as HTML. */
    fun getQuickNavigateInfo(element: PsiElement?): String? {
        val symbol = PhelPsiUtils.findTopmostSymbol(element) ?: return null
        // `^map` names a type, not the function `map`.
        if (PhelTypeTags.isTypeTag(symbol)) return null
        if (PhelSymbolAnalyzer.isDefinition(symbol) || PhelSymbolAnalyzer.isLocalBindingOrReference(symbol)) return null
        if (PhelDefinitionSearcher.isOwnName(symbol)) return null

        return PhelStandardLibraryFunctions.namedBy(symbol)?.let { PhelDocHtml.plain("${symbol.text} ${it.signature}") }
    }
}
