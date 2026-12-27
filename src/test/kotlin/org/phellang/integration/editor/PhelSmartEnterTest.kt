package org.phellang.integration.editor

import org.phellang.integration.PhelIntegrationTestCase

class PhelSmartEnterTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun completed(source: String): String {
        myFixture.configureByText("se${fileIndex++}.phel", source)
        myFixture.performEditorAction("EditorCompleteStatement")

        return myFixture.editor.document.text
    }

    fun testClosesAnOpenList() {
        assertEquals("(println 1)", completed("(println 1<caret>"))
    }

    fun testClosesNestedBracketsInTheRightOrder() {
        assertEquals("(defn f [x])", completed("(defn f [x<caret>"))
    }

    fun testClosesOnAnEmptyLineWhatTheLinesAboveLeftOpen() {
        assertEquals("(defn f [x]\n  (let [y 1]\n    y\n))", completed("(defn f [x]\n  (let [y 1]\n    y\n<caret>"))
    }

    fun testClosesAMapAndItsEnclosingList() {
        assertEquals("(def m {:a 1})", completed("(def m {:a 1<caret>"))
    }

    fun testClosesASet() {
        assertEquals("(def s #{1 2})", completed("(def s #{1 2<caret>"))
    }

    fun testClosesAnAnonymousFunction() {
        assertEquals("(map #(inc %))", completed("(map #(inc %<caret>"))
    }

    /** Declining lets the platform's default run, which inserts a line break. */
    fun testLeavesAnAlreadyBalancedLineAlone() {
        assertEquals("(println 1)\n", completed("(println 1)<caret>"))
    }

    fun testIgnoresBracketsInsideAString() {
        assertEquals("(println \"(unclosed\")", completed("(println \"(unclosed\"<caret>"))
    }

    fun testIgnoresBracketsInAStringOverSeveralLines() {
        assertEquals("(println \"one (\ntwo (\")", completed("(println \"one (\ntwo (\"<caret>"))
    }

    fun testAddsNothingInsideAString() {
        assertFalse(")" in completed("(println \"one<caret>\ntwo\""))
        assertFalse(")" in completed("(println \"one<caret>"))
    }

    fun testIgnoresBracketsInAHashComment() {
        assertEquals("(println (inc 1)) #! ((((", completed("(println (inc 1) #! ((((<caret>"))
        assertEquals("(println a#!b)", completed("(println a#!b<caret>"))
    }

    fun testIgnoresBracketsInAComment() {
        assertEquals("(println (inc 1)) ; ((((", completed("(println (inc 1) ; ((((<caret>"))
    }

    /** A closer after the comment would be commented out. */
    fun testInsertsBeforeATrailingComment() {
        assertEquals("(println (inc 1)) ; note", completed("(println (inc 1) ; note<caret>"))
    }

    fun testIgnoresACharacterLiteralBracket() {
        assertEquals("(println \\()", completed("(println \\(<caret>"))
    }

    fun testLeavesTheCaretAfterTheInsertedBrackets() {
        myFixture.configureByText("se-caret.phel", "(defn f [x<caret>")
        myFixture.performEditorAction("EditorCompleteStatement")

        assertEquals(myFixture.editor.document.textLength, myFixture.editor.caretModel.offset)
    }

    /** The whole line is completed: text after the caret counts too. */
    fun testClosesWhatFollowsTheCaretToo() {
        assertEquals("(println (inc 1))", completed("(println <caret>(inc 1"))
    }
}
