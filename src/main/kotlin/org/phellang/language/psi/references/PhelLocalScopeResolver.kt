package org.phellang.language.psi.references

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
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
        PhelFormWalker.enclosingCalls(symbol).firstNotNullOfOrNull { call ->
            findInLetBindings(call, symbol, symbolName) ?: findInFunction(call, symbol, symbolName)
        }?.takeUnless { PhelFormWalker.isQuotedData(symbol) }

    /**
     * The binding named [symbolName] in [letForm]'s binding vector.
     *
     * Only forms whose second element is a `[name value …]` vector are relevant. `catch` was once
     * listed here but its second element is the exception class, so it never matched; `when-let` was
     * missing, so its bindings failed to resolve. The shared [PhelSpecialForms.LET_LIKE] set fixes both.
     */
    private fun findInLetBindings(letForm: PsiElement, symbol: PhelSymbol, symbolName: String): PsiElement? {
        val head = PhelFormWalker.headText(letForm)
        if (head !in PhelSpecialForms.LET_LIKE) return null

        val forms = PhelPsiUtils.activeForms(letForm)
        val bindingsVec = forms.getOrNull(1) as? PhelVec ?: return null
        val otherwise = forms.getOrNull(ELSE_INDEX).takeIf { head in WITH_ELSE }
        if (otherwise != null && PsiTreeUtil.isAncestor(otherwise, symbol, false)) return null

        // A pattern may destructure, so every name it introduces is a candidate. Reading the first
        // symbol found inside the entry used to resolve only `a` of `[a b]`. Of a name bound twice, the last counts.
        return PhelBindingVector.patternsVisibleFrom(bindingsVec, symbol)
            .flatMap(PhelDestructuringAnalyzer::boundSymbols)
            .lastOrNull { symbolName == PhelDestructuringAnalyzer.localNameOf(it) }
    }

    /** A parameter hides the function's own name, `(fn x [x] x)`, so the parameters are asked first. */
    private fun findInFunction(call: PsiElement, symbol: PhelSymbol, symbolName: String): PsiElement? =
        (call as? PhelList)?.let { PhelParameterAnalyzer.parameterVectorsAround(symbol, it) }.orEmpty()
            .flatMap(PhelDestructuringAnalyzer::parameterSymbols)
            .firstOrNull { symbolName == PhelDestructuringAnalyzer.localNameOf(it) }
            ?: PhelNamedLocals.visibleFrom(symbol, call).firstOrNull { it.text == symbolName }
}
