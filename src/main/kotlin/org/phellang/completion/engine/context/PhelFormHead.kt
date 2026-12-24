package org.phellang.completion.engine.context

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.PhelVec

/** Reads the head and the slots of a form around the caret. */
internal object PhelFormHead {

    /** Whether [element] is inside [form] with no collection between: the caret of `(defn f (g <caret>))` is in `g`. */
    fun isPartOf(element: PsiElement, form: PsiElement): Boolean {
        var current: PsiElement? = element

        while (current != null) {
            if (current === form) return true
            if (current is PhelList || current is PhelVec || current is PhelMap) return false
            current = current.parent
        }

        return false
    }

    /** Whether [element] is in [slot]. False for a collection, or completion would be suppressed in all of it. */
    fun occupiesSlot(element: PsiElement, slot: PsiElement): Boolean {
        if (slot is PhelVec || slot is PhelList || slot is PhelMap) return false

        return isPartOf(element, slot)
    }
}
