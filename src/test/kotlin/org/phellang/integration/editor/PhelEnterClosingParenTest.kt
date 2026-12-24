package org.phellang.integration.editor

import com.intellij.codeInsight.CodeInsightSettings
import org.phellang.integration.PhelIntegrationTestCase

class PhelEnterClosingParenTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun afterEnter(source: String, extension: String = "phel"): String {
        myFixture.configureByText("ecp${fileIndex++}.$extension", source)
        myFixture.type('\n')

        return myFixture.editor.document.text
    }

    fun testStillClosesAGenuinelyOpenParen() {
        val text = afterEnter("(defn f []\n  (<caret>")

        assertTrue("an open paren should still be closed: $text", text.contains(")"))
    }

    fun testDoesNotCloseAParenThatOnlyEndsAComment() {
        val text = afterEnter("(println 1) ; ((((<caret>")

        assertFalse("the parens are prose, nothing is open: $text", text.contains(")\n") || text.trimEnd().endsWith(")"))
    }

    fun testDoesNotCloseAParenInsideAString() {
        val text = afterEnter("(def s \"an open paren: (<caret>")

        assertEquals("the paren is inside a string literal: $text", 0, text.count { it == ')' })
    }

    fun testIgnoresATrailingCommentWhenTheCodeIsBalanced() {
        val text = afterEnter("(println 1) ; note<caret>")

        assertEquals("nothing is open: $text", 1, text.count { it == ')' })
    }

    fun testTheClosingParenGetsALineOfItsOwn() {
        assertEquals("(defn f []\n  (\n    \n  )", afterEnter("(defn f []\n  (<caret>"))
        assertEquals("(map #(\n    \n)", afterEnter("(map #(<caret>"))
    }

    fun testAParenThatALaterLineClosesGetsNoOther() {
        assertEquals("(\n  \n  foo bar)", afterEnter("(<caret>\n  foo bar)"))
        assertEquals("(\n  )", afterEnter("(<caret>)"))
    }

    fun testEnterBelowAnOpenParenAddsNone() {
        assertEquals("(defn f []\n  (\n    \n    ", afterEnter("(defn f []\n  (\n    <caret>"))
        assertEquals("(defn f []\n  (\n    ; note\n    ", afterEnter("(defn f []\n  (\n    ; note<caret>"))
    }

    fun testCodeBehindTheCaretStaysInTheParen() {
        assertEquals("(\n  foo", afterEnter("(<caret>foo"))
        assertEquals("(foo ; one (\n  two", afterEnter("(foo ; one (<caret>two"))
    }

    fun testOnlyPhelFilesGetAParen() {
        assertEquals("(\n", afterEnter("(<caret>", extension = "txt"))
    }

    fun testFollowsTheSettingOfTheEditor() {
        val settings = CodeInsightSettings.getInstance()
        settings.INSERT_BRACE_ON_ENTER = false
        try {
            assertEquals("(\n  ", afterEnter("(<caret>"))
        } finally {
            settings.INSERT_BRACE_ON_ENTER = true
        }
    }

    fun testClosesWhenCodeEndsOnAParenBeforeAComment() {
        val text = afterEnter("(defn f []\n  (println ( ; note<caret>")

        assertTrue("the second paren is open: $text", text.count { it == ')' } >= 1)
    }
}
