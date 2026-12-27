package org.phellang.integration.editor

import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.testFramework.TestActionEvent
import org.phellang.integration.PhelIntegrationTestCase

/** A `popup="true"` group shows whatever its children report, so it must hide itself outside Phel files. */
class PhelPareditActionGroupTest : PhelIntegrationTestCase() {

    private fun action(id: String): AnAction =
        requireNotNull(ActionManager.getInstance().getAction(id)) { "$id is not registered" }

    private fun isVisibleIn(fileName: String, source: String): Boolean {
        myFixture.configureByText(fileName, source)

        val context = SimpleDataContext.builder()
            .add(CommonDataKeys.PROJECT, project)
            .add(CommonDataKeys.EDITOR, myFixture.editor)
            .add(CommonDataKeys.PSI_FILE, myFixture.file)
            .build()

        val group = action(GROUP_ID)
        val event = TestActionEvent.createTestEvent(group, context)
        group.update(event)

        return event.presentation.isVisible
    }

    fun testTheGroupIsShownInAPhelFile() {
        assertTrue("Phel Paredit should be offered in a .phel file", isVisibleIn("a.phel", "(a<caret> b)"))
    }

    fun testTheGroupIsHiddenInAnotherLanguage() {
        assertFalse("Phel Paredit must not appear in every file type", isVisibleIn("a.txt", "plain<caret> text"))
    }

    fun testTheGroupIsInTheMenuOfTheEditor() {
        val popup = action(EDITOR_POPUP_ID) as DefaultActionGroup
        val ids = popup.getChildren(null).map { ActionManager.getInstance().getId(it) }

        assertTrue("expected $GROUP_ID in the editor popup, found $ids", ids.contains(GROUP_ID))
    }

    fun testTheGroupHasEveryAction() {
        val group = action(GROUP_ID) as DefaultActionGroup

        assertEquals(
            listOf(
                "Slurp Forward", "Barf Forward", "Slurp Backward", "Barf Backward",
                "Wrap with ( )", "Wrap with [ ]", "Wrap with { }", "Splice", "Raise",
            ),
            group.getChildren(null).map { it.templatePresentation.text },
        )
    }

    private companion object {
        const val GROUP_ID = "Phel.Paredit"
        const val EDITOR_POPUP_ID = "EditorPopupMenu"
    }
}
