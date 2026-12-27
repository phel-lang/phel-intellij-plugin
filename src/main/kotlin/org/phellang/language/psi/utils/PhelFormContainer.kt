package org.phellang.language.psi.utils

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelTypes

/** A list, a vector or a map. It keeps its forms until something in it changes, as nearly every analysis reads them. */
interface PhelFormContainer {

    /** Without the forms that `#_` discards. */
    val activeForms: List<PhelForm>
}

/**
 * The forms of [container] without the ones `#_` discards, read from the tree. A `#_` is a leaf in front of the form it
 * discards, and the form stays in the tree. They stack: `#_#_` discards two.
 */
internal fun readActiveForms(container: PsiElement): List<PhelForm> {
    val forms = ArrayList<PhelForm>()
    var pendingDiscards = 0

    var child = container.firstChild
    while (child != null) {
        when {
            child is PhelForm -> if (pendingDiscards > 0) pendingDiscards-- else forms += child
            child.node?.elementType == PhelTypes.FORM_COMMENT -> pendingDiscards++
        }
        child = child.nextSibling
    }

    forms.trimToSize()
    return forms
}

/** False for a `#_` with no form behind it. In `(f #_#_ a)` that is the first one. */
internal fun discardsAForm(formComment: PsiElement): Boolean {
    var formsNeeded = 1

    for (sibling in generateSequence(formComment.nextSibling) { it.nextSibling }) {
        when {
            sibling is PhelForm -> if (--formsNeeded == 0) return true
            sibling.node?.elementType == PhelTypes.FORM_COMMENT -> formsNeeded++
        }
    }

    return false
}
