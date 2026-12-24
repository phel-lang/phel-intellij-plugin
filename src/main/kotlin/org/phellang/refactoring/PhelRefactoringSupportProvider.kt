package org.phellang.refactoring

import com.intellij.lang.refactoring.RefactoringSupportProvider
import com.intellij.refactoring.RefactoringActionHandler
import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelSymbol
import org.phellang.refactoring.extract.PhelIntroduceVariableHandler
import org.phellang.refactoring.safedelete.PhelSafeDeleteTarget

class PhelRefactoringSupportProvider : RefactoringSupportProvider() {

    override fun isMemberInplaceRenameAvailable(element: PsiElement, context: PsiElement?): Boolean {
        return element is PhelSymbol
    }

    override fun isInplaceRenameAvailable(element: PsiElement, context: PsiElement?): Boolean {
        return element is PhelSymbol
    }

    override fun isSafeDeleteAvailable(element: PsiElement): Boolean =
        PhelSafeDeleteTarget.enclosingFormOf(element) != null

    /** Extract Variable hides itself for a language whose provider returns no handler here. */
    override fun getIntroduceVariableHandler(): RefactoringActionHandler = PhelIntroduceVariableHandler()
}
