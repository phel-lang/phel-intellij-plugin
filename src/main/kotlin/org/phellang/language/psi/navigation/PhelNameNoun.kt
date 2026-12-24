package org.phellang.language.psi.navigation

import org.phellang.language.psi.PhelDefinitionKind
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelLocals
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.language.psi.utils.PhelPsiUtils

/** What [symbol] is the name of, such as a `function` or a `field`, or null when that is not known. */
internal fun nounOf(symbol: PhelSymbol): String? {
    PhelLocals.of(symbol)?.let { return it.kind.noun }
    if (!PhelSymbolAnalyzer.isDefinition(symbol)) return null

    return PhelDefinitionKind.fromKeyword(PhelPsiUtils.getDefiningKeyword(symbol))?.noun
}
