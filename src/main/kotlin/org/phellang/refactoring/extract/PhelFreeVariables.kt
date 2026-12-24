package org.phellang.refactoring.extract

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer
import org.phellang.language.psi.analysis.PhelLocalBindingScope

/**
 * The locals an expression uses but does not itself bind — the parameter list a function extracted
 * from it must take.
 *
 * A name qualifies when it resolves to a local binding *and* nothing inside the expression binds it.
 * The first half is [PhelLocalBindingScope], which is what already decides that a shadowing local is
 * a different function from the stdlib name it shadows; the second is what keeps a `let` written
 * inside the selection from being passed in as an argument to itself.
 *
 * Globals, stdlib names and `(:require)`d functions are not free variables: they resolve the same
 * from anywhere in the file, so the extracted function reaches them without help.
 */
internal object PhelFreeVariables {

    /** In first-appearance order, so the generated parameter list reads like the expression does. */
    fun of(expression: PhelForm): List<String> {
        val free = LinkedHashSet<String>()

        for (symbol in PsiTreeUtil.findChildrenOfType(expression, PhelSymbol::class.java)) {
            // `^atom` names a type, not the `atom` binding it spells, so it needs no parameter.
            if (PhelTypeTags.isTypeTag(symbol)) continue
            val name = symbol.text ?: continue
            if (isBindingSite(symbol)) continue
            if (!PhelLocalBindingScope.resolvesToLocalBinding(symbol, name)) continue
            if (PhelLocalBindingScope.isBoundWithin(expression, symbol, name)) continue

            free.add(name)
        }

        return free.toList()
    }

    /**
     * True when [symbol] is being introduced here rather than read.
     *
     * The symbol has to be a name the binding vector introduces, which for a `let` means the
     * pattern half of a pair. Treating every symbol inside one as bound made `n` in
     * `(let [a (* n 2)] …)` a binding rather than the free variable it is, so the extracted function
     * took `a` and not `n`.
     */
    private fun isBindingSite(symbol: PhelSymbol): Boolean {
        val bindingVector = PhelDestructuringAnalyzer.enclosingBindingVector(symbol) ?: return false

        return PhelDestructuringAnalyzer.declares(bindingVector, symbol)
    }
}
