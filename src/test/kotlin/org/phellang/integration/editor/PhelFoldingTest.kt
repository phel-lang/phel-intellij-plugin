package org.phellang.integration.editor

import org.phellang.editor.folding.PhelFoldingBuilder
import org.phellang.integration.PhelIntegrationTestCase

class PhelFoldingTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun foldsIn(source: String): List<String?> {
        myFixture.configureByText("folding${fileIndex++}.phel", source)
        return PhelFoldingBuilder()
            .buildFoldRegions(myFixture.file.node, myFixture.editor.document)
            .map { it.placeholderText }
    }

    fun testAnNsFormIsFoldedToItsNamespace() {
        assertEquals(
            listOf("(ns app.main...", "(...)"),
            foldsIn("(ns app.main\n  (:require phel.string\n            phel.walk))\n"),
        )
    }

    fun testADefinitionIsFoldedToItsName() {
        assertEquals(listOf("(def limits..."), foldsIn("(def limits\n  [1 2 3])\n"))
        assertEquals(listOf("(defn double-it..."), foldsIn("(defn double-it [x]\n  (* 2 x))\n"))
    }

    fun testATagOnTheNameIsLeftOut() {
        assertEquals(listOf("(defn build..."), foldsIn("(defn ^map build [x]\n  {:x x})\n"))
    }

    fun testAnyOtherFormIsFoldedToItsHead() {
        assertEquals(listOf("(let..."), foldsIn("(let [total 1]\n  (inc total))\n"))
    }

    fun testAVectorOrMapFoldsOnItsOwnOnlyOutsideAList() {
        assertEquals(listOf("[...]"), foldsIn("[:first-item\n :second-item]\n"))
        assertEquals(listOf("{...}"), foldsIn("{:first-key 1\n :second-key 2}\n"))
        assertEquals(
            listOf("(let..."),
            foldsIn("(let [first-value 1\n      second-value 2]\n  {:first first-value\n   :second second-value})\n"),
        )
    }

    fun testAListInsideAListKeepsItsOwnFold() {
        assertEquals(
            listOf("(defn total...", "(let..."),
            foldsIn("(defn total [x]\n  (let [y (inc x)]\n    (+ x y)))\n"),
        )
    }

    fun testAShortOrSingleLineFormIsNotFolded() {
        assertEmpty(foldsIn("(def a\n  1)\n"))
        assertEmpty(foldsIn("(defn double-it [x] (* 2 x))\n"))
    }
}
