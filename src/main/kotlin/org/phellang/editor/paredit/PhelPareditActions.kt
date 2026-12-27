package org.phellang.editor.paredit

import com.intellij.openapi.actionSystem.ActionPromoter
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.editor.actionSystem.EditorAction
import com.intellij.psi.PsiFile

abstract class PhelPareditAction(operation: (PsiFile, Int) -> List<PhelTextEdit>?) :
    EditorAction(PhelPareditActionHandler(operation)), ActionPromoter {

    /**
     * "Reformat with Prettier" has the first keys of the shortcuts, and is on in every file of a project with Prettier.
     * The IDE runs the first action that is on, and waits for a second key only when that one has it.
     */
    override fun promote(actions: List<AnAction>, context: DataContext): List<AnAction> =
        actions.filterIsInstance<PhelPareditAction>()
}

class PhelSlurpForwardAction : PhelPareditAction(PhelParedit::slurpForward)

class PhelBarfForwardAction : PhelPareditAction(PhelParedit::barfForward)

class PhelSlurpBackwardAction : PhelPareditAction(PhelParedit::slurpBackward)

class PhelBarfBackwardAction : PhelPareditAction(PhelParedit::barfBackward)

class PhelWrapParenAction : PhelPareditAction({ file, offset -> PhelParedit.wrap(file, offset, '(', ')') })

class PhelWrapBracketAction : PhelPareditAction({ file, offset -> PhelParedit.wrap(file, offset, '[', ']') })

class PhelWrapBraceAction : PhelPareditAction({ file, offset -> PhelParedit.wrap(file, offset, '{', '}') })

class PhelSpliceAction : PhelPareditAction(PhelParedit::splice)

class PhelRaiseAction : PhelPareditAction(PhelParedit::raise)
