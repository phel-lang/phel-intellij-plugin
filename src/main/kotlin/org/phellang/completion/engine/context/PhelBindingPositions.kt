package org.phellang.completion.engine.context

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer

/**
 * The caret sitting inside a vector that *declares* names — a parameter list or a binding vector.
 *
 * As with definition names, the user is introducing a name rather than referring to one, so
 * completion has nothing useful to offer.
 */
internal object PhelBindingPositions {

    private val MULTI_ARITY_FORMS = setOf("defn", "defn-", "defmacro", "defmacro-")

    /**
     * Forms whose second element must be a vector, per their registry signatures —
     * `(fn [params*] expr*)`, `(let [bindings*] expr*)`, `(foreach [value valueExpr] expr*)`.
     *
     * The `defn` family is absent: it names itself first, and slot 1 also accepts a docstring or a
     * metadata map, so no single continuation is required there.
     */
    private val VECTOR_HEADED_FORMS = PhelSpecialForms.LET_LIKE + "fn"

    /**
     * `(let <caret>)` — the slot a binding or parameter vector belongs in, before one is typed.
     *
     * The only valid continuation is `[`, so every candidate would be wrong. Once the vector exists
     * the slot holds a collection and this declines, leaving [isBindingName] and [isParameterVector]
     * to judge the positions inside it.
     */
    fun isAwaitingVector(element: PsiElement): Boolean {
        val list = PsiTreeUtil.getParentOfType(element, PhelList::class.java) ?: return false
        val children = list.children
        if (children.size < 2) return false

        val head = PhelFormHead.symbolTextOf(children[0]) ?: return false
        if (head !in VECTOR_HEADED_FORMS) return false

        return PhelFormHead.occupiesSlot(element, children[1])
    }

    /** `(fn [<caret>] ...)` and the `defn` family's parameter vectors. */
    fun isParameterVector(element: PsiElement): Boolean {
        val vector = PsiTreeUtil.getParentOfType(element, PhelVec::class.java) ?: return false
        val list = PsiTreeUtil.getParentOfType(vector, PhelList::class.java) ?: return false

        val children = list.children
        val head = PhelFormHead.symbolTextOf(children.firstOrNull()) ?: return false

        return when {
            head == "fn" -> children.size >= 2 && children[1] === vector
            head in MULTI_ARITY_FORMS -> isDeclaredParameterVector(children, vector)
            else -> false
        }
    }

    /**
     * For the `defn` family the name occupies slot 1, so parameters start at slot 2. Only the first
     * vector counts: a later one is a value inside the body, not a parameter list.
     */
    private fun isDeclaredParameterVector(children: Array<PsiElement>, vector: PhelVec): Boolean {
        for (i in 2 until children.size) {
            if (children[i] === vector) return true
            if (children[i] is PhelVec) return false
        }

        return false
    }

    /**
     * `(let [<caret> 1] ...)` — the name half of a binding pair, not the value half.
     *
     * Gated on [PhelSpecialForms.LET_LIKE], the canonical set of forms that take a binding vector.
     * It used to gate on the CONTROL_FLOW completion priority, which holds only `foreach`, `if` and
     * `not` — so this never fired for `let`, `loop`, `if-let`, `when-let`, `binding` or `dofor`, and
     * their name halves were suppressed only as a side effect of the name predicate over-claiming
     * the whole vector.
     */
    fun isBindingName(element: PsiElement): Boolean {
        val vector = PsiTreeUtil.getParentOfType(element, PhelVec::class.java) ?: return false
        val list = PsiTreeUtil.getParentOfType(vector, PhelList::class.java) ?: return false

        val children = list.children
        if (children.size < 2) return false

        val head = PhelFormHead.symbolTextOf(children[0]) ?: return false
        if (head !in PhelSpecialForms.LET_LIKE) return false
        if (children[1] !== vector) return false

        return PhelDestructuringAnalyzer.letPatterns(vector).any { PhelFormHead.isPartOf(element, it) }
    }
}
