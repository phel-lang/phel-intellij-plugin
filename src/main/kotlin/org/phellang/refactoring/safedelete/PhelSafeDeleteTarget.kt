package org.phellang.refactoring.safedelete

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

/** What Safe Delete removes for a name. Only a top-level definition qualifies, not a `let` binding or a parameter. */
internal object PhelSafeDeleteTarget {

    /** The top-level definition form [element] names, or null when it does not name one. */
    fun enclosingFormOf(element: PsiElement): PhelList? {
        val symbol = element as? PhelSymbol ?: return null
        val form = PsiTreeUtil.getParentOfType(symbol, PhelList::class.java) ?: return null

        if (form.parent !is PhelFile) return null

        val forms = PhelPsiUtils.activeForms(form)
        val head = PhelPsiUtils.asSymbol(forms.firstOrNull())?.text ?: return null
        if (head !in PhelSpecialForms.DEFINITION_FORMS) return null

        val name = PhelPsiUtils.asSymbol(forms.getOrNull(1)) ?: return null
        if (name !== symbol) return null

        return form
    }
}
