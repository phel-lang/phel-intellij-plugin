package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Whether a name is bound locally — by an enclosing `let`/`loop`/`for`/`binding`, or as a function
 * parameter — at the point [symbol] appears.
 *
 * Both the arity inspection and the parameter-hint provider need this to suppress output for a name
 * that shadows a same-named core function, and had identical copies of it.
 */
internal object PhelLocalBindingScope {

    fun resolvesToLocalBinding(symbol: PhelSymbol, name: String): Boolean =
        PhelFormWalker.enclosingCalls(symbol).any { call ->
            if (PhelFormWalker.headText(call) in PhelSpecialForms.LET_LIKE) letBinds(call, name)
            else call is PhelList && functionBinds(call, name)
        }

    private fun letBinds(let: PsiElement, name: String): Boolean {
        val bindingVec = PhelPsiUtils.activeForms(let).getOrNull(1) as? PhelVec ?: return false
        return name in PhelDestructuringAnalyzer.letBoundNames(bindingVec)
    }

    private fun functionBinds(list: PhelList, name: String): Boolean {
        if (PhelNamedLocals.of(list).any { it.text == name }) return true
        if (!PhelParameterAnalyzer.declaresParameters(list)) return false

        return PhelParameterAnalyzer.parameterVectorsOf(list).any { name in PhelDestructuringAnalyzer.parameterNames(it) }
    }
}
