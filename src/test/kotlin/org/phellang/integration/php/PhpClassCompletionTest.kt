package org.phellang.integration.php

/** What completion offers for a class of PHP. */
class PhpClassCompletionTest : PhpClassTestCase() {

    /** The `size` of an object is only there with the object: `(.-size foo)`. */
    fun testTheMembers() {
        assertSameElements(offeredFor("Foo/<caret>"), "Foo/", "Foo/\$count", "Foo/.area", "Foo/LIMIT", "Foo/create")
    }

    fun testAMemberByTheStartOfItsName() {
        assertEquals(listOf("Foo/\$count"), offeredFor("Foo/\$co<caret>"))
        assertEquals(listOf("Foo/\$count"), offeredFor("Foo/\$<caret>"))
        assertEquals(listOf("Foo/.area"), offeredFor("Foo/.<caret>"))
    }

    fun testAMemberByItsNameInPhp() {
        assertEquals(listOf("Foo/\$count"), offeredFor("Foo/co<caret>"))
        assertEquals(listOf("Foo/.area"), offeredFor("Foo/ar<caret>"))
    }

    /** All of them, or the only one, which the IDE takes at once. */
    private fun offeredFor(use: String): List<String> {
        myFixture.configureByText("main.phel", "(ns a.b (:use App.Foo))\n(str $use)\n")

        return myFixture.completeBasic()?.map { it.lookupString }
            ?: listOf(myFixture.file.text.substringAfter("(str ").substringBefore(")"))
    }
}
