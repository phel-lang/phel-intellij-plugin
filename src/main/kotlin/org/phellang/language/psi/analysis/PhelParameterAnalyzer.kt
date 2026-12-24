package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelLiteral
import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.utils.PhelPsiUtils

internal object PhelParameterAnalyzer {

    private const val DEFMETHOD = "defmethod"
    private const val ARE = "are"

    /** The heads of the lists that take parameters. `are` is the table of a test. */
    val WITH_PARAMETERS: Set<String> = PhelSpecialForms.FUNCTION_DEFINING + DEFMETHOD + ARE

    /**
     * The parameter vector that stands directly in [function]: `(fn [x] ...)`, `(fn self [x] ...)`,
     * `(defn f "doc" {:meta 1} [x] ...)`, `(defmethod area :circle [x] ...)`. Null for a function with several arities.
     */
    fun findParameterVector(function: PsiElement): PhelVec? {
        val children = PhelPsiUtils.activeForms(function)
        val functionType = children.firstOrNull()?.let(PhelFormWalker::symbolTextOf) ?: return null

        return when (functionType) {
            "fn" -> vectorAt(children, if (PhelPsiUtils.asSymbol(children.getOrNull(1)) == null) 1 else 2)
            in PhelSpecialForms.FUNCTION_DEFINING -> children.drop(2).firstOrNull { !isSignaturePrelude(it) }?.let(::vectorIn)
            DEFMETHOD -> vectorAt(children, 3)
            ARE -> vectorAt(children, 1)
            else -> if (function is PhelList && isNamedFunction(function)) vectorAt(children, 1) else null
        }
    }

    private fun vectorAt(forms: List<PhelForm>, index: Int): PhelVec? = forms.getOrNull(index)?.let(::vectorIn)

    private fun vectorIn(form: PsiElement): PhelVec? = PhelPsiUtils.unwrapped(form) as? PhelVec

    /**
     * A docstring or a metadata map can stand before the parameter vector, and nothing else.
     * A vector inside the map, as in `{:see-also ["assoc"]}`, is not the parameters.
     */
    private fun isSignaturePrelude(form: PsiElement): Boolean {
        val node = PhelPsiUtils.unwrapped(form)
        return node is PhelLiteral || node is PhelMap
    }

    /**
     * The parameter vector directly in [functionList], or else the first form of each `([params] body)` arity.
     * A function has one or the other, so `([1 2] 0)` in the body of the first kind is a call.
     */
    fun parameterVectorsOf(functionList: PhelList): List<PhelVec> {
        findParameterVector(functionList)?.let { return listOf(it) }

        return PhelPsiUtils.activeForms(functionList).mapNotNull(::parametersOfArity)
    }

    /** The `[x]` of `([x] body)`. Only the first form counts: the body can hold a call such as `((fn [x] x) m)`. */
    fun parametersOfArity(form: PsiElement): PhelVec? {
        val arity = PhelPsiUtils.unwrapped(form) as? PhelList ?: return null

        return PhelPsiUtils.activeForms(arity).firstOrNull()?.let(::vectorIn)
    }

    /** The parameter vectors of [functionList] whose names [element] sees: of several arities, only that of its own. */
    fun parameterVectorsAround(element: PsiElement, functionList: PhelList): List<PhelVec> {
        if (!declaresParameters(functionList)) return emptyList()

        return parameterVectorsOf(functionList).filter { vector ->
            PsiTreeUtil.isAncestor(PhelFormWalker.enclosingLists(vector).first(), element, false)
        }
    }

    /**
     * True for a function's parameter vector, also that of one arity of several: `(defn name ([] body) ([x] body))`.
     */
    fun isParameterVector(paramVec: PhelVec): Boolean {
        val list = PhelFormWalker.enclosingLists(paramVec).firstOrNull() ?: return false
        if (declaresParameters(list) && findParameterVector(list) === paramVec) return true
        if (PhelPsiUtils.activeForms(list).firstOrNull()?.let(::vectorIn) !== paramVec) return false
        val function = PhelFormWalker.enclosingLists(list).firstOrNull() ?: return false

        return declaresParameters(function) && parameterVectorsOf(function).any { it === paramVec }
    }

    /** True anywhere in a parameter vector, as for the `&` of `(fn [[x & more]] ...)`. */
    fun isInParameterVector(symbol: PhelSymbol): Boolean =
        PhelFormWalker.ancestorsOf(symbol).takeWhile { it !is PhelList }.any { it is PhelVec && isParameterVector(it) }

    /** True for a list that takes parameters: a function, a `defmethod`, or the `are` of a test. */
    fun declaresParameters(list: PhelList): Boolean =
        PhelFormWalker.headText(list) in WITH_PARAMETERS || isNamedFunction(list)

    /** `(area [this] ...)` in a type and `(twice [x] ...)` in a `letfn` read like calls, and declare a function. */
    fun isNamedFunction(list: PhelList): Boolean {
        val holder = PhelFormWalker.enclosingLists(list).firstOrNull() ?: return false
        if (PhelFormWalker.headText(holder) in PhelSpecialForms.METHOD_HOLDING) return list.parent === holder

        return PhelNamedLocals.isLetfnFunction(list)
    }
}
