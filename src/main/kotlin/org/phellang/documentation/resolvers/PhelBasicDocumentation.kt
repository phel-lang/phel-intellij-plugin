package org.phellang.documentation.resolvers

import org.phellang.language.psi.analysis.PhelLocal
import org.phellang.language.psi.analysis.PhelLocals
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.PhelDefinitionKind
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer

object PhelBasicDocumentation {
    fun generateBasicDocForElement(element: PhelSymbol): String = categorizeSymbol(element)

    private fun categorizeSymbol(element: PhelSymbol): String {
        PhelLocals.of(element)?.let { local ->
            val isArgument = local.kind == PhelLocal.Kind.PARAMETER && local.binder !== element
            return if (isArgument) "Function Argument" else local.kind.title
        }

        if (PhelSymbolAnalyzer.isDefinition(element)) {
            val kind = PhelDefinitionKind.fromKeyword(PhelPsiUtils.getDefiningKeyword(element)) ?: return "Definition"
            return if (kind == PhelDefinitionKind.DECLARATION) kind.title else "${kind.title} Definition"
        }

        return "Symbol"
    }

}
