package org.phellang.integration.completion

import org.phellang.integration.PhelIntegrationTestCase

/** A key typed while the completion popup is open. In other languages many of these pick the selected entry. */
class PhelCompletionTypingTest : PhelIntegrationTestCase() {

    private fun typeWithThePopupOpen(fileName: String, source: String, typed: String) {
        myFixture.configureByText(fileName, source)
        myFixture.completeBasic()
        assertNotNull("the popup did not open", myFixture.lookup)
        myFixture.type(typed)
    }

    fun testThePopupStaysOpenForTheCharactersOfAName() {
        val definitions = "(ns app (:use DateTime)) (def go? 1) (def go! 2) (def go=1 3) (def go-on 4) (def go/x 5) "
        val entries = mapOf(
            "go?" to "go?", "go!" to "go!", "go=" to "go=1", "go-" to "go-on", "go/" to "go/x",
            "DateTime." to "DateTime.", "DateTime/" to "DateTime/",
        )

        for ((name, entry) in entries) {
            typeWithThePopupOpen("a.phel", "$definitions(${name.take(2)}<caret>)", name.drop(2))

            assertContainsElements(myFixture.lookupElementStrings.orEmpty(), entry)
            myFixture.checkResult("$definitions($name<caret>)")
        }
    }

    fun testTheDotOfAMethodPicksNothing() {
        typeWithThePopupOpen("a.phel", "(def go 1) (<caret>)", ".")

        myFixture.checkResult("(def go 1) (.<caret>)")
    }

    fun testTheEndOfAFormClosesThePopup() {
        typeWithThePopupOpen("a.phel", "(def go 1) (g<caret>)", ")")

        assertNull(myFixture.lookup)
        myFixture.checkResult("(def go 1) (g)<caret>")
    }

    fun testAnotherLanguageKeepsItsKeys() {
        typeWithThePopupOpen("a.txt", "zebra1 zebra2 ze<caret>", ".")

        assertTrue(myFixture.file.text, Regex("zebra1 zebra2 zebra[12]\\.").matches(myFixture.file.text))
    }
}
