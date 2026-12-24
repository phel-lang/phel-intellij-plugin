package org.phellang.completion.engine.context

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * The caret sitting on the *name* a definition introduces, e.g. `(defn <caret> [x] ...)`.
 *
 * The user is naming something new there, so offering existing names is noise at best and, when one
 * is accepted, a redefinition the user did not intend.
 *
 * Which heads declare a name is a per-form fact, held in [PhelSpecialForms.NAME_DECLARING]. Asking
 * the completion-priority bucket instead — as this used to — answered a different question and got
 * it close to backwards: `(throw <caret>)` and `(do <caret>)` suppressed, `(defn <caret>)` did not.
 */
internal object PhelNamePositions {

    fun isDefinitionName(element: PsiElement): Boolean {
        val list = PsiTreeUtil.getParentOfType(element, PhelList::class.java) ?: return false
        val forms = PhelPsiUtils.activeForms(list)
        if (PhelFormHead.symbolTextOf(forms.firstOrNull()) !in PhelSpecialForms.NAME_DECLARING) return false

        // With no second form, the caret is in something the parser could not read, where the name belongs.
        val name = forms.getOrNull(1) ?: return true

        return PhelFormHead.occupiesSlot(element, name)
    }
}
