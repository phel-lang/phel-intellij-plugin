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

    const val LETFN = "letfn"
    const val THREAD_AS = "as->"
    const val CATCH = "catch"

    /** The names [call] introduces for what is inside it. */
    fun of(call: PsiElement): List<PhelSymbol> = when (PhelFormWalker.headText(call)) {
        "fn" -> listOfNotNull(selfNameOf(call))
        LETFN -> letfnFunctions(call).mapNotNull { nameAt(it, 0) }
        THREAD_AS -> listOfNotNull(nameAt(call, if (PhelThreadedSteps.isCompletedInFront(call)) 1 else 2))
        CATCH -> listOfNotNull(nameAt(call, 2))
        else -> emptyList()
    }

    /** The `self` of `(fn self [x] ...)`, or null for an anonymous function. */
    fun selfNameOf(function: PsiElement): PhelSymbol? =
        if (PhelFormWalker.headText(function) == "fn") nameAt(function, 1) else null

    /** True for the `(twice [x] ...)` of a `letfn`. */
    fun isLetfnFunction(list: PhelList): Boolean {
        val letfn = PhelFormWalker.enclosingCalls(list).firstOrNull() ?: return false

        return PhelFormWalker.headText(letfn) == LETFN && letfnFunctions(letfn).any { it === list }
    }

    private fun letfnFunctions(letfn: PsiElement): List<PhelList> =
        (PhelPsiUtils.activeForms(letfn).getOrNull(1) as? PhelVec)
            ?.let { PhelPsiUtils.activeForms(it).filterIsInstance<PhelList>() }
            ?.filterNot(PhelFormWalker::isUnquoted)
            .orEmpty()

    private fun nameAt(call: PsiElement, index: Int): PhelSymbol? =
        PhelFormWalker.nameIntroducedBy(PhelPsiUtils.activeForms(call).getOrNull(index))
}
