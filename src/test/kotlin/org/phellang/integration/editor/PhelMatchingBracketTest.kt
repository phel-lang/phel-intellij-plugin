package org.phellang.integration.editor

import org.phellang.integration.PhelIntegrationTestCase

/** The bracket that belongs to the one at the caret, which the IDE highlights and moves the caret to. */
class PhelMatchingBracketTest : PhelIntegrationTestCase() {

    private fun assertJump(source: String, expected: String) {
        myFixture.configureByText("a.phel", source)
        myFixture.performEditorAction("EditorMatchBrace")
        myFixture.checkResult(expected)
    }

    fun testEveryKindOfBracketFindsItsOwn() {
        val brackets = mapOf("(" to ")", "[" to "]", "{" to "}", "#{" to "}", "#(" to ")", "#?(" to ")", "#?@(" to ")")

        for ((opening, closing) in brackets) {
            val form = "${opening}a (b)$closing"

            assertJump("(f <caret>$form c)", "(f $form<caret> c)")
            assertJump("(f $form<caret> c)", "(f <caret>$form c)")
        }
    }

    fun testABracketInAStringIsNone() {
        assertJump("(f <caret>(a \")\") b)", "(f (a \")\")<caret> b)")
    }
}
