package org.phellang.annotator.quickfixes

import com.intellij.codeInsight.intention.FileModifier
import com.intellij.codeInsight.intention.IntentionAction
import com.intellij.codeInsight.intention.PsiElementBaseIntentionAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.SmartPointerManager
import com.intellij.psi.SmartPsiElementPointer
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelPsiFactory
import org.phellang.language.psi.PhelSymbol

class PhelFixImportQuickFix(
    symbolToFix: PhelSymbol, private val correctNamespace: String
) : PsiElementBaseIntentionAction(), IntentionAction {

    private val symbolPointer: SmartPsiElementPointer<PhelSymbol> =
        SmartPointerManager.getInstance(symbolToFix.project).createSmartPsiElementPointer(symbolToFix)

    override fun getText(): String = "Change to '$correctNamespace'"

    override fun getFamilyName(): String = "Phel namespace imports"

    override fun isAvailable(project: Project, editor: Editor?, element: PsiElement): Boolean {
        return symbolPointer.element?.isValid == true
    }

    override fun invoke(project: Project, editor: Editor?, element: PsiElement) {
        symbolPointer.element?.replace(PhelPsiFactory.createSymbol(project, correctNamespace))
    }

    override fun getFileModifierForPreview(target: PsiFile): FileModifier? =
        symbolPointer.element?.let {
            PhelFixImportQuickFix(PsiTreeUtil.findSameElementInCopy(it, target), correctNamespace)
        }
}
