package org.phellang.integration.editor

import com.intellij.openapi.actionSystem.IdeActions
import org.phellang.integration.PhelIntegrationTestCase

/** Code > Comment with Line Comment. Phel has no block comments. */
class PhelCommentLineTest : PhelIntegrationTestCase() {

    fun testCommentsALineAndTakesTheCommentAwayAgain() {
        myFixture.configureByText("a.phel", "(def a 1)\n<caret>(def b 2)\n(def c 3)\n")

        myFixture.performEditorAction(IdeActions.ACTION_COMMENT_LINE)
        assertEquals("(def a 1)\n;(def b 2)\n(def c 3)\n", myFixture.editor.document.text)

        myFixture.editor.caretModel.moveToOffset(myFixture.editor.document.text.indexOf(";"))
        myFixture.performEditorAction(IdeActions.ACTION_COMMENT_LINE)
        assertEquals("(def a 1)\n(def b 2)\n(def c 3)\n", myFixture.editor.document.text)
    }

    fun testCommentsEveryLineOfASelection() {
        myFixture.configureByText("a.phel", "<selection>(def a 1)\n(def b 2)</selection>\n")

        myFixture.performEditorAction(IdeActions.ACTION_COMMENT_LINE)

        assertEquals(";(def a 1)\n;(def b 2)\n", myFixture.editor.document.text)
    }

    fun testABlockCommentChangesNothing() {
        myFixture.configureByText("a.phel", "<selection>(def a 1)</selection>\n")

        myFixture.performEditorAction(IdeActions.ACTION_COMMENT_BLOCK)

        assertEquals("(def a 1)\n", myFixture.editor.document.text)
    }
}
