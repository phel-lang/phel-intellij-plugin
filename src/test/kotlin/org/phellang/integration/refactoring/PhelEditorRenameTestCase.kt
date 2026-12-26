package org.phellang.integration.refactoring

import com.intellij.codeInsight.template.impl.TemplateManagerImpl
import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.openapi.application.impl.NonBlockingReadActionImpl
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiNamedElement
import com.intellij.refactoring.rename.RenameDialog
import com.intellij.refactoring.rename.RenameRefactoringDialog
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.ui.UiInterceptors
import com.intellij.ui.awt.RelativePoint
import org.phellang.integration.PhelIntegrationTestCase

/** Presses Shift+F6 as a user does, and tells where the IDE then asks for the new name. */
abstract class PhelEditorRenameTestCase : PhelIntegrationTestCase() {

    protected enum class Place { EDITOR, DIALOG, NOWHERE }

    /** What each dialog renames, and the new name it offers. */
    protected val dialogs = ArrayList<Pair<String?, String>>()

    override fun setUp() {
        super.setUp()
        TemplateManagerImpl.setTemplateTesting(testRootDisposable)
        UiInterceptors.registerPersistent(testRootDisposable, object :
            UiInterceptors.PersistentUiInterceptor<RenameRefactoringDialog>(RenameRefactoringDialog::class.java) {
            override fun shouldIntercept(component: RenameRefactoringDialog): Boolean = true

            override fun doIntercept(component: RenameRefactoringDialog, owner: RelativePoint?) {
                component as RenameDialog
                dialogs += (component.psiElement as PsiNamedElement).name to component.suggestedNames.first()
                component.close()
            }
        })
    }

    protected fun pressShiftF6(): Place {
        PsiDocumentManager.getInstance(project).commitAllDocuments()
        val dialogsBefore = dialogs.size
        myFixture.performEditorAction(IdeActions.ACTION_RENAME)

        return when {
            dialogs.size > dialogsBefore -> Place.DIALOG
            TemplateManagerImpl.getTemplateState(myFixture.editor) != null -> Place.EDITOR
            else -> Place.NOWHERE
        }
    }

    protected fun pressEnter() {
        myFixture.type('\n')
        waitForTheRename()
    }

    protected fun pressEscape() {
        myFixture.performEditorAction(IdeActions.ACTION_EDITOR_ESCAPE)
        waitForTheRename()
    }

    private fun waitForTheRename() {
        NonBlockingReadActionImpl.waitForAsyncTaskCompletion()
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue()
    }
}
