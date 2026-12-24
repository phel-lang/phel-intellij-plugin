package org.phellang.refactoring.extract

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.references.PhelLocalScopeResolver

/**
 * The locals an expression uses but does not itself bind: the parameter list a function extracted
 * from it must take.
 *
 * A name qualifies when the binding it leads to lies outside the expression. So the second `x` of
 * `(let [x (+ x 1)] x)`, which reads the `x` around the `let`, makes one of it.
 *
 * Globals, stdlib names and `(:require)`d functions are not free variables: they resolve the same
 * from anywhere in the file, so the extracted function reaches them without help.
 */
internal object PhelFreeVariables {

    /** In first-appearance order, so the generated parameter list reads like the expression does. */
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
