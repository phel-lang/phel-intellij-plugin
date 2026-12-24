package org.phellang.integration.completion

import com.intellij.codeInsight.lookup.Lookup
import org.phellang.integration.PhelIntegrationTestCase

class PhelHyphenatedStdlibCompletionTest : PhelIntegrationTestCase() {

    fun testAnAliasOfTheNamespaceOffersItsFunctions() {
        val offered = offeredAt("(ns app.main\n  (:require phel.http-client :as hc))\n(defn f [] (hc/<caret>))\n")

        assertContainsElements(offered, "hc/get", "hc/post")
        assertTrue("everything offered must respect `hc/`, got: $offered", offered.all { it.startsWith("hc/") })
    }

    fun testTheDefaultQualifierOffersItsFunctions() {
        val offered = offeredAt("(ns app.main\n  (:require phel.http-client))\n(defn f [] (http-client/<caret>))\n")

        assertContainsElements(offered, "http-client/get", "http-client/post")
    }

    fun testTheUnderscoreSpellingIsNotOffered() {
        val offered = offeredAt("(ns app.main)\n(defn f [] (http<caret>))\n")

        assertContainsElements(offered, "http-client/get")
        assertEmpty(offered.filter { it.startsWith("http_client/") })
    }

    fun testAcceptingAFunctionRequiresTheHyphenatedNamespace() {
        val text = accepted("(ns app.main)\n(defn f [] (http-client/ge<caret>))\n", "http-client/get")

        assertTrue(text, text.contains("(http-client/get"))
        assertTrue(text, text.contains("(:require phel.http-client)"))
        assertFalse(text, text.contains("http_client"))
    }

    private fun offeredAt(source: String): List<String> {
        myFixture.configureByText("hyphenated.phel", source)
        myFixture.completeBasic()
        return myFixture.lookupElementStrings.orEmpty()
    }

    private fun accepted(source: String, lookupString: String): String {
        myFixture.configureByText("hyphenated_accept.phel", source)
        // Null when the platform inserted a sole candidate.
        val offered = myFixture.completeBasic()
        if (offered != null) {
            myFixture.lookup.currentItem = offered.firstOrNull { it.lookupString == lookupString }
                ?: error("$lookupString not offered, got: ${offered.map { it.lookupString }}")
            myFixture.finishLookup(Lookup.NORMAL_SELECT_CHAR)
        }
        return myFixture.file.text
    }
}
