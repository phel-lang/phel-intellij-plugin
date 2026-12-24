package org.phellang.refactoring.extract

import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.refactoring.RefactoringActionHandler
import com.intellij.refactoring.util.CommonRefactoringUtil
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.files.PhelFile

/**
 * Extract Variable: binds the selected expression to a `let` name.
 *
 * The expression is whichever form the selection covers, or the form under the caret when nothing is
 * selected — so the refactoring works from a bare caret the way the rest of the IDE's introduce
 * actions do.
 *
 * A generated name is used, unique against what is already in scope, and the caret lands on it so it
 * can be typed over immediately. Only the selected occurrence is replaced; replacing every identical
 * one needs a prompt to be anything but surprising, and that is a separate decision.
 */
class PhelIntroduceVariableHandler : RefactoringActionHandler {

    override fun invoke(project: Project, editor: Editor?, file: PsiFile?, dataContext: DataContext?) {
        if (editor == null || file !is PhelFile) return

        val expression = PhelExtraction.callAt(editor, file) ?: return refuse(project, editor, CANNOT_EXTRACT)
        PhelExtraction.obstacleTo(expression)?.let { return refuse(project, editor, it) }

        val name = PhelExtraction.unusedName(BASE_NAME, topLevelTextAround(expression))
        val introduced = WriteCommandAction.writeCommandAction(project, file)
            .withName(REFACTORING_NAME)
            .compute<PsiElement?, RuntimeException> { PhelExtractVariable.extract(expression, name) }

        introduced?.let { editor.caretModel.moveToOffset(it.textRange.startOffset) }
    }

    /** Extract Variable is a caret/selection refactoring; the element-array entry point is not it. */
    override fun invoke(project: Project, elements: Array<out PsiElement>, dataContext: DataContext?) = Unit

    private fun topLevelTextAround(expression: PhelList): String =
        generateSequence<PsiElement>(expression) { it.parent }.takeWhile { it !is PhelFile }.last().text

    private fun refuse(project: Project, editor: Editor, reason: String) =
        CommonRefactoringUtil.showErrorHint(project, editor, reason, REFACTORING_NAME, null)

    private companion object {
        const val REFACTORING_NAME = "Extract Variable"
        const val CANNOT_EXTRACT = "Select an expression to extract."
        const val BASE_NAME = "x"
    }
}
