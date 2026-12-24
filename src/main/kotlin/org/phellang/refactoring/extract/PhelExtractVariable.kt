package org.phellang.refactoring.extract

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.PhelPsiFactory
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelBindingVector
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelNamedLocals
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.analysis.PhelThreadedSteps
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Introduces a `let` binding for a call. A bare name is a name already, so there is nothing to bind for it.
 *
 * The nearest form around the expression that binds names, or that decides whether it runs, decides where the binding
 * goes. Past it, the expression could lose a name it uses, or run when it did not or another number of times.
 *
 * 1. **The body of a `let`**: append to its binding vector.
 * 2. **The body of a function, a loop or a form such as `when-let`**: wrap the whole body in a new `let`. Only a `let`
 *    takes another binding: `for` has verbs, `recur` counts the bindings of a `loop`, `when-let` accepts exactly one.
 * 3. **An argument that may not run**, such as a branch of an `if`: wrap that argument.
 * 4. **Anywhere else**, such as a `(def ...)` value: wrap the expression where it stands.
 *
 * The rewrite is done on text and re-parsed rather than by PSI surgery. Lisp source is shaped like
 * its tree, so building the new form as a string is both shorter and harder to get subtly wrong than
 * splicing nodes, and the parser round-trips whatever it produces.
 */
internal object PhelExtractVariable {

    private const val LET = "let"

    /** Each form behind the vector is evaluated on its own: `(if-let [x test] then else)`, `(are [x y] template 1 2)`. */
    private val SEPARATE_BODIES = setOf("if-let", "if-some", "are")

    /**
     * Forms with arguments that may not run, run later, or run in a context of their own, and how many arguments run
     * before those, once and where they stand.
     */
    private val ARGUMENTS_THAT_ALWAYS_RUN = mapOf(
        "if" to 1, "if-not" to 1, "when" to 1, "when-not" to 1, "cond" to 1, "condp" to 2, "case" to 1, "and" to 1, "or" to 1,
        "while" to 0, "try" to 0, "finally" to 0, "delay" to 0, "lazy-seq" to 0, "lazy-cat" to 0, "async" to 0, "future" to 0,
        "with-bindings" to 1, "with-out-str" to 0, "with-output-buffer" to 0, "comment" to 0,
        "cond->" to 1, "cond->>" to 1, "some->" to 1, "some->>" to 1,
    )

    /**
     * Replaces [expression] with [name], bound to it, and returns the symbol of the new binding so that the
     * caller can put the caret there.
     *
     * The caller supplies the write action.
     */
    fun extract(expression: PhelList, name: String): PhelSymbol? {
        val plan = plan(expression, name)

        val rewritten = PhelPsiFactory.createList(expression.project, plan.text)
        val replaced = plan.target.replace(rewritten) as? PhelList ?: return null

        return bindingNamed(replaced, name)
    }

    private class Plan(val target: PhelList, val text: String)

    private fun plan(expression: PhelList, name: String): Plan {
        val scope = PhelFormWalker.enclosingCalls(expression).firstOrNull { confines(it, expression) } as? PhelList
        val body = scope?.let { formsToWrap(it, expression) }.orEmpty()

        return when {
            scope == null || body.isEmpty() -> Plan(expression, "(let [$name ${expression.text}] $name)")
            PhelFormWalker.headText(scope) == LET -> appendToLet(scope, expression, name)
            else -> wrapBody(scope, body, expression, name)
        }
    }

    /** `(let [a 1] … expr …)` becomes `(let [a 1 name expr] … name …)`. */
    private fun appendToLet(letForm: PhelList, expression: PhelList, name: String): Plan {
        val bindings = checkNotNull(bindingVectorOf(letForm))
        val letStart = letForm.textRange.startOffset
        val expressionRange = expression.textRange.shiftLeft(letStart)

        val text = StringBuilder(letForm.text)
        // Right to left, so the earlier offset is still valid when the later edit has been applied.
        text.replace(expressionRange.startOffset, expressionRange.endOffset, name)
        text.insert(bindings.textRange.endOffset - 1 - letStart, " $name ${expression.text}")

        return Plan(letForm, text.toString())
    }

    /** `(defn f [x] body…)` becomes `(defn f [x] (let [name expr] body…))`. */
    private fun wrapBody(scope: PhelList, body: List<PhelForm>, expression: PhelList, name: String): Plan {
        val scopeStart = scope.textRange.startOffset
        val expressionRange = expression.textRange.shiftLeft(scopeStart)

        val text = StringBuilder(scope.text)
        text.insert(body.last().textRange.endOffset - scopeStart, ")")
        text.replace(expressionRange.startOffset, expressionRange.endOffset, name)
        text.insert(body.first().textRange.startOffset - scopeStart, "(let [$name ${expression.text}] ")

        return Plan(scope, text.toString())
    }

    /**
     * True when the binding has to stay inside [call]. The call decides whether [expression] runs, or it binds names that
     * [expression] may use: it is in the body, or in a binding that uses one next to it.
     */
    private fun confines(call: PsiElement, expression: PhelList): Boolean {
        // `#(...)` binds `%`.
        if (call !is PhelList || argumentThatMayNotRun(call, expression) != null) return true
        val vector = bindingVectorOf(call) ?: return PhelNamedLocals.of(call).isNotEmpty()
        if (!PsiTreeUtil.isAncestor(vector, expression, true)) return isBehind(vector, expression)
        // The default of a parameter runs with each call.
        if (!isLetLike(call) || runsForEachElement(call, vector, expression)) return true

        val bound = PhelDestructuringAnalyzer.letBoundNames(vector)
        return PsiTreeUtil.findChildrenOfType(expression, PhelSymbol::class.java).any { it.text in bound }
    }

    /** The forms of [call] that the new `let` goes around; empty when it goes around [expression] alone. */
    private fun formsToWrap(call: PhelList, expression: PhelList): List<PhelForm> {
        argumentThatMayNotRun(call, expression)?.let { argument ->
            // A `let` around a step would get the value that the macro passes on.
            return if (PhelThreadedSteps.isStep(PhelFormWalker.unwrapped(argument))) emptyList() else listOf(argument)
        }

        val vector = bindingVectorOf(call) ?: return emptyList()
        val body = withoutConditions(call, PhelPsiUtils.activeForms(call).filter { isBehind(vector, it) })
        val holding = body.filter { PsiTreeUtil.isAncestor(it, expression, false) }

        return if (holding.isEmpty() || PhelFormWalker.headText(call) in SEPARATE_BODIES) holding else body
    }

    /** The argument of [call] that holds [expression], when it is one of [ARGUMENTS_THAT_ALWAYS_RUN]'s others. */
    private fun argumentThatMayNotRun(call: PhelList, expression: PhelList): PhelForm? {
        val alwaysRun = ARGUMENTS_THAT_ALWAYS_RUN[PhelFormWalker.headText(call)] ?: return null
        // `(-> x (or (f)))` runs `(or x (f))`.
        val written = if (PhelThreadedSteps.isCompletedInFront(call)) alwaysRun - 1 else alwaysRun

        return PhelPsiUtils.activeForms(call).drop(1 + written).firstOrNull { PsiTreeUtil.isAncestor(it, expression, false) }
    }

    /** In `(for [a :in xs :let [b (f)]] b)` everything behind the first collection runs once for each `a`. */
    private fun runsForEachElement(call: PhelList, vector: PhelVec, expression: PhelList): Boolean {
        if (PhelFormWalker.headText(call) !in PhelBindingVector.LOOPS) return false
        val forms = PhelPsiUtils.activeForms(vector)
        val firstCollection = if (PhelPsiUtils.asKeyword(forms.getOrNull(1)) == null) 1 else 2

        return forms.drop(firstCollection + 1).any { PsiTreeUtil.isAncestor(it, expression, false) }
    }

    /** A function's `{:pre [...] :post [...]}` is checked only as the first form of its body. */
    private fun withoutConditions(call: PhelList, body: List<PhelForm>): List<PhelForm> =
        if (body.size > 1 && !isLetLike(call) && PhelFormWalker.unwrapped(body.first()) is PhelMap) body.drop(1) else body

    private fun isBehind(vector: PhelVec, element: PsiElement): Boolean =
        element.textRange.startOffset >= vector.textRange.endOffset

    /** The bindings of a `let`, or the parameters of a function or of one of its arities. */
    private fun bindingVectorOf(call: PhelList): PhelVec? {
        val forms = PhelPsiUtils.activeForms(call).map(PhelFormWalker::unwrapped)
        if (isLetLike(call)) return forms.getOrNull(1) as? PhelVec

        return forms.filterIsInstance<PhelVec>().firstOrNull(PhelParameterAnalyzer::isParameterVector)
    }

    private fun isLetLike(call: PhelList): Boolean = PhelFormWalker.headText(call) in PhelSpecialForms.LET_LIKE

    private fun bindingNamed(form: PhelList, name: String): PhelSymbol? =
        PsiTreeUtil.findChildrenOfType(form, PhelSymbol::class.java).firstOrNull { it.text == name }
}
