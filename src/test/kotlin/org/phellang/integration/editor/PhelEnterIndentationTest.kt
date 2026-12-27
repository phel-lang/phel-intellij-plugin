package org.phellang.integration.editor

import com.intellij.application.options.CodeStyle
import com.intellij.psi.codeStyle.CommonCodeStyleSettings
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.infrastructure.PhelLanguage

class PhelEnterIndentationTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun indentAfterEnter(source: String): Int {
        myFixture.configureByText("ei${fileIndex++}.phel", source)
        myFixture.type('\n')

        val document = myFixture.editor.document
        val line = document.getLineNumber(myFixture.editor.caretModel.offset)
        val text = document.text.substring(document.getLineStartOffset(line), document.getLineEndOffset(line))

        return text.takeWhile { it == ' ' }.length
    }

    fun testClosedTopLevelFormReturnsToColumnZero() {
        assertEquals(0, indentAfterEnter("(defn some-fn []\n  (print \"hello\"))<caret>"))
    }

    fun testClosingSeveralFormsAtOnceReturnsToColumnZero() {
        assertEquals(0, indentAfterEnter("(defn f []\n  (when true\n    (print 1)))<caret>"))
    }

    fun testClosingOneOfTwoFormsDedentsByOneLevel() {
        assertEquals(2, indentAfterEnter("(defn f []\n  (when true\n    (print 1))<caret>"))
    }

    fun testOpenFormKeepsItsBodyIndented() {
        assertEquals(2, indentAfterEnter("(defn some-fn []\n  (print \"hello\")<caret>"))
    }

    fun testHeadLineIndentsItsBody() {
        assertEquals(2, indentAfterEnter("(defn some-fn []<caret>"))
    }

    fun testNestedOpenFormsIndentCumulatively() {
        assertEquals(4, indentAfterEnter("(defn f []\n  (when true<caret>"))
    }

    fun testTopLevelStaysAtColumnZero() {
        assertEquals(0, indentAfterEnter("(def a 1)<caret>"))
    }

    fun testParenthesesInStringsDoNotAffectIndentation() {
        assertEquals(2, indentAfterEnter("(defn f []\n  (print \"))\")<caret>"))
    }

    fun testParenthesesInCommentsDoNotAffectIndentation() {
        assertEquals(2, indentAfterEnter("(defn f []\n  (print 1) ; ))\n  (print 2)<caret>"))
    }

    fun testOpenVectorIndentsItsContents() {
        assertEquals(6, indentAfterEnter("(defn f []\n  (let [x 1<caret>"))
    }

    fun testOpenMapIndentsItsContents() {
        assertEquals(4, indentAfterEnter("(defn f []\n  {:a 1<caret>"))
    }

    fun testOpenSetIndentsItsContents() {
        assertEquals(4, indentAfterEnter("(defn f []\n  #{:a<caret>"))
    }

    fun testTopLevelVectorIndentsItsContents() {
        assertEquals(2, indentAfterEnter("[1 2<caret>"))
    }

    fun testClosingAVectorDedentsByOneLevel() {
        assertEquals(4, indentAfterEnter("(defn f []\n  (let [x 1]<caret>"))
    }

    fun testAnonymousFunctionIndentsItsBody() {
        assertEquals(4, indentAfterEnter("(defn f []\n  (map #(inc %)<caret>"))
    }

    fun testCharacterLiteralParenthesesDoNotAffectIndentation() {
        assertEquals(2, indentAfterEnter("(defn f []\n  (print \\()<caret>"))
    }

    fun testCharacterLiteralClosingParenthesisDoesNotDedent() {
        assertEquals(2, indentAfterEnter("(defn f []\n  (print \\))<caret>"))
    }

    fun testBracketsInAStringOverSeveralLinesDoNotCount() {
        assertEquals(2, indentAfterEnter("(defn f []\n  \"one (\n  two (\"\n  (g)<caret>"))
        assertEquals(0, indentAfterEnter("(def a \"one\n  two)\")\n(def b 1)<caret>"))
    }

    fun testABracketTooManyDoesNotMoveTheCodeAfterIt() {
        assertEquals(2, indentAfterEnter("(def a 1))\n(defn f []<caret>"))
    }

    private fun afterEnter(source: String, extension: String = "phel"): String {
        myFixture.configureByText("ei${fileIndex++}.$extension", source)
        myFixture.type('\n')

        val caret = myFixture.editor.caretModel.offset
        return StringBuilder(myFixture.editor.document.text).insert(caret, "|").toString()
    }

    fun testEnterBetweenBracketsKeepsTheClosingOneBehindTheCaret() {
        assertEquals("(\n  |)", afterEnter("(<caret>)"))
        assertEquals("(def a {\n    |})", afterEnter("(def a {<caret>})"))
        assertEquals("(foo [\n    |])", afterEnter("(foo [<caret>])"))
    }

    fun testEnterInTheMiddleOfALineMovesTheRest() {
        assertEquals("(foo a\n  |b)", afterEnter("(foo a<caret> b)"))
    }

    fun testEnterInAStringIndentsItsNextLine() {
        assertEquals("(defn f\n  \"one\n  |two\")", afterEnter("(defn f\n  \"one<caret>two\")"))
    }

    fun testAnotherLanguageIsIndentedByItsOwnRules() {
        assertEquals("<a>\n    <b/>\n    |\n</a>", afterEnter("<a>\n    <b/><caret>\n</a>", extension = "xml"))
    }

    fun testTabsIndentWithTabs() {
        val indentOptions = CodeStyle.getSettings(project).getCommonSettings(PhelLanguage).indentOptions!!
        val original = indentOptions.clone() as CommonCodeStyleSettings.IndentOptions
        try {
            indentOptions.USE_TAB_CHARACTER = true
            indentOptions.INDENT_SIZE = 4
            indentOptions.TAB_SIZE = 4
            assertEquals("(defn f []\n\t(when true\n\t\t|))", afterEnter("(defn f []\n\t(when true<caret>))"))
            assertEquals("(defn f []\n\t(\n\t\t|\n\t)", afterEnter("(defn f []\n\t(<caret>"))
        } finally {
            indentOptions.copyFrom(original)
        }
    }

    fun testHonoursTheConfiguredIndentSize() {
        val indentOptions = CodeStyle.getSettings(project).getCommonSettings(PhelLanguage).indentOptions!!
        val original = indentOptions.INDENT_SIZE
        try {
            indentOptions.INDENT_SIZE = 4
            assertEquals(8, indentAfterEnter("(defn f []\n  (when true<caret>"))
        } finally {
            indentOptions.INDENT_SIZE = original
        }
    }
}
