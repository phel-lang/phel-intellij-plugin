package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.utils.PhelPsiUtils

/** Finds the vector that declares a symbol: a let-like form's binding vector or a function's parameter vector. */
internal object PhelBindingSites {

    private const val REST_MARKER = "&"

    /** A vector that introduces names, and whether it pairs them with values. */
    data class BindingVector(val vector: PhelVec, val isLetLike: Boolean) {
        /** The symbols the vector binds, in source order. */
        val boundSymbols: List<PhelSymbol>
            get() =
                if (isLetLike) PhelDestructuringAnalyzer.letBoundSymbols(vector)
                else PhelDestructuringAnalyzer.parameterSymbols(vector)
    }

    /**
     * True when [symbol] is declared in the parameter vector of a function-defining form, at any
     * depth of destructuring: `x` in `(fn [x] …)`, `(fn [[x y]] …)` and `(fn [{x :x}] …)` alike.
     *
     * `&` is a marker rather than a name, so it is never *bound*; it still counts as being in the
     * parameter vector unless [excludeSymbols] rules it out, which is how the variadic-marker
     * highlighting finds it.
     */
    fun isFunctionParameter(symbol: PhelSymbol, excludeSymbols: Set<String>): Boolean {
        val text = symbol.text ?: return false
        if (text in excludeSymbols) return false

        val bindingVector = enclosingBindingVector(symbol) ?: return false
        if (bindingVector.isLetLike) return false

        return text == REST_MARKER || declares(bindingVector, symbol)
    }

    /**
     * The innermost vector enclosing [element] that introduces names, or null when [element] is not
     * inside one.
     *
     * A nested pattern is itself a vector, so the *nearest* `PhelVec` is the wrong one to ask: for
     * `x` in `(fn [[x y]] …)` it is `[x y]`, which declares nothing on its own. The walk climbs
     * until it reaches a vector that is a let-like form's binding vector or a function's parameter
     * vector, passing through ordinary body vectors on the way.
     */
    fun enclosingBindingVector(element: PsiElement): BindingVector? {
        var vector = PsiTreeUtil.getParentOfType(element, PhelVec::class.java)

        while (vector != null) {
            classifyVector(vector)?.let { return it }
            vector = PsiTreeUtil.getParentOfType(vector, PhelVec::class.java)
        }

        return null
    }

    /** True when [symbol] is one of the names [vector] introduces: a declaration, not a read. */
    fun declares(vector: BindingVector, symbol: PhelSymbol): Boolean = vector.boundSymbols.any { it === symbol }

    private fun classifyVector(vector: PhelVec): BindingVector? {
        val call = PhelFormWalker.enclosingCalls(vector).firstOrNull() ?: return null
        val forms = PhelPsiUtils.activeForms(call)
        val head = PhelPsiUtils.asSymbol(forms.firstOrNull())?.text

        if (head in PhelSpecialForms.LET_LIKE && PhelFormWalker.isSameOrWrapperOf(forms.getOrNull(1), vector)) {
            return BindingVector(vector, isLetLike = true)
        }
        if (PhelParameterAnalyzer.isParameterVector(vector)) {
            return BindingVector(vector, isLetLike = false)
        }

        return null
    }
}
