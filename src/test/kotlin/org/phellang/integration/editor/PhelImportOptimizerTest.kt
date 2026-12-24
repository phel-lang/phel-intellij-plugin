package org.phellang.integration.editor

import com.intellij.codeInsight.actions.OptimizeImportsProcessor
import org.phellang.integration.PhelIntegrationTestCase

class PhelImportOptimizerTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun optimized(source: String): String {
        val file = myFixture.configureByText("opt${fileIndex++}.phel", source)
        OptimizeImportsProcessor(project, file).run()

        return file.text
    }

    fun testRemovesAnUnusedRequire() {
        val optimized = optimized(
            "(ns app\\m\n  (:require phel\\str :as str))\n\n(defn f [] 1)\n"
        )

        assertFalse("the unused require should be gone: $optimized", optimized.contains("phel\\str"))
    }

    fun testKeepsARequireThatIsUsed() {
        val source = "(ns app\\m\n  (:require phel\\str :as str))\n\n(defn f [] (str/join \",\" []))\n"

        assertEquals(source, optimized(source))
    }

    fun testRemovesEveryUnusedRequireInOnePass() {
        val optimized = optimized(
            "(ns app\\m\n" +
                "  (:require phel\\str :as str)\n" +
                "  (:require phel\\json :as json)\n" +
                "  (:require phel\\html :as html))\n\n" +
                "(defn f [] 1)\n"
        )

        assertFalse(optimized, optimized.contains("phel\\str"))
        assertFalse(optimized, optimized.contains("phel\\json"))
        assertFalse(optimized, optimized.contains("phel\\html"))
    }

    fun testKeepsTheUsedOnesWhileRemovingTheRest() {
        val optimized = optimized(
            "(ns app\\m\n" +
                "  (:require phel\\str :as str)\n" +
                "  (:require phel\\json :as json))\n\n" +
                "(defn f [] (json/encode {}))\n"
        )

        assertTrue("the used require must survive: $optimized", optimized.contains("phel\\json"))
        assertFalse("the unused one must go: $optimized", optimized.contains("phel\\str"))
    }

    fun testKeepsAReferRequire() {
        val source = "(ns app\\m\n  (:require phel\\test :refer [deftest is]))\n\n(defn f [] 1)\n"

        assertEquals(source, optimized(source))
    }

    fun testLeavesAFileWithNoRequiresAlone() {
        val source = "(ns app\\m)\n\n(defn f [] 1)\n"

        assertEquals(source, optimized(source))
    }

    fun testNeverRemovesTheNamespaceDeclarationItself() {
        val optimized = optimized("(ns app\\m\n  (:require phel\\str :as str))\n\n(defn f [] 1)\n")

        assertTrue("the ns declaration must survive: $optimized", optimized.contains("(ns app\\m"))
    }

    fun testKeepsTheUsedNamespaceOfAClause() {
        val optimized = optimized(
            "(ns app.main\n" +
                "  (:require phel.string :as s\n" +
                "            [phel.walk :as w]\n" +
                "            ^:x phel.json :as j\n" +
                "            [phel.html :as h]))\n\n" +
                "(w/walk inc inc [1])\n"
        )

        assertEquals("(ns app.main\n  (:require [phel.walk :as w]))\n\n(w/walk inc inc [1])\n", optimized)
    }

    fun testRemovesANamespaceOnALineOfItsOwn() {
        val optimized = optimized(
            "(ns app.main\n  (:require\n    phel.walk\n    phel.string\n    phel.json :as json))\n\n(walk/walk json/encode inc [1])\n"
        )

        assertEquals(
            "(ns app.main\n  (:require\n    phel.walk\n    phel.json :as json))\n\n(walk/walk json/encode inc [1])\n",
            optimized,
        )
    }

    fun testKeepsTheCommentsAndDiscardedFormsOfAClause() {
        val optimized = optimized(
            "(ns app.main\n" +
                "  (:require #_phel.html phel.string phel.walk ; walking\n" +
                "            ; for later\n" +
                "            phel.json))\n\n" +
                "(walk/walk inc inc [1])\n"
        )

        assertEquals(
            "(ns app.main\n" +
                "  (:require #_phel.html phel.walk ; walking\n" +
                "            ; for later\n" +
                "            ))\n\n" +
                "(walk/walk inc inc [1])\n",
            optimized,
        )
    }

    fun testKeepsAClauseThatHoldsAnythingElse() {
        assertEquals(
            "(ns app.main\n  (:require #_phel.html))\n\n(defn f [] 1)\n",
            optimized("(ns app.main\n  (:require #_phel.html phel.string))\n\n(defn f [] 1)\n"),
        )
        assertEquals(
            "(ns app.main\n  (:require ; strings\n    ))\n\n(defn f [] 1)\n",
            optimized("(ns app.main\n  (:require phel.string ; strings\n    ))\n\n(defn f [] 1)\n"),
        )
    }

    fun testDoesNotPutTheClosingParenBehindAComment() {
        val optimized = optimized("(ns app.main\n  ; imports\n  (:require phel.string))\n\n(defn f [] 1)\n")

        assertEquals("(ns app.main\n  ; imports\n  )\n\n(defn f [] 1)\n", optimized)
    }

    fun testKeepsAnImportUsedByItsClojureName() {
        val source = "(ns app.main\n  (:require phel.walk))\n\n(clojure.walk/walk inc inc [1])\n"

        assertEquals(source, optimized(source))
    }

    fun testKeepsAnImportWithADottedAlias() {
        val source = "(ns app.main\n  (:require phel.walk :as my.walk))\n\n(my.walk/walk inc inc [1])\n"

        assertEquals(source, optimized(source))
    }
}
