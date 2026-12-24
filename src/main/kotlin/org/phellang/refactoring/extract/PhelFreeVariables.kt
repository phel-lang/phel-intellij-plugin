package org.phellang.refactoring.extract

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.references.PhelLocalScopeResolver

/**
 * The locals an expression uses but does not bind: the parameters of a function extracted from it. In
 * `(let [x (+ x 1)] x)` the second `x` is one, since it reads an `x` around the `let`.
 */
internal object PhelFreeVariables {

    /** In the order of first appearance. */
    fun of(expression: PhelForm): List<String> = PsiTreeUtil.findChildrenOfType(expression, PhelSymbol::class.java)
        // `^atom` names a type, not the `atom` binding it spells, so it needs no parameter.
        .filterNot(PhelTypeTags::isTypeTag)
        .filter { isBoundOutside(expression, it) }
        .map { it.text }
        .distinct()

    private fun isBoundOutside(expression: PhelForm, symbol: PhelSymbol): Boolean {
        val binder = PhelLocalScopeResolver.binderOf(symbol, symbol.text) ?: return false

        return !PsiTreeUtil.isAncestor(expression, binder, false)
    }
}
