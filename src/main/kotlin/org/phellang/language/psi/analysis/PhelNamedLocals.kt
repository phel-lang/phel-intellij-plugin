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
    private const val THREAD_AS = "as->"

    /** The names [call] introduces for what is inside it. */
    fun of(call: PsiElement): List<PhelSymbol> = when (PhelFormWalker.headText(call)) {
        "fn" -> listOfNotNull((call as? PhelList)?.let(::selfNameOf))
        LETFN -> letfnFunctions(call).mapNotNull { PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(it).firstOrNull()) }
        THREAD_AS -> listOfNotNull(symbolAt(call, if (PhelThreadedSteps.isCompletedInFront(call)) 1 else 2))
        "catch" -> listOfNotNull(symbolAt(call, 2))
        else -> emptyList()
    }

    /** Those of [of] that [element] sees: the first `x` of `(as-> x x ...)` is an outer one. */
    fun visibleFrom(element: PsiElement, call: PsiElement): List<PhelSymbol> =
        if (PhelFormWalker.headText(call) != THREAD_AS) of(call)
        else of(call).filter { it.textRange.startOffset <= element.textRange.startOffset }

    /** The `self` of `(fn self [x] …)`, the name the function has in its own body, or null for an anonymous one. */
    fun selfNameOf(functionList: PhelList): PhelSymbol? {
        val forms = PhelPsiUtils.activeForms(functionList)
        if (forms.firstOrNull()?.let(PhelFormWalker::symbolTextOf) != "fn") return null

        return PhelPsiUtils.asSymbol(forms.getOrNull(1))
    }

    /** True when [symbol] is such a name where it is introduced, not where it is read. */
    fun isIntroducedAt(symbol: PhelSymbol): Boolean =
        PhelFormWalker.enclosingCalls(symbol).take(2).any { call -> of(call).any { it === symbol } }

    /** The innermost local called [name] around [element]. */
    fun find(element: PsiElement, name: String): PhelSymbol? =
        PhelFormWalker.enclosingCalls(element).firstNotNullOfOrNull { call -> of(call).firstOrNull { it.text == name } }

    /** True for the `(twice [x] ...)` of a `letfn`. */
    fun isLetfnFunction(list: PhelList): Boolean {
        val letfn = PhelFormWalker.enclosingCalls(list).firstOrNull() ?: return false

        return PhelFormWalker.headText(letfn) == LETFN && letfnFunctions(letfn).any { it === list }
    }

    private fun letfnFunctions(letfn: PsiElement): List<PhelList> =
        (PhelPsiUtils.activeForms(letfn).getOrNull(1) as? PhelVec)
            ?.let { PhelPsiUtils.activeForms(it).filterIsInstance<PhelList>() }
            .orEmpty()

    private fun symbolAt(call: PsiElement, index: Int): PhelSymbol? =
        PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(call).getOrNull(index))
}
