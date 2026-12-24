package org.phellang.language.psi.analysis

import com.intellij.openapi.util.Key
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelLiteral
import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi

/** Everything about function parameters: locating the parameter vector, and naming what it binds. */
internal object PhelParameterAnalyzer {

    private val FUNCTION_PARAMS_KEY: Key<CachedValue<Set<String>>> = Key.create("phel.functionParameters")

    private val FUNCTION_DEFINING_FORMS = PhelSpecialForms.FUNCTION_DEFINING

    /**
     * True when [symbol] is declared in the parameter vector of a function-defining form, at any
     * depth of destructuring — `x` in `(fn [x] …)`, `(fn [[x y]] …)` and `(fn [{x :x}] …)` alike.
     *
     * `&` is a marker rather than a name, so it is never *bound*; it still counts as being in the
     * parameter vector unless [excludeSymbols] rules it out, which is how the variadic-marker
     * highlighting finds it.
     */
    fun isFunctionParameter(symbol: PhelSymbol, excludeSymbols: Set<String>): Boolean {
        val text = symbol.text ?: return false
        if (text in excludeSymbols) return false

        val bindingVector = PhelDestructuringAnalyzer.enclosingBindingVector(symbol) ?: return false
        if (bindingVector.isLetLike) return false

        return text == REST_MARKER || PhelDestructuringAnalyzer.declares(bindingVector, symbol)
    }

    /** The parameter names visible to [symbol] from the functions around it, empty when outside one. */
    fun parametersInScopeOf(symbol: PhelSymbol): Set<String> =
        PhelFormWalker.enclosingLists(symbol).filter(::declaresParameters).flatMapTo(mutableSetOf(), ::parameterNamesOf)

    /**
     * The parameter vector a function-defining form declares.
     *
     * `fn` carries it first, or after the name it may give itself, `(fn self [params] …)`; `defn` and
     * friends carry the first vector after the name, past any docstring or metadata;
     * `(defn name "doc" {:meta} [params] …)`. `(defmethod name :dispatch [params] …)` has it fourth.
     */
    @JvmStatic
    fun findParameterVector(functionList: PhelList): PhelVec? {
        val children = PhelPsiUtils.activeForms(functionList)
        val functionType = children.firstOrNull()?.let(PhelFormWalker::symbolTextOf) ?: return null

        return when (functionType) {
            "fn" -> vectorAt(children, if (selfNameOf(functionList) == null) 1 else 2)
            in FUNCTION_DEFINING_FORMS -> children.drop(2).firstOrNull { !isSignaturePrelude(it) }?.let(::vectorIn)
            DEFMETHOD -> vectorAt(children, 3)
            ARE -> vectorAt(children, 1)
            else -> if (isNamedFunction(functionList)) vectorAt(children, 1) else null
        }
    }

    private fun vectorAt(forms: List<PhelForm>, index: Int): PhelVec? = forms.getOrNull(index)?.let(::vectorIn)

    private fun vectorIn(form: PsiElement): PhelVec? = PhelFormWalker.unwrapped(form) as? PhelVec

    /** The `self` of `(fn self [x] …)`, the name the function has in its own body, or null for an anonymous one. */
    fun selfNameOf(functionList: PhelList): PhelSymbol? {
        val forms = PhelPsiUtils.activeForms(functionList)
        if (forms.firstOrNull()?.let(PhelFormWalker::symbolTextOf) != "fn") return null

        return PhelPsiUtils.asSymbol(forms.getOrNull(1))
    }

    /**
     * A docstring or a metadata map may sit between the name and the parameter vector; nothing else
     * may. Skipping them explicitly is what keeps a vector *inside* the metadata — Phel's standard
     * library writes `{:see-also ["update-in" "assoc"]}` on most of its definitions — from being
     * taken for the parameter vector, or from ending the search before the real one is reached.
     *
     * Only the form's own node is judged, through [PhelFormWalker.unwrapped]. Judging a form by
     * what it *contains* took `[{:id id}]`, a parameter vector whose first entry destructures a
     * map, for the metadata map, and the function lost its parameters.
     */
    private fun isSignaturePrelude(form: PsiElement): Boolean {
        val node = PhelFormWalker.unwrapped(form)
        return node is PhelLiteral || node is PhelMap
    }

    /** Names bound by every arity of [functionList]. Cached: highlighting asks once per symbol. */
    private fun parameterNamesOf(functionList: PhelList): Set<String> =
        cachedPerPsi(functionList, FUNCTION_PARAMS_KEY) { computeParameterNames(functionList) }

    private fun computeParameterNames(functionList: PhelList): Set<String> =
        parameterVectorsOf(functionList).flatMapTo(mutableSetOf()) { namesIn(it) }

    /**
     * Every parameter vector [functionList] declares: the one sitting directly in the list, or else the
     * head vector of each `([params] body)` arity list. A function has one or the other, so `([1 2] 0)` in
     * the body of the first kind is a call.
     */
    fun parameterVectorsOf(functionList: PhelList): List<PhelVec> {
        findParameterVector(functionList)?.let { return listOf(it) }

        // An arity list's *head* must itself be the vector: a deep search would also claim the
        // parameter vector of a call like `((fn [x] x) m)` sitting in the body.
        return PhelPsiUtils.activeForms(functionList)
            .mapNotNull { PhelFormWalker.unwrapped(it) as? PhelList }
            .mapNotNull { arity -> PhelPsiUtils.activeForms(arity).firstOrNull()?.let(::vectorIn) }
    }

    /** The parameter vectors of [functionList] whose names [element] sees: of several arities, only the one it is in. */
    fun parameterVectorsAround(element: PsiElement, functionList: PhelList): List<PhelVec> {
        if (!declaresParameters(functionList)) return emptyList()

        return parameterVectorsOf(functionList).filter { vector ->
            PsiTreeUtil.isAncestor(PhelFormWalker.enclosingLists(vector).first(), element, false)
        }
    }

    /** Every name the vector binds, destructured ones included; `&` marks a rest parameter rather than naming one. */
    private fun namesIn(paramVec: PhelVec): List<String> =
        PhelDestructuringAnalyzer.parameterNames(paramVec).filter { it.isNotEmpty() }

    private const val REST_MARKER = "&"
    private const val DEFMETHOD = "defmethod"
    private const val ARE = "are"

    /**
     * True when [paramVec] is a function's parameter vector rather than an ordinary vector in its
     * body. Two shapes qualify: the vector of a single-arity form, and the head of an arity list
     * inside a multi-arity form — `(defn name ([] body) ([x] body))`.
     */
    fun isParameterVector(paramVec: PhelVec): Boolean {
        val list = PhelFormWalker.enclosingLists(paramVec).firstOrNull() ?: return false
        if (declaresParameters(list) && findParameterVector(list) === paramVec) return true
        if (PhelPsiUtils.activeForms(list).firstOrNull()?.let(::vectorIn) !== paramVec) return false
        val function = PhelFormWalker.enclosingLists(list).firstOrNull() ?: return false

        return declaresParameters(function) && parameterVectorsOf(function).any { it === paramVec }
    }

    /**
     * True for a list that takes parameters: a `defn` or a `fn`, a `defmethod`, the `are` of a test, and a
     * function without such a word in front, `(area [this] ...)` in a type or `(twice [x] ...)` in a `letfn`.
     */
    fun declaresParameters(list: PhelList): Boolean = when (PhelFormWalker.headText(list)) {
        in FUNCTION_DEFINING_FORMS, DEFMETHOD, ARE -> true
        else -> isNamedFunction(list)
    }

    /** `(area [this] ...)` in a type and `(twice [x] ...)` in a `letfn` read like calls, and declare a function. */
    fun isNamedFunction(list: PhelList): Boolean {
        val holder = PhelFormWalker.enclosingLists(list).firstOrNull() ?: return false
        if (PhelFormWalker.headText(holder) in PhelSpecialForms.METHOD_HOLDING) return list.parent === holder

        return PhelNamedLocals.isLetfnFunction(list)
    }
}
