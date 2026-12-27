package org.phellang.integration.completion

import com.intellij.codeInsight.lookup.LookupElementPresentation
import org.phellang.integration.PhelIntegrationTestCase

class PhelProjectCompletionTest : PhelIntegrationTestCase() {

    fun testARowShowsHowTheDefinitionIsCalledAndWhatItIs() {
        val rows = mapOf(
            "(defn area [width height] 1)" to "area: (area width height) function",
            "(def limit 10)" to "limit: limit value",
            "(defmacro twice [form] form)" to "twice: (twice form) macro",
            "(defstruct point [x y])" to "point: (point x y) struct",
            "(definterface Shape (size [this]))" to "Shape: (Shape ...) interface",
            "(defexception TooLarge)" to "TooLarge: (TooLarge) exception",
            "(defenum Suit :hearts :spades)" to "Suit: (Suit) enum",
            "(defprotocol Sized (size-of [this]))" to "Sized: (Sized) protocol",
            "(defrecord Person [name])" to "Person: (Person name) record",
            "(deftype Counter [n])" to "Counter: (Counter n) type",
            "(defmulti describe :kind)" to "describe: (describe) multimethod",
        )
        myFixture.addFileToProject("src/lib/shapes.phel", rows.keys.joinToString("\n", prefix = "(ns lib.shapes)\n"))
        myFixture.configureByText("main.phel", "(ns app.main\n  (:require lib.shapes :as s))\n(s/<caret>)\n")

        val offered = myFixture.completeBasic().map { item ->
            LookupElementPresentation.renderElement(item).run { "${itemText?.removePrefix("s/")}: $typeText$tailText" }
        }

        assertContainsElements(offered, rows.values)
    }
}
