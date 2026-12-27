package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelLiteral
import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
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

        return when (PhelFormWalker.headName(function) ?: return null) {
            "fn" -> vectorAt(children, if (PhelPsiUtils.asSymbol(children.getOrNull(1)) == null) 1 else 2)
            in PhelSpecialForms.FUNCTION_DEFINING -> children.drop(2).firstOrNull { !isSignaturePrelude(it) } as? PhelVec
            DEFMETHOD -> vectorAt(children, 3)
            ARE -> vectorAt(children, 1)
            else -> if (function is PhelList && isNamedFunction(function)) vectorAt(children, 1) else null
        }
    }

    private fun vectorAt(forms: List<PhelForm>, index: Int): PhelVec? = forms.getOrNull(index) as? PhelVec

    /**
     * A docstring or a metadata map can stand before the parameter vector, and nothing else.
     * A vector inside the map, as in `{:see-also ["assoc"]}`, is not the parameters.
     */
    private fun isSignaturePrelude(form: PsiElement): Boolean = form is PhelLiteral || form is PhelMap

    /**
     * The parameter vector directly in [functionList], or else the first form of each `([params] body)` arity.
     * A function has one or the other, so `([1 2] 0)` in the body of the first kind is a call.
     */
    fun parameterVectorsOf(functionList: PhelList): List<PhelVec> {
        findParameterVector(functionList)?.let { return listOf(it) }

        return PhelPsiUtils.activeForms(functionList).mapNotNull(::parametersOfArity)
    }

    /**
     * What is written in each of [vectors]. Nothing at all when a bracket is missing: a vector then holds what stands
     * behind it too.
     */
    fun parameterListsOf(vectors: List<PhelVec>): List<List<String>> {
        if (!vectors.all(PhelReadForms::hasMatchingBrackets)) return emptyList()

        return vectors.map { vector -> PhelPsiUtils.activeForms(vector).map { it.text } }
    }

    /** The `[x]` of `([x] body)`. Only the first form counts: the body can hold a call such as `((fn [x] x) m)`. */
    fun parametersOfArity(form: PsiElement): PhelVec? =
        if (form is PhelList) PhelPsiUtils.activeForms(form).firstOrNull() as? PhelVec else null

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
        if (PhelPsiUtils.activeForms(list).firstOrNull() !== paramVec) return false
        val function = PhelFormWalker.enclosingLists(list).firstOrNull() ?: return false

        return declaresParameters(function) && parameterVectorsOf(function).any { it === paramVec }
    }

    /** True anywhere in a parameter vector, as for the `&` of `(fn [[x & more]] ...)`. */
    fun isInParameterVector(symbol: PhelSymbol): Boolean =
        PhelFormWalker.ancestorsOf(symbol).takeWhile { it !is PhelList }.any { it is PhelVec && isParameterVector(it) }

    /** True for a list that takes parameters: a function, a `defmethod`, or the `are` of a test. */
    fun declaresParameters(list: PhelList): Boolean =
        PhelFormWalker.headName(list) in WITH_PARAMETERS || isNamedFunction(list)

    /**
     * False for a list that only reads like a call: quoted data, a function of a type or of a `letfn`, or the types in
     * `^{:tag (int string)}`.
     */
    fun isCall(list: PhelList): Boolean =
        !isNamedFunction(list) && !PhelFormWalker.isQuotedData(list) &&
                PhelFormWalker.headSymbol(list)?.let(PhelTypeTags::isTypeTag) != true

    /** Whether [symbol] is what a call calls: the `f` of `(f x)` and of `#(f %)`. */
    fun isCalled(symbol: PhelSymbol): Boolean {
        val call = PhelFormWalker.enclosingCalls(symbol).firstOrNull() ?: return false

        return PhelFormWalker.headSymbol(call) === symbol && (call !is PhelList || isCall(call))
    }

    /** `(area [this] ...)` in a type and `(twice [x] ...)` in a `letfn` read like calls, and declare a function. */
    fun isNamedFunction(list: PhelList): Boolean {
        val holder = PhelFormWalker.enclosingLists(list).firstOrNull() ?: return false
        if (PhelFormWalker.headText(holder) in PhelSpecialForms.METHOD_HOLDING) return list.parent === holder

        return PhelNamedLocals.isLetfnFunction(list)
    }

    /** The `getIterator` of `(reify \IteratorAggregate (getIterator [this] ...))` names a method of the interface. */
    fun isMethodName(symbol: PhelSymbol): Boolean {
        val function = PhelFormWalker.enclosingLists(symbol).firstOrNull() ?: return false

        return PhelFormWalker.headSymbol(function) === symbol && isNamedFunction(function)
    }
}
