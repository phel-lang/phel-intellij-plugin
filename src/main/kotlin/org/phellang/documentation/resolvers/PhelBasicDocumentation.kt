package org.phellang.documentation.resolvers

import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.PhelDefinitionKind
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer

object PhelBasicDocumentation {
    fun generateBasicDocForElement(element: PhelSymbol): String = categorizeSymbol(element)

    private fun categorizeSymbol(element: PhelSymbol): String {
        if (PhelSymbolAnalyzer.isParameterReference(element)) return "Function Argument"

        if (PhelSymbolAnalyzer.isDefinition(element)) {
            if (PhelSymbolAnalyzer.isFunctionParameter(element)) return "Function Parameter"
            if (PhelSymbolAnalyzer.isLetBinding(element)) return "Let Binding"

            val kind = PhelDefinitionKind.fromKeyword(PhelPsiUtils.getDefiningKeyword(element)) ?: return "Definition"
            return if (kind == PhelDefinitionKind.DECLARATION) kind.title else "${kind.title} Definition"
        }

        return "Symbol"
    }

}
