package org.phellang.integration.psi

import com.intellij.psi.PsiErrorElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase

class PhelSyntaxErrorTest : PhelIntegrationTestCase() {

    fun testNamesTheMissingBracket() {
        assertEquals(listOf("')' expected"), errorsIn("(inc 1"))
        assertEquals(listOf("']' expected"), errorsIn("[1 2"))
        assertEquals(listOf("'}' expected"), errorsIn("{:a 1"))
        assertEquals(listOf("'}' expected"), errorsIn("#{1 2"))
        assertEquals(listOf("'}' expected, got ')'"), errorsIn("(def s #{:a :b)"))
    }

    fun testNamesWhatStandsInThePlaceOfAnother() {
        assertEquals(listOf("<form> expected, got ']'"), errorsIn("(inc 1])"))
        assertEquals(listOf("sym expected, got '('"), errorsIn("(. (a))"))
    }

    fun testNamesAnExtraClosingBracket() {
        assertEquals(listOf("<form> expected, got ')'"), errorsIn("(inc 1))\n(dec 1)"))
    }

    private fun errorsIn(code: String): List<String> {
        myFixture.configureByText("syntax_error.phel", code)

        return PsiTreeUtil.findChildrenOfType(myFixture.file, PsiErrorElement::class.java).map { it.errorDescription }
    }
}
