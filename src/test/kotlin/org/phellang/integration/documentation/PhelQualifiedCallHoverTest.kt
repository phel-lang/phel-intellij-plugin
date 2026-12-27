package org.phellang.integration.documentation

import org.phellang.integration.PhelIntegrationTestCase

class PhelQualifiedCallHoverTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun hoverAtLast(source: String, needle: String): String? {
        myFixture.configureByText("qualified_hover${fileIndex++}.phel", source)

        return hoverAt(source.lastIndexOf(needle))
    }

    fun testAnAliasedCallShowsTheFunctionOfItsNamespace() {
        val doc = hoverAtLast("(ns app.main\n  (:require phel.string :as s))\n(s/join \",\" [1 2])\n", "s/join").orEmpty()

        assertTrue(doc, doc.contains("Joins the elements of coll"))
    }

    fun testACallByTheShortNamespaceShowsItsFunction() {
        val source = "(ns app.main\n  (:require phel.string))\n(string/replace \"a\" \"a\" \"b\")\n"
        val doc = hoverAtLast(source, "string/replace").orEmpty()

        assertTrue(doc, doc.contains("(replace s match replacement)"))
    }

    fun testACallByTheFullNamespaceIsNotTheProjectNamespaceOfThatShortName() {
        myFixture.addFileToProject("src/app/string.phel", "(ns app.string)\n(defn upper-case \"Mine.\" [s] s)\n")
        val source = "(ns app.main\n  (:require phel.string))\n(phel.string/upper-case \"a\")\n"
        val doc = hoverAtLast(source, "phel.string/upper-case").orEmpty()

        assertTrue(doc, doc.contains("Converts string to all upper-case."))
    }

    fun testACoreCallByItsNamespaceShowsTheCoreFunction() {
        val doc = hoverAtLast("(ns app.main)\n(core/map inc [1 2])\n", "core/map").orEmpty()

        assertTrue(doc, doc.contains("(map f coll)"))
    }

    fun testTheDivisionFunctionByAnAlias() {
        val doc = hoverAtLast("(ns app.main\n  (:require phel.core :as c))\n(c// 6 3)\n", "c//").orEmpty()

        assertTrue(doc, doc.contains("Returns the nominator divided by all the denominators."))
    }

    fun testAWhitespaceHasNoDocumentation() {
        assertNull(hoverAtLast("(ns app.main)\n\n\n(map inc [1])\n", "\n\n"))
    }
}
