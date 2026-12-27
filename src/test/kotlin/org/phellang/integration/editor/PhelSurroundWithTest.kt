package org.phellang.integration.editor

import com.intellij.codeInsight.generation.surroundWith.SurroundWithHandler
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.ex.ActionUtil
import com.intellij.testFramework.TestActionEvent
import org.phellang.integration.PhelIntegrationTestCase

/** Code > Surround With, over a selection of forms. */
class PhelSurroundWithTest : PhelIntegrationTestCase() {

    private fun assertSurrounded(source: String, choice: String, expected: String) {
        val action = choicesFor(source).single { it.templateText!!.endsWith(choice) }
        ActionUtil.performAction(action, TestActionEvent.createTestEvent(action))

        myFixture.checkResult(expected)
    }

    private fun choicesFor(source: String): List<AnAction> {
        myFixture.configureByText("a.phel", source)

        return SurroundWithHandler.buildSurroundActions(project, myFixture.editor, myFixture.file).orEmpty()
    }

    private fun assertNoBrackets(source: String) {
        assertEmpty(source, choicesFor(source).mapNotNull { it.templateText }.filter { it.endsWith("vector") })
    }

    fun testPutsBracketsAroundTheSelectedForms() {
        assertSurrounded("(f <selection>1 2</selection> 3)", "( ) list", "(f (<caret>1 2) 3)")
        assertSurrounded("(f <selection>1 2</selection> 3)", "[ ] vector", "(f [<caret>1 2] 3)")
        assertSurrounded("(f <selection>:a 2</selection> 3)", "{ } map", "(f {<caret>:a 2} 3)")
    }

    fun testASingleForm() {
        assertSurrounded("(f 1 <selection>2</selection> 3)", "[ ] vector", "(f 1 [<caret>2] 3)")
    }

    fun testAFormWithBracketsOfItsOwn() {
        assertSurrounded("(let <selection>(f 1)</selection> 2)", "[ ] vector", "(let [<caret>(f 1)] 2)")
        assertSurrounded("(f [<selection>#{1 2}</selection>])", "( ) list", "(f [(<caret>#{1 2})])")
        assertSurrounded("<selection>[1 2]</selection>\n", "( ) list", "(<caret>[1 2])\n")
    }

    fun testWithoutASelectionTheLineIsSurrounded() {
        assertSurrounded("(f 1<caret>)\n", "[ ] vector", "[<caret>(f 1)]\n")
    }

    fun testFormsOfTheFileItself() {
        assertSurrounded("<selection>(f 1)\n(g 2)</selection>\n", "[ ] vector", "[<caret>(f 1)\n(g 2)]\n")
    }

    /** Brackets that cut through a form would not balance. */
    fun testAPartOfAFormIsLeftAlone() {
        assertNoBrackets("(f a<selection>bc d</selection>ef)")
    }

    fun testBracketsWithoutWhatIsWrittenInFrontOfThemAreLeftAlone() {
        assertNoBrackets("(f '<selection>(a b)</selection>)")
        assertNoBrackets("(f ^:m <selection>[a b]</selection>)")
        assertNoBrackets("(f #:user<selection>{:a 1}</selection>)")
    }
}
