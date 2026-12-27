package org.phellang.integration.completion

import org.phellang.integration.PhelIntegrationTestCase

/** `php/` is the compiler's interop prefix: there is no `phel.php` to require. */
class PhelPhpInteropAutoImportTest : PhelIntegrationTestCase() {

    fun testCompletingAPhpNameAddsNoRequire() {
        assertCompleted("(php/strle<caret> \"a\")", "php/strlen", "(php/strlen \"a\")")
        assertCompleted("(php/age<caret> xs 0)", "php/aget", "(php/aget xs 0)")
    }

    /** The slash is its whole name, not the end of a namespace. */
    fun testCompletingTheDivisionFunctionAddsNoRequire() {
        assertCompleted("(/<caret> 6 3)", "/", "(/ 6 3)")
    }

    private fun assertCompleted(call: String, choice: String, expected: String) {
        myFixture.configureByText("php_interop.phel", "(ns app.main)\n$call\n")
        val before = myFixture.editor.document.text
        myFixture.completeBasic()

        // The only candidate is inserted without a list.
        val list = myFixture.lookup
        if (list == null) {
            assertFalse("nothing is offered in $call", before == myFixture.editor.document.text)
        } else {
            list.currentItem = myFixture.lookupElements!!.single { it.lookupString == choice }
            myFixture.finishLookup('\n')
        }

        assertEquals("(ns app.main)\n$expected\n", myFixture.editor.document.text)
    }
}
