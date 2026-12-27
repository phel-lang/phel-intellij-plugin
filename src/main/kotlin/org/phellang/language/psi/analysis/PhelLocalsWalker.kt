package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement
import com.intellij.psi.impl.source.tree.LeafPsiElement
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelHashFn
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelLocal.Kind
import org.phellang.language.psi.utils.PhelPsiUtils
import java.util.IdentityHashMap

/**
 * Goes through a form from the outside in with the locals in scope, and notes the one that each symbol means.
 *
 * | Form                                | Who knows the names                                                 |
 * |-------------------------------------|---------------------------------------------------------------------|
 * | `(let [x 1 y x] ...)`               | what follows them, but not the `else` of an `if-let` or `if-some`   |
 * | `(defn f [x] ...)`                  | the parameter vector and the body, each arity its own               |
 * | `(fn self [x] ...)`                 | the whole function                                                  |
 * | `(letfn [(f [x] ...)] ...)`         | the functions and the body                                          |
 * | `(as-> v x ...)`, `(catch E x ...)` | what follows them                                                   |
 * | `(defstruct s [x] (m [this] ...))`  | the methods                                                         |
 */
internal class PhelLocalsWalker private constructor(private val newNames: Map<PhelSymbol, String>) {

    /** The [local] introduced last, which hides an [outer] one of its name. */
    private class Scope(val local: PhelLocal, val outer: Scope?)

    private val locals = IdentityHashMap<PsiElement, PhelLocal>()

    /** [isData] is true where names mean nothing, as [PhelFormWalker.isQuotedData] has it. */
    private fun visit(element: PsiElement, scope: Scope?, isData: Boolean = false) {
        if (element is PhelSymbol) {
            if (!isData) note(element, scope)
            return
        }

        val isQuoted = if (element is PhelForm) isQuotedBehindPrefixes(element, isData) else isData
        if (!isQuoted && (element is PhelList || element is PhelHashFn)) visitCall(element, scope)
        else forEachChild(element) { visit(it, scope, isQuoted) }
    }

    private fun isQuotedBehindPrefixes(form: PhelForm, isQuotedAround: Boolean): Boolean =
        form.readerMacros.fold(isQuotedAround) { isQuoted, prefix ->
            when (prefix.text) {
                "'" -> true
                "~", "~@" -> false
                else -> isQuoted
            }
        }

    private fun note(symbol: PhelSymbol, scope: Scope?) {
        if (scope == null || symbol in locals) return
        val local = find(newNames[symbol] ?: PhelPsiUtils.textWithoutDot(symbol), scope) ?: return
        if (PhelTypeTags.isTypeTag(symbol) || PhelFormWalker.isDefinedName(symbol)) return

        locals[symbol] = local
    }

    private tailrec fun find(name: String, scope: Scope?): PhelLocal? = when {
        scope == null -> null
        scope.local.name == name -> scope.local
        else -> find(name, scope.outer)
    }

    private fun introduce(kind: Kind, name: String, binder: PsiElement, scope: Scope?): Scope {
        val local = locals.getOrPut(binder) {
            val currentName = newNames[binder] ?: name
            PhelLocal(kind, currentName, binder, hidden = find(currentName, scope))
        }

        return Scope(local, scope)
    }

    private fun introduce(kind: Kind, name: PhelSymbol, scope: Scope?): Scope = introduce(kind, name.text, name, scope)

    private fun introduceAll(kind: Kind, patterns: List<PhelForm>, scope: Scope?): Scope? = patterns
        .flatMap(PhelDestructuringAnalyzer::binders)
        .fold(scope) { outer, binder -> introduce(kind, PhelDestructuringAnalyzer.nameBoundBy(binder), binder, outer) }

    private fun visitCall(call: PsiElement, scope: Scope?) {
        val forms = PhelPsiUtils.activeForms(call)
        val head = PhelPsiUtils.asSymbol(forms.firstOrNull())?.text
        val vector = forms.getOrNull(1) as? PhelVec

        when {
            head in PhelSpecialForms.LET_LIKE && vector != null -> {
                val otherwise = if (head in WITH_ELSE) forms.getOrNull(ELSE_INDEX) else null
                visitLet(call, vector, otherwise, scope)
            }

            head == PhelNamedLocals.LETFN -> visitLetfn(call, vector, scope)
            head == PhelNamedLocals.THREAD_AS || head == PhelNamedLocals.CATCH -> visitNaming(call, scope)
            head in PhelSpecialForms.METHOD_HOLDING -> {
                val fields = if (head in PhelSpecialForms.WITH_FIELDS) forms.getOrNull(2) as? PhelVec else null
                visitType(call, fields, scope)
            }

            PhelFormWalker.headName(call) in PhelParameterAnalyzer.WITH_PARAMETERS ->
                visitFunction(call, PhelParameterAnalyzer.findParameterVector(call), scope)

            head == PhelFormWalker.QUOTE -> forEachChild(call) { visit(it, scope, isData = true) }
            head == PhelFormWalker.CASE -> {
                val constants = PhelFormWalker.caseConstantsIn(call).toSet()
                forEachChild(call) { visit(it, scope, isData = it in constants) }
            }

            else -> forEachChild(call) { visit(it, scope) }
        }
    }

    private fun visitLet(call: PsiElement, vector: PhelVec, otherwise: PhelForm?, scope: Scope?) {
        var inner = scope
        forEachChild(call) { child ->
            when (child) {
                vector -> inner = visitBindings(vector, scope)
                otherwise -> visit(child, scope)
                else -> visit(child, inner)
            }
        }
    }

    /**
     * Returns the scope of the body, which knows every name. A pattern knows its own names and those before it, a value
     * only those before its pattern: the `x` in the `(inc x)` of `[x (inc x)]` is an outer one. The start value of a
     * `:reduce` is evaluated before the loop, and knows none.
     */
    private fun visitBindings(vector: PhelVec, scope: Scope?): Scope? {
        val entries = ArrayDeque(PhelBindingVector.entriesOf(vector))
        val reductions = ArrayList<PhelForm>()
        var forValues = scope
        var forPatterns = scope

        fun visitEntry(entry: PhelBindingVector.Entry) {
            val form = entry.form
            when {
                entry.isReduction && entry.isPattern -> {
                    visit(form, introduceAll(Kind.LET_BINDING, listOf(form), scope))
                    reductions += form
                }

                entry.isReduction -> visit(form, scope)

                entry.isPattern -> {
                    forPatterns = introduceAll(Kind.LET_BINDING, listOf(form), forPatterns)
                    visit(form, forPatterns)
                }

                else -> {
                    visit(form, forValues)
                    forValues = forPatterns
                }
            }
        }

        fun visitEntriesIn(container: PsiElement) {
            forEachChild(container) { child ->
                val next = entries.firstOrNull()?.form
                when {
                    child === next -> visitEntry(entries.removeFirst())
                    // The vector of a `:let` or a `:reduce`: its entries are listed like the loop's own.
                    child === next?.parent -> visitEntriesIn(child)
                    else -> visit(child, forPatterns)
                }
            }
        }

        visitEntriesIn(vector)

        return introduceAll(Kind.LET_BINDING, reductions, forPatterns)
    }

    private fun visitLetfn(call: PsiElement, functions: PhelVec?, scope: Scope?) {
        val inner = PhelNamedLocals.of(call).fold(scope) { outer, name -> introduce(Kind.FUNCTION, name, outer) }

        forEachChild(call) { child ->
            if (child === functions) forEachChild(child) { visitMethodOrOther(it, inner) }
            else visit(child, inner)
        }
    }

    private fun visitNaming(call: PsiElement, scope: Scope?) {
        val name = PhelNamedLocals.of(call).firstOrNull()
        var inner = scope
        forEachChild(call) { child ->
            if (name != null && child === PhelPsiUtils.formOf(name)) inner = introduce(Kind.NAME, name, scope)
            visit(child, inner)
        }
    }

    private fun visitType(type: PsiElement, fields: PhelVec?, scope: Scope?) {
        var inner = scope
        forEachChild(type) { child ->
            if (fields != null && child === fields) {
                inner = introduceAll(Kind.FIELD, PhelPsiUtils.activeForms(fields), scope)
            }
            visitMethodOrOther(child, inner)
        }
    }

    /** `(area [this] ...)` reads like a call, but `area` is the name of a method. */
    private fun visitMethodOrOther(element: PsiElement, scope: Scope?) {
        if (element !is PhelList || PhelFormWalker.isUnquoted(element)) return visit(element, scope)

        visitFunction(element, PhelPsiUtils.activeForms(element).getOrNull(1) as? PhelVec, scope, isMethod = true)
    }

    private fun visitFunction(function: PsiElement, parameters: PhelVec?, scope: Scope?, isMethod: Boolean = false) {
        val first = PhelPsiUtils.activeForms(function).firstOrNull()
        val methodName = first?.takeIf { isMethod && !PhelFormWalker.isUnquoted(it) }
        var inner = PhelNamedLocals.selfNameOf(function)?.let { introduce(Kind.FUNCTION, it, scope) } ?: scope

        forEachChild(function) { child ->
            val ofArity = if (parameters == null) PhelParameterAnalyzer.parametersOfArity(child) else null
            when {
                ofArity != null -> visitArity(child, ofArity, inner)
                child === parameters -> {
                    inner = introduceAll(Kind.PARAMETER, PhelDestructuringAnalyzer.parameterPatterns(parameters), inner)
                    visit(child, inner)
                }

                child !== methodName -> visit(child, inner)
            }
        }
    }

    private fun visitArity(arity: PsiElement, parameters: PhelVec, scope: Scope?) {
        val inner = introduceAll(Kind.PARAMETER, PhelDestructuringAnalyzer.parameterPatterns(parameters), scope)
        forEachChild(arity) { visit(it, inner) }
    }

    /** Leaves out plain tokens, such as brackets and whitespace. */
    private inline fun forEachChild(container: PsiElement, action: (PsiElement) -> Unit) {
        var child = container.firstChild
        while (child != null) {
            if (child !is LeafPsiElement) action(child)
            child = child.nextSibling
        }
    }

    companion object {
        /** The forms whose `else` does not know the name: `(if-let [x v] then else)`. */
        private val WITH_ELSE = setOf("if-let", "if-some")
        private const val ELSE_INDEX = 3

        /**
         * Every symbol in [form] that introduces or reads a local, with that local. Those in [newNames] count as if they
         * had their new name already.
         */
        fun localsIn(form: PhelForm, newNames: Map<PhelSymbol, String> = emptyMap()): Map<PsiElement, PhelLocal> =
            PhelLocalsWalker(newNames).apply { visit(form, scope = null) }.locals.ifEmpty { emptyMap() }
    }
}
