package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * The locals a form introduces by writing their name, rather than in a binding or a parameter vector.
 *
 * | Form                            | Local                                 |
 * |---------------------------------|---------------------------------------|
 * | `(fn self [x] ...)`             | `self`, the function itself           |
 * | `(letfn [(twice [x] ...)] ...)` | `twice`, there and in the other ones  |
 * | `(as-> expr value ...)`         | `value`                               |
 * | `(catch Exception e ...)`       | `e`                                   |
 */
internal object PhelNamedLocals {

    private const val LETFN = "letfn"

    /** The names [list] introduces for what is inside it. */
    fun of(list: PhelList): List<PhelSymbol> = when (PhelFormWalker.headText(list)) {
        "fn" -> listOfNotNull(PhelParameterAnalyzer.selfNameOf(list))
        LETFN -> letfnFunctions(list).mapNotNull { PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(it).firstOrNull()) }
        "as->" -> listOfNotNull(symbolAt(list, if (PhelThreadedSteps.isCompletedInFront(list)) 1 else 2))
        "catch" -> listOfNotNull(symbolAt(list, 2))
        else -> emptyList()
    }

    /** True when [symbol] is such a name where it is introduced, not where it is read. */
    fun isIntroducedAt(symbol: PhelSymbol): Boolean =
        PhelFormWalker.enclosingLists(symbol).take(2).any { list -> of(list).any { it === symbol } }

    /** The innermost local called [name] around [element]. */
    fun find(element: PsiElement, name: String): PhelSymbol? =
        PhelFormWalker.enclosingLists(element).firstNotNullOfOrNull { list -> of(list).firstOrNull { it.text == name } }

    /** True for the `(twice [x] ...)` of a `letfn`. */
    fun isLetfnFunction(list: PhelList): Boolean {
        val letfn = PhelFormWalker.enclosingLists(list).firstOrNull() ?: return false

        return PhelFormWalker.headText(letfn) == LETFN && letfnFunctions(letfn).any { it === list }
    }

    private fun letfnFunctions(letfn: PhelList): List<PhelList> =
        (PhelPsiUtils.activeForms(letfn).getOrNull(1) as? PhelVec)
            ?.let { PhelPsiUtils.activeForms(it).filterIsInstance<PhelList>() }
            .orEmpty()

    private fun symbolAt(list: PhelList, index: Int): PhelSymbol? =
        PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(list).getOrNull(index))
}
