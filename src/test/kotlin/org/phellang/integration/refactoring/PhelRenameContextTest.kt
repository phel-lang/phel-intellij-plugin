package org.phellang.integration.refactoring

import com.intellij.codeInsight.template.impl.TemplateManagerImpl
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionPlaces
import com.intellij.openapi.actionSystem.ActionUiKind
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.CustomizedDataContext
import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.openapi.actionSystem.impl.Utils
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiNamedElement
import com.intellij.refactoring.rename.RenameProcessor

/**
 * After a rename the bundled plugin Full Line Code Completion (2026.2 and later) asks the event of the action for the
 * element, without a read action. The event has to know it by then: to look for it at the caret would be an error.
 */
class PhelRenameContextTest : PhelEditorRenameTestCase() {

    private val action get() = ActionManager.getInstance().getAction(IdeActions.ACTION_RENAME)

    fun testInTheEditor() {
        for ((name, source) in listOf(
            "Person" to "(ns app.main)\n(defrecord <caret>Person [name])\n(Person. 1)\n",
            "greet" to "(ns app.main)\n(defn greet [x] x)\n(<caret>greet 1)\n",
            "value" to "(ns app.main)\n(defn f [<caret>value] value)\n",
            "util" to "(ns app.main (:require app.util :as <caret>util))\n(util/run)\n",
        )) {
            myFixture.configureByText("main.phel", source)
            val event = newKeyPress()
            action.actionPerformed(event)

            assertNotNull(source, TemplateManagerImpl.getTemplateState(myFixture.editor))
            assertEquals(source, name, elementKnownTo(event))
            pressEscape()
        }
    }

    fun testWhenPressedAgain() {
        myFixture.configureByText("main.phel", "(ns app.main)\n(defn <caret>greet [x] x)\n(greet 1)\n")
        action.actionPerformed(newKeyPress())
        myFixture.type("welcome")
        val event = newKeyPress()
        action.actionPerformed(event)

        assertEquals(listOf<Pair<String?, String>>("greet" to "welcome"), dialogs)
        assertEquals("greet", elementKnownTo(event))
    }

    fun testWhenTheDialogHasRenamed() {
        myFixture.configureByText("main.phel", "(ns app.main)\n(defn greet [x] x)\n(<caret>greet 1)\n")
        val event = newKeyPress()
        RenameProcessor(project, event.getData(CommonDataKeys.PSI_ELEMENT)!!, "welcome", false, false).run()

        assertEquals("welcome", elementKnownTo(event))
    }

    private fun newKeyPress(): AnActionEvent {
        PsiDocumentManager.getInstance(project).commitAllDocuments()
        val editorContext = Utils.createAsyncDataContext(myFixture.editor.contentComponent)
        // In the IDE the window knows the project.
        val context = CustomizedDataContext.withSnapshot(editorContext) { it[CommonDataKeys.PROJECT] = project }

        // Without the action, which would ask for injected code first: 2025.3 answers that with an invalid element.
        return AnActionEvent.createEvent(context, null, ActionPlaces.KEYBOARD_SHORTCUT, ActionUiKind.NONE, null)
    }

    /** The caret goes where nothing is, so that a lookup finds nothing. */
    private fun elementKnownTo(event: AnActionEvent): String? {
        myFixture.editor.caretModel.moveToOffset(myFixture.editor.document.textLength)

        return (event.getData(CommonDataKeys.PSI_ELEMENT) as? PsiNamedElement)?.takeIf { it.isValid }?.name
    }
}
