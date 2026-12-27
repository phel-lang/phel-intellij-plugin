package org.phellang.integration.completion

import com.intellij.codeInsight.lookup.LookupElement
import com.intellij.codeInsight.lookup.LookupElementPresentation
import org.phellang.integration.PhelIntegrationTestCase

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

    fun testOffersTheDivisionFunction() {
        val offered = offeredIn("(ns app.main\n  (:require phel.core :refer [<caret>]))")

        assertContainsElements(offered, "/", "map")
        assertDoesntContain(offered, "")
    }

    fun testLeavesOutANameTheListHas() {
        val offered = offeredIn("(ns app.main\n  (:require [phel.string :refer [join <caret>]]))")

        assertContainsElements(offered, "split")
        assertDoesntContain(offered, "join")

        myFixture.addFileToProject("src/lib/shapes.phel", "(ns lib.shapes)\n(def area 1)\n(def circle 1)\n(def square 1)\n")

        assertSameElements(offeredIn("(ns app.main\n  (:require lib.shapes :refer [area <caret>]))"), "circle", "square")
    }

    fun testStillOffersANameTheListDiscards() {
        val offered = offeredIn("(ns app.main\n  (:require phel.string :refer [split #_join <caret>]))")

        assertContainsElements(offered, "join")
        assertDoesntContain(offered, "split")
    }

    fun testShowsTheFieldsOfARecord() {
        myFixture.addFileToProject("src/lib/people.phel", "(ns lib.people)\n(defrecord Person [name age])\n(defn greet [person] person)\n")

        val offered = itemsIn("(ns app.main\n  (:require lib.people :refer [<caret>]))")

        assertEquals("(Person name age)", LookupElementPresentation.renderElement(offered.first { it.lookupString == "Person" }).typeText)
    }

    /** The documentation holds HTML, which a completion list would show as it is written. */
    fun testDescribesANameWithoutMarkup() {
        val item = itemsIn("(ns app.main\n  (:require phel.bench :refer [<caret>]))").first { it.lookupString == "defbench" }

        assertEquals(" Defines a benchmark function", LookupElementPresentation.renderElement(item).tailText)
    }
}
