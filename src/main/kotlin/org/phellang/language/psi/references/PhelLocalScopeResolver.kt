package org.phellang.language.psi.references

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelBindingVector
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelNamedLocals
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Resolves a symbol to a binding introduced in an enclosing scope: a `let`-like binding vector, or a
 * function's parameter vector.
 */
internal object PhelLocalScopeResolver {

    /** The forms with an `else` that runs without the binding, and where it is: `(if-let [x v] then else)`. */
    private val WITH_ELSE = setOf("if-let", "if-some")
    private const val ELSE_INDEX = 3

    /** The nearest enclosing binding or parameter that declares [symbolName] where [symbol] is, or null. A quoted name reads none. */
    fun resolve(symbol: PhelSymbol, symbolName: String): PsiElement? =
        bindersOf(symbol, symbolName).firstOrNull { it is PhelSymbol }?.takeUnless { PhelFormWalker.isQuotedData(symbol) }

    /** What binds [symbolName] where [symbol] is: as [resolve], or the keyword that names it in `{:keys [:id]}`. */
    fun binderOf(symbol: PhelSymbol, symbolName: String): PsiElement? =
        bindersOf(symbol, symbolName).firstOrNull()?.takeUnless { PhelFormWalker.isQuotedData(symbol) }

    /** Everything that binds [symbolName] around [symbol], the one it leads to first. */
    private fun bindersOf(symbol: PhelSymbol, symbolName: String): Sequence<PsiElement> = sequence {
        for (call in PhelFormWalker.enclosingCalls(symbol)) {
            // Of a name bound twice in one vector, the last counts.
            yieldAll(bindersIn(letPatternsAround(call, symbol), symbolName).asReversed())
            // A parameter hides the function's own name, `(fn x [x] x)`, so the parameters are asked first.
            yieldAll(bindersIn(parameterPatternsAround(call, symbol), symbolName))
            yieldAll(PhelNamedLocals.visibleFrom(symbol, call).filter { it.text == symbolName })
        }
    }

    /** A pattern may destructure, so every name it introduces is a candidate. */
    private fun bindersIn(patterns: List<PhelForm>, symbolName: String): List<PsiElement> =
        patterns.flatMap(PhelDestructuringAnalyzer::binders).filter { symbolName == PhelDestructuringAnalyzer.nameBoundBy(it) }

    /** The patterns in the binding vector of [letForm] whose names [symbol] sees. */
    private fun letPatternsAround(letForm: PsiElement, symbol: PhelSymbol): List<PhelForm> {
        val head = PhelFormWalker.headText(letForm)
        if (head !in PhelSpecialForms.LET_LIKE) return emptyList()

        val forms = PhelPsiUtils.activeForms(letForm)
        val bindingsVec = forms.getOrNull(1) as? PhelVec ?: return emptyList()
        val otherwise = forms.getOrNull(ELSE_INDEX).takeIf { head in WITH_ELSE }
        if (otherwise != null && PsiTreeUtil.isAncestor(otherwise, symbol, false)) return emptyList()

        return PhelBindingVector.patternsVisibleFrom(bindingsVec, symbol)
    }

    private fun parameterPatternsAround(call: PsiElement, symbol: PhelSymbol): List<PhelForm> =
        (call as? PhelList)?.let { PhelParameterAnalyzer.parameterVectorsAround(symbol, it) }.orEmpty()
            .flatMap(PhelDestructuringAnalyzer::parameterPatterns)
}
