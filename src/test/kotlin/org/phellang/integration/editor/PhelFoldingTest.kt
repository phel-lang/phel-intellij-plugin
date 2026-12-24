package org.phellang.integration.editor

import com.intellij.lang.folding.LanguageFolding
import com.intellij.testFramework.DumbModeTestUtils
import com.intellij.testFramework.EditorTestUtil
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

    fun testAnArityIsFoldedToItsParameters() {
        assertEquals(
            listOf("(defn total...", "([x]...", "([x & more]..."),
            foldsIn("(defn total\n  ([x]\n    (inc x))\n  ([x & more]\n    (apply + x more)))\n"),
        )
        assertEquals(
            listOf("(fn...", "(...)"),
            foldsIn("(fn\n  ([{:keys [first-name\n            last-name]}]\n    first-name))\n"),
        )
    }

    fun testFormsNextToEachOtherFoldOnTheirOwn() {
        assertEquals(listOf("(def aa...", "(def bb..."), foldsIn("(def aa\n  [1 2 3])\n(def bb\n  [4 5 6])\n"))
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

    fun testVectorsAndMapsFoldInsideEachOther() {
        assertEquals(listOf("[...]", "{...}", "[...]"), foldsIn("[{:first-key [1000 2000\n              3000 4000]}\n 5]\n"))
    }

    fun testAFormWithoutANameIsFoldedToItsHead() {
        assertEquals(listOf("(defn..."), foldsIn("(defn\n  [x] (* 2 x))\n"))
        assertEquals(listOf("(ns..."), foldsIn("(ns\n  (:require phel.string))\n"))
        assertEquals(listOf("(...)"), foldsIn("((get handlers :first)\n  request)\n"))
        assertEquals(listOf("(...)"), foldsIn("(\n               )\n"))
    }

    fun testAnEmptyFileHasNoFolds() {
        assertEmpty(foldsIn(""))
    }

    fun testADiscardedFormIsNoHeadAndNoName() {
        assertEquals(listOf("(let..."), foldsIn("(#_when let [total 1]\n  (inc total))\n"))
        assertEquals(listOf("(defn fresh..."), foldsIn("(defn #_old fresh [x]\n  (* 2 x))\n"))
    }

    fun testAFoldCoversTheWholeForm() {
        myFixture.configureByText("range.phel", "(def a 1)\n\n(def limits\n  [1 2 3])\n")
        val folds = PhelFoldingBuilder().buildFoldRegions(myFixture.file.node, myFixture.editor.document)

        assertEquals(listOf("(def limits\n  [1 2 3])"), folds.map { it.range.substring(myFixture.file.text) })
    }

    fun testAShortOrSingleLineFormIsNotFolded() {
        assertEmpty(foldsIn("(def ab\n  123)\n[1 2 3\n 4 5 6]\n{:a 1\n :bcd 2}\n"))
        assertEquals(listOf("(def ab...", "[...]", "{...}"), foldsIn("(def ab\n  1234)\n[1 2 3\n 4 5 67]\n{:a 1\n :bcd 23}\n"))
        assertEmpty(foldsIn("(defn double-it [x] (* 2 x))\n"))
    }

    fun testAHalfTypedFormFolds() {
        assertEquals(listOf("(defn total...", "(let..."), foldsIn("(defn total [x]\n  (let [y (inc x)]\n    (+ x y)"))
    }

    fun testAnOpenedFileIsNotFolded() {
        myFixture.configureByText("opened.phel", "(def limits\n  [1 2 3])\n")
        EditorTestUtil.buildInitialFoldingsInBackground(myFixture.editor)

        val folds = myFixture.editor.foldingModel.allFoldRegions
        assertEquals(listOf("(def limits..."), folds.map { it.placeholderText })
        assertTrue(folds.single().isExpanded)
    }

    fun testFoldsWhileTheIdeIndexes() {
        myFixture.configureByText("indexing.phel", "(def limits\n  [1 2 3])\n")

        val folds = DumbModeTestUtils.computeInDumbModeSynchronously(project) {
            LanguageFolding.buildFoldingDescriptors(PhelFoldingBuilder(), myFixture.file, myFixture.editor.document, false)
        }
        assertEquals(listOf("(def limits..."), folds.map { it.placeholderText })
    }
}
