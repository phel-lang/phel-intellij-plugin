package org.phellang.completion.engine.locals

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelAccess
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol

/** An enclosing list form paired with the text of its head symbol, e.g. `let` in `(let [x 1] ...)`. */
internal data class PhelEnclosingForm(val list: PhelList, val head: String)

/**
 * Walks the list forms enclosing a completion position, innermost first.
 */
internal object PhelEnclosingForms {

    fun from(position: PsiElement): Sequence<PhelEnclosingForm> =
        generateSequence(position.parent) { it.parent }.mapNotNull(::headedList)

    /** A list whose first child is a symbol; anything else heads no form we can name. */
    private fun headedList(element: PsiElement): PhelEnclosingForm? {
        val list = element as? PhelList ?: return null
        val head = list.children.firstOrNull() ?: return null
        if (head !is PhelSymbol && head !is PhelAccess) return null

        return PhelEnclosingForm(list, head.text)
    }
}
