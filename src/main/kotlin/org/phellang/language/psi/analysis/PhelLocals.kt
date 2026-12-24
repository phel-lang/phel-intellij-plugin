package org.phellang.language.psi.analysis

import org.phellang.language.psi.PhelSymbol

/** Leads from a symbol to the local it means. */
internal object PhelLocals {

    /** The local that [symbol] introduces or reads, or null when it means something else. */
    fun of(symbol: PhelSymbol): PhelLocal? = PhelTopLevelForm.around(symbol)?.locals?.get(symbol)
}
