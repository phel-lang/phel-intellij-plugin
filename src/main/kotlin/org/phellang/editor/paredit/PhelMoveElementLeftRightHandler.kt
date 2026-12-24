package org.phellang.editor.paredit

import com.intellij.codeInsight.editorActions.moveLeftRight.MoveElementLeftRightHandler
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm

/** Move Element Left/Right for the forms of a bracketed container, the head of a call included. */
class PhelMoveElementLeftRightHandler : MoveElementLeftRightHandler() {

    override fun getMovableSubElements(element: PsiElement): Array<PsiElement> {
        if (!PhelPareditContainers.isContainer(element)) return PsiElement.EMPTY_ARRAY

        val forms = PsiTreeUtil.getChildrenOfType(element, PhelForm::class.java) ?: return PsiElement.EMPTY_ARRAY

        // The platform would offer the action for a single form too.
        return if (forms.size < 2) PsiElement.EMPTY_ARRAY else forms.toList().toTypedArray()
    }
}
