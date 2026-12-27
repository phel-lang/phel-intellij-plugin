package org.phellang.integration.php

import org.phellang.integration.PhelIntegrationTestCase

/** The IDE asks the handler for a typed key in every language. */
class PhpTypingTest : PhelIntegrationTestCase() {

    private fun assertTyping(before: String, typed: Char, after: String) {
        myFixture.configureByText("a.php", "<?php\n$before")
        myFixture.type(typed)

        myFixture.checkResult("<?php\n$after")
    }

    fun testAnOpeningBracketIsClosedInPhpToo() {
        assertTyping("foo<caret>", '(', "foo(<caret>)")
        assertTyping("foo(<caret>);", '[', "foo([<caret>]);")
        assertTyping("function foo()\n<caret>", '{', "function foo()\n{<caret>}")
    }
}
