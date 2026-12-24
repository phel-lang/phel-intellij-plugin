package org.phellang.integration.completion

import org.phellang.integration.PhelIntegrationTestCase

/** Phel 0.52 removed `php/new`, `php/->`, `php/::` and `set-var`: the compiler rejects them with `PHEL012`. */
class PhelSupersededFormCompletionTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    /** A sole candidate is inserted, so the text counts too. */
    private fun offered(source: String): List<String> {
        myFixture.configureByText("superseded${fileIndex++}.phel", "(ns app.m)\n$source\n")
        myFixture.completeBasic()

        return myFixture.lookupElementStrings ?: listOf(myFixture.file.text)
    }

    fun testPhpNewIsNotOffered() {
        assertTrue(offered("(php/ne<caret>)").none { "php/new" in it })
    }

    fun testPhpArrowIsNotOffered() {
        assertTrue(offered("(php/-<caret>)").none { "php/->" in it })
    }

    fun testPhpStaticCallIsNotOffered() {
        assertTrue(offered("(php/:<caret>)").none { "php/::" in it })
    }

    fun testSetVarIsNotOffered() {
        assertTrue(offered("(set-va<caret>)").none { "set-var" in it })
    }

    fun testCurrentPhpFormsAreStillOffered() {
        assertContainsElements(offered("(php/age<caret>)"), "php/aget", "php/aget-in")
    }
}
