package org.phellang.integration.psi

import com.intellij.psi.PsiErrorElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelForm

/** The parser goes on behind a mistake, so that the code around it keeps its names and colors. */
class PhelParserRecoveryTest : PhelIntegrationTestCase() {

    fun testAnUnclosedListHoldsTheFormsUpToTheEndOfTheFile() {
        for (open in listOf("(", "[", "{", "#(", "#?(")) {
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

    fun testAnEmptyListIsNoMistake() {
        for (list in listOf("()", "[]", "{}", "#{}", "#()", "#?()", "( )")) {
            myFixture.configureByText("empty.phel", "$list (c)\n")

            assertEquals(listOf(list, "(c)"), topLevelForms())
            assertEmpty(list, errorOffsets())
        }
    }

    private fun topLevelForms(): List<String> =
        PsiTreeUtil.getChildrenOfTypeAsList(myFixture.file, PhelForm::class.java).map { it.text }

    private fun allForms(): List<String> = PsiTreeUtil.findChildrenOfType(myFixture.file, PhelForm::class.java).map { it.text }

    private fun errorOffsets(): List<Int> =
        PsiTreeUtil.findChildrenOfType(myFixture.file, PsiErrorElement::class.java).map { it.textOffset }
}
