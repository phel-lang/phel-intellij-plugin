package org.phellang.integration.completion

import com.intellij.codeInsight.lookup.LookupElement
import com.intellij.codeInsight.lookup.LookupElementPresentation
import org.phellang.integration.PhelIntegrationTestCase

/** What a `:refer` list may name, in both spellings of a require. */
class PhelReferCompletionTest : PhelIntegrationTestCase() {

    private fun itemsIn(ns: String): List<LookupElement> {
        myFixture.configureByText("refers.phel", ns)

        return myFixture.completeBasic().orEmpty().toList()
    }

    private fun offeredIn(ns: String): List<String> = itemsIn(ns).map { it.lookupString }

    fun testOffersTheNamesOfTheNamespace() {
        val offered = offeredIn("(ns app.main\n  (:require phel.string :refer [<caret>]))")

        assertContainsElements(offered, "join", "split")
        assertDoesntContain(offered, ":as")
    }

    fun testOffersTheNamesOfANamespaceInAVector() {
        val offered = offeredIn("(ns app.main\n  (:require [phel.string :refer [<caret>]]))")

        assertContainsElements(offered, "join", "split")
        assertDoesntContain(offered, ":as")
    }

    fun testLeavesOutANameTheListHas() {
        val offered = offeredIn("(ns app.main\n  (:require [phel.string :refer [join <caret>]]))")

        assertContainsElements(offered, "split")
        assertDoesntContain(offered, "join")
    }

    fun testStillOffersANameTheListDiscards() {
        val offered = offeredIn("(ns app.main\n  (:require phel.string :refer [split #_join <caret>]))")

        assertContainsElements(offered, "join")
        assertDoesntContain(offered, "split")
    }

    /** The documentation holds HTML, which a completion list would show as it is written. */
    fun testDescribesANameWithoutMarkup() {
        val item = itemsIn("(ns app.main\n  (:require phel.bench :refer [<caret>]))").first { it.lookupString == "defbench" }

        assertEquals(" Defines a benchmark function", LookupElementPresentation.renderElement(item).tailText)
    }
}
