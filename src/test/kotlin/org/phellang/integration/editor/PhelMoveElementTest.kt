package org.phellang.integration.editor

import com.intellij.openapi.actionSystem.IdeActions
import org.phellang.integration.PhelIntegrationTestCase

/** Code > Move Element Left and Move Element Right. */
class PhelMoveElementTest : PhelIntegrationTestCase() {

    private fun assertMoved(action: String, before: String, after: String) {
        myFixture.configureByText("a.phel", before)
        myFixture.performEditorAction(action)
        myFixture.checkResult(after)
    }

    fun testAnArgumentChangesPlacesWithTheNextOne() {
        assertMoved(IdeActions.MOVE_ELEMENT_RIGHT, "(println <caret>1 2)", "(println 2 <caret>1)")
        assertMoved(IdeActions.MOVE_ELEMENT_LEFT, "(println 1 <caret>2)", "(println <caret>2 1)")
    }

    fun testTheHeadOfACallMovesToo() {
        assertMoved(IdeActions.MOVE_ELEMENT_RIGHT, "(<caret>f 1)", "(1 <caret>f)")
    }

    fun testAFormMovesAsAWhole() {
        assertMoved(IdeActions.MOVE_ELEMENT_RIGHT, "(f <caret>(g 1) 2)", "(f 2 <caret>(g 1))")
    }

    fun testAFormAloneInItsBracketsMovesWithThem() {
        assertMoved(IdeActions.MOVE_ELEMENT_RIGHT, "(f (<caret>g) 2)", "(f 2 (<caret>g))")
    }

    fun testTheElementsOfAVectorAndAMapMove() {
        assertMoved(IdeActions.MOVE_ELEMENT_LEFT, "[1 2 <caret>3]", "[1 <caret>3 2]")
        assertMoved(IdeActions.MOVE_ELEMENT_RIGHT, "{<caret>:a 1}", "{1 <caret>:a}")
    }

    fun testWithoutANeighbourNothingMoves() {
        assertMoved(IdeActions.MOVE_ELEMENT_RIGHT, "(<caret>println)", "(<caret>println)")
        assertMoved(IdeActions.MOVE_ELEMENT_RIGHT, "(println <caret>1)", "(println <caret>1)")
    }
}
