package org.phellang.completion.engine.context

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer
import org.phellang.language.psi.analysis.PhelFormWalker

/** Whether the caret is where a parameter list or a binding vector introduces names. */
internal object PhelBindingPositions {

    private val MULTI_ARITY_FORMS = PhelSpecialForms.FUNCTION_DEFINING - "fn"

    /** Forms whose second element must be a vector. A `defn` has its name there. */
    private val VECTOR_HEADED_FORMS = PhelSpecialForms.LET_LIKE + "fn"

    /** `(let <caret>)`: only a `[` can follow. False once the vector is there. */
    fun isAwaitingVector(element: PsiElement): Boolean {
        val list = PsiTreeUtil.getParentOfType(element, PhelList::class.java) ?: return false
        val children = list.children
        if (children.size < 2) return false

        val head = PhelFormWalker.headText(list) ?: return false
        if (head !in VECTOR_HEADED_FORMS) return false

        return PhelFormHead.occupiesSlot(element, children[1])
    }

    /** `(fn [<caret>] ...)` or `(defn f [<caret>] ...)` */
    fun isParameterVector(element: PsiElement): Boolean {
        val vector = PsiTreeUtil.getParentOfType(element, PhelVec::class.java) ?: return false
        if (vector.children.none { PhelFormHead.isPartOf(element, it) }) return false
        val list = listAround(vector, element) ?: return false

        val children = list.children
        val head = PhelFormWalker.headText(list) ?: return false

        return when {
            head == "fn" -> children.size >= 2 && children[1] === vector
            head in MULTI_ARITY_FORMS -> isDeclaredParameterVector(children, vector)
            else -> false
        }
    }

    /** The first vector after the name. A later one is a value in the body. */
    private fun isDeclaredParameterVector(children: Array<PsiElement>, vector: PhelVec): Boolean {
        for (i in 2 until children.size) {
            if (children[i] === vector) return true
            if (children[i] is PhelVec) return false
        }

        return false
    }

    /** `(let [<caret> 1] ...)`: the name of a binding, not its value. */
    fun isBindingName(element: PsiElement): Boolean {
        val vector = PsiTreeUtil.getParentOfType(element, PhelVec::class.java) ?: return false
        val list = listAround(vector, element) ?: return false

        val children = list.children
        if (children.size < 2) return false

        val head = PhelFormWalker.headText(list) ?: return false
        if (head !in PhelSpecialForms.LET_LIKE) return false
        if (children[1] !== vector) return false

        return PhelDestructuringAnalyzer.letPatterns(vector).any { PhelFormHead.isPartOf(element, it) }
    }

    /** Null when [element] stands in a list within [vector]: that is code, as in `[~(first <caret>)]`. */
    private fun listAround(vector: PhelVec, element: PsiElement): PhelList? =
        PsiTreeUtil.getParentOfType(element, PhelList::class.java)?.takeIf { PsiTreeUtil.isAncestor(it, vector, true) }
}
