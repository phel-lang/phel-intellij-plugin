package org.phellang.integration.psi

import com.intellij.psi.PsiErrorElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelForm

/** The parser goes on behind a mistake, so that the code around it keeps its names and colors. */
class PhelParserRecoveryTest : PhelIntegrationTestCase() {

    fun testAnUnclosedListHoldsTheFormsUpToTheEndOfTheFile() {
        for (open in listOf("(", "[", "{", "#{", "#(", "#?(", "#?@(")) {
            val list = "${open}a (b 1)"
            myFixture.configureByText("unclosed.phel", "$list\n")

            assertEquals(listOf(list), topLevelForms())
            assertTrue(list, allForms().containsAll(listOf("a", "(b 1)", "b", "1")))
            assertEquals(list, listOf(list.length), errorOffsets())
        }
    }

    fun testAListWithAWrongBracketEndsAtItsOwn() {
        for ((list, wrong) in listOf("(a ] b)" to ']', "[a ) b]" to ')', "{a ) b}" to ')', "#{a ] b}" to ']')) {
            myFixture.configureByText("wrong_bracket.phel", "$list (c)\n")

            assertEquals(listOf(list, "(c)"), topLevelForms())
            assertEquals(list, listOf(list.indexOf(wrong)), errorOffsets())
        }
    }

    fun testTheRestOfAListBehindAWrongBracketIsParsed() {
        for (list in listOf("(a ] (b 1) c)", "[a ) (b 1) c]", "{a ] (b 1) c}", "#{a ) (b 1) c}")) {
            myFixture.configureByText("wrong_bracket.phel", "$list\n")

            assertEquals(listOf(list), topLevelForms())
            assertTrue(list, allForms().containsAll(listOf("a", "(b 1)", "b", "1", "c")))
            assertEquals(list, 1, errorOffsets().size)
        }
    }

    /** The bracket of a list further out ends the list too. What is behind them does not go into it. */
    fun testAListThatLostItsBracketEndsWithTheOneAroundIt() {
        for (list in listOf(
            "(def s #{:a :b)", "(def s [:a :b)", "(def s {:a (f [1 :b 2})", "[(a 1]", "#(f [1 2)", "(f #?(:phel [1 2))", "[a (b {1 2]",
        )) {
            myFixture.configureByText("lost_bracket.phel", "$list\n(defn f [x] x)\n")

            assertEquals(listOf(list, "(defn f [x] x)"), topLevelForms())
            assertEquals(list, 1, errorOffsets().size)
        }
    }

    fun testAMistakeIsReportedOnce() {
        for ((source, offset) in listOf(
            "(f #\"ab" to 5, "#\"ab" to 2, "(a .] b)" to 4, "(a ^) b" to 4, "(a '] b)" to 4, ".) a" to 1, "(a . (b))" to 4,
            "(a [b }) c" to 6, "(a [b {c ) d" to 8, "(f '#\"ab" to 6, "(f '^a @#\"ab" to 10, "(a '.] b)" to 5, "(a '^ ] b)" to 5,
        )) {
            myFixture.configureByText("mistake.phel", "$source\n")

            assertEquals(source, listOf(offset), errorOffsets())
        }
    }

    fun testAMistakeInAListDoesNotHideThatItsBracketIsMissing() {
        for ((source, offsets) in listOf(
            "(let [a (f } 1) b 2)" to listOf(11, 19), "(defn f [x] (let [a (g ##foo) b 2) (h a b)))" to listOf(23, 33, 43),
        )) {
            myFixture.configureByText("mistakes.phel", "$source\n")

            assertEquals(source, offsets, errorOffsets())
        }
    }

    fun testAMistakeInAnUnclosedListIsTheOnlyMessageAtTheEndOfTheFile() {
        for (source in listOf("(f } 1", "(a (f } 1) b", "(defn f [x] (g 1])\n(defn h [y] y)")) {
            myFixture.configureByText("mistake.phel", "$source\n")

            assertEquals(source, 1, errorOffsets().size)
        }
    }

    fun testEachOfTwoMistakesInARowIsReported() {
        for ((source, offsets) in listOf("(a ]} b)" to listOf(3, 4), "(a . . ] b)" to listOf(4, 7))) {
            myFixture.configureByText("mistakes.phel", "$source\n")

            assertEquals(source, offsets, errorOffsets())
        }
    }

    fun testTheRestOfTheFileBehindAnExtraClosingBracketIsParsed() {
        for (extra in listOf(")", "]", "}")) {
            myFixture.configureByText("extra_bracket.phel", "(a 1)$extra\n(b [2])\n")

            assertEquals(listOf("(a 1)", "(b [2])"), topLevelForms())
            assertTrue(extra, allForms().containsAll(listOf("b", "[2]", "2")))
            assertEquals(extra, listOf("(a 1)".length), errorOffsets())
        }
    }

    fun testEachExtraClosingBracketIsAMistakeOfItsOwn() {
        myFixture.configureByText("extra_bracket.phel", ") (a)]) (b) }\n")

        assertEquals(listOf("(a)", "(b)"), topLevelForms())
        assertEquals(listOf(0, 5, 6, 12), errorOffsets())
    }

    fun testAnEmptyListIsNoMistake() {
        for (list in listOf("()", "[]", "{}", "#{}", "#()", "#?()", "( )")) {
            myFixture.configureByText("empty.phel", "$list (c)\n")

            assertEquals(listOf(list, "(c)"), topLevelForms())
            assertEmpty(list, errorOffsets())
        }
    }

    fun testAMessageNamesTheBracketThatIsMissing() {
        assertEquals(listOf("')' expected"), messagesIn("(inc 1"))
        assertEquals(listOf("']' expected"), messagesIn("[1 2"))
        assertEquals(listOf("'}' expected"), messagesIn("{:a 1"))
        assertEquals(listOf("'}' expected"), messagesIn("#{1 2"))
        assertEquals(listOf("'}' expected, got ')'"), messagesIn("(def s #{:a :b)"))
    }

    fun testAMessageNamesWhatStandsInTheWrongPlace() {
        assertEquals(listOf("<form> expected, got ']'"), messagesIn("(inc 1])"))
        assertEquals(listOf("sym expected, got '('"), messagesIn("(. (a))"))
        assertEquals(listOf("<form> expected, got ')'"), messagesIn("(inc 1))\n(dec 1)"))
    }

    private fun messagesIn(code: String): List<String> {
        myFixture.configureByText("message.phel", code)

        return PsiTreeUtil.findChildrenOfType(myFixture.file, PsiErrorElement::class.java).map { it.errorDescription }
    }

    private fun topLevelForms(): List<String> =
        PsiTreeUtil.getChildrenOfTypeAsList(myFixture.file, PhelForm::class.java).map { it.text }

    private fun allForms(): List<String> = PsiTreeUtil.findChildrenOfType(myFixture.file, PhelForm::class.java).map { it.text }

    private fun errorOffsets(): List<Int> =
        PsiTreeUtil.findChildrenOfType(myFixture.file, PsiErrorElement::class.java).map { it.textOffset }
}
