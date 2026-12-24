package org.phellang.completion.engine.context

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.utils.PhelPsiUtils

/** Whether the caret is on the name a definition introduces: `(defn <caret> [x] ...)`. */
internal object PhelNamePositions {

    fun isDefinitionName(element: PsiElement): Boolean {
        val list = PsiTreeUtil.getParentOfType(element, PhelList::class.java) ?: return false
        val forms = PhelPsiUtils.activeForms(list)
        if (PhelFormWalker.headText(list) !in PhelSpecialForms.NAME_DECLARING) return false

        // With no second form, the caret is in something the parser could not read, where the name belongs.
        val name = forms.getOrNull(1) ?: return true

        return PhelFormHead.occupiesSlot(element, name)
    }
}
