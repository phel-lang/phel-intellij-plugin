package org.phellang.completion.engine.context

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.utils.PhelPsiUtils

/** Where the caret sits in the form around it. */
enum class PhelCallPosition {

    /** The first element of a list: what is being called. */
    HEAD,

    /**
     * An argument of a function call, where only a value fits. The heads in [PhelSpecialForms.VARIADIC_HEADS]
     * are not meant: in `(-> x (when-let [y v] y))` the macro makes `when-let` a head.
     */
    PLAIN_CALL_ARGUMENT,

    /** Top level, in a vector or map, or in one of the forms above. */
    OTHER;

    companion object {

        fun of(element: PsiElement): PhelCallPosition {
            val list = PsiTreeUtil.getParentOfType(element, PhelList::class.java) ?: return OTHER
            val forms = PhelPsiUtils.activeForms(list)
            val head = forms.firstOrNull() ?: return HEAD

            if (PsiTreeUtil.isAncestor(head, element, false)) return HEAD

            val headName = PhelPsiUtils.asSymbol(head)?.text ?: return OTHER
            if (headName in PhelSpecialForms.VARIADIC_HEADS) return OTHER

            return PLAIN_CALL_ARGUMENT
        }
    }
}
