package org.phellang.integration.documentation

import org.phellang.documentation.PhelDocumentationProvider
import org.phellang.integration.PhelIntegrationTestCase

/** Hover the way the editor asks for it: the element at the caret first, then its documentation. */
class PhelDocumentationProviderTest : PhelIntegrationTestCase() {

    private val provider = PhelDocumentationProvider()
    private var fileIndex = 0

    private fun hoverAtLast(source: String, needle: String): String? {
        val file = myFixture.configureByText("provider_hover${fileIndex++}.phel", source)
        val offset = source.lastIndexOf(needle)
        val leaf = file.findElementAt(offset)
        val target = provider.getCustomDocumentationElement(myFixture.editor, file, leaf, offset)

        return provider.generateDoc(target, leaf)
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

    fun testACoreCallByItsNamespaceShowsTheCoreFunction() {
        val doc = hoverAtLast("(ns app.main)\n(core/map inc [1 2])\n", "core/map").orEmpty()

        assertTrue(doc, doc.contains("(map f coll)"))
    }

    fun testAWhitespaceHasNoDocumentation() {
        assertNull(hoverAtLast("(ns app.main)\n\n\n(map inc [1])\n", "\n\n"))
    }
}
