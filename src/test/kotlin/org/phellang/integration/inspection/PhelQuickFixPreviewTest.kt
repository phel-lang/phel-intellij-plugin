package org.phellang.integration.inspection

import com.intellij.codeInsight.intention.IntentionAction
import com.intellij.codeInspection.LocalInspectionTool
import org.phellang.inspection.PhelUnresolvedSymbolInspection
import org.phellang.inspection.PhelUnusedImportInspection
import org.phellang.inspection.PhelUnusedLetBindingInspection
import org.phellang.inspection.deprecated.PhelBackslashNamespaceInspection
import org.phellang.inspection.deprecated.PhelDeprecatedFunctionInspection
import org.phellang.inspection.deprecated.PhelKeyFirstDestructuringInspection
import org.phellang.inspection.deprecated.PhelRemovedShortFnInspection
import org.phellang.integration.PhelIntegrationTestCase

class PhelQuickFixPreviewTest : PhelIntegrationTestCase() {

    fun testCreateFunction() = assertPreview(
        PhelUnresolvedSymbolInspection::class.java,
        "Create function 'greet'",
        "(ns app.main)\n\n(defn main [user] (gr<caret>eet user))\n",
        "(ns app.main)\n\n(defn greet [user]\n  )\n\n(defn main [user] (greet user))\n",
    )

    fun testConvertToHashFn() = assertPreview(
        PhelRemovedShortFnInspection::class.java,
        "Convert to #(...)",
        "(ns app.main)\n(map <caret>|(+ $1 $2) [1] [2])\n",
        "(ns app.main)\n(map #(+ %1 %2) [1] [2])\n",
    )

    fun testConvertToDotSeparatedNamespace() = assertPreview(
        PhelBackslashNamespaceInspection::class.java,
        "Convert to dot-separated name",
        "(ns app<caret>\\main)\n(def x 1)\n",
        "(ns app.main)\n(def x 1)\n",
    )

    fun testSwapToBindingFirst() = assertPreview(
        PhelKeyFirstDestructuringInspection::class.java,
        "Swap to binding-first destructuring",
        "(ns app.main)\n(defn f [{:na<caret>me  n :age a}] [n a])\n",
        "(ns app.main)\n(defn f [{n  :name :age a}] [n a])\n",
    )

    fun testRemoveUnusedImport() = assertPreview(
        PhelUnusedImportInspection::class.java,
        "Remove unused import",
        "(ns app.main\n  (:require phel.st<caret>ring)\n  (:require phel.walk))\n(walk/walk inc inc [1])\n",
        "(ns app.main\n  (:require phel.walk))\n(walk/walk inc inc [1])\n",
    )

    fun testRemoveUnusedImportKeepsTheOthersOfItsClause() = assertPreview(
        PhelUnusedImportInspection::class.java,
        "Remove unused import",
        "(ns app.main\n  (:require [phel.st<caret>ring :as s]\n            [phel.walk :as w]))\n(w/walk inc inc [1])\n",
        "(ns app.main\n  (:require [phel.walk :as w]))\n(w/walk inc inc [1])\n",
    )

    fun testRemoveUnusedLetBinding() = assertPreview(
        PhelUnusedLetBindingInspection::class.java,
        "Remove unused let binding",
        "(ns app.main)\n(let [a 1 un<caret>used 2] a)\n",
        "(ns app.main)\n(let [a 1] a)\n",
    )

    fun testRemoveUnusedLetBindingKeepsTheNextOneApart() = assertPreview(
        PhelUnusedLetBindingInspection::class.java,
        "Remove unused let binding",
        "(ns app.main)\n(let [a 1 un<caret>used 2 b 3] (+ a b))\n",
        "(ns app.main)\n(let [a 1 b 3] (+ a b))\n",
    )

    fun testRemoveUnusedLetBindingTakesTheValueAfterADiscardedForm() = assertPreview(
        PhelUnusedLetBindingInspection::class.java,
        "Remove unused let binding",
        "(ns app.main)\n(let [a 1 un<caret>used #_1 2] a)\n",
        "(ns app.main)\n(let [a 1] a)\n",
    )

    fun testRemoveUnusedLetBindingIsNotOfferedWhereTheRestWouldBeInvalid() {
        val sources = listOf(
            "(for [it<caret>em :in [1 2]] 1)",
            "(doseq [it<caret>em [1 2]] 1)",
            "(foreach [it<caret>em [1 2]] 1)",
            "(dotimes [it<caret>em 3] 1)",
            "(if-let [it<caret>em 1] 2 3)",
            "(loop [it<caret>em 1] 2)",
            "(let [[it<caret>em b] [1 2]] b)",
            "(let [{it<caret>em :a b :b} {:a 1 :b 2}] b)",
            "(defmacro m [] `(let [it<caret>em# 1] 2))",
        )
        myFixture.enableInspections(PhelUnusedLetBindingInspection::class.java)

        val offered = sources.filter { source ->
            myFixture.configureByText("not_offered.phel", "(ns app.main)\n$source\n")
            val warnings = myFixture.doHighlighting().mapNotNull { it.description }
            assertTrue("$source: $warnings", warnings.any { it.startsWith("Binding 'item") })

            myFixture.availableIntentions.any { it.text == "Remove unused let binding" }
        }

        assertEquals(emptyList<String>(), offered)
    }

    fun testReplaceDeprecatedFunction() = assertPreview(
        PhelDeprecatedFunctionInspection::class.java,
        "Replace with 'to-array'",
        "(ns app.main)\n(to-php<caret>-array [1])\n",
        "(ns app.main)\n(to-array [1])\n",
    )

    fun testImportNamespace() {
        addUtilNamespace()
        assertPreview(
            null,
            "Import 'app.util'",
            "(ns app.main)\n(defn main [] (app.util/hel<caret>per 1))\n",
            "(ns app.main\n  (:require app.util))\n(defn main [] (app.util/helper 1))\n",
        )
    }

    fun testChangeImport() {
        addUtilNamespace()
        assertPreview(
            null,
            "Change to 'app.util'",
            "(ns app.main\n  (:require   wrong.ut<caret>il   :as u))\n(u/helper 1)\n",
            "(ns app.main\n  (:require   app.util   :as u))\n(u/helper 1)\n",
        )
    }

    fun testRemoveDuplicateImport() = assertPreview(
        null,
        "Remove duplicate import",
        "(ns app.main\n  (:require phel.walk)\n  (:require phel.w<caret>alk))\n(walk/walk inc inc [1])\n",
        "(ns app.main\n  (:require phel.walk))\n(walk/walk inc inc [1])\n",
    )

    fun testRemoveDuplicateImportOfTheSameClause() = assertPreview(
        null,
        "Remove duplicate import",
        "(ns app.main\n  (:require phel.walk phel.w<caret>alk))\n(walk/walk inc inc [1])\n",
        "(ns app.main\n  (:require phel.walk))\n(walk/walk inc inc [1])\n",
    )

    private fun addUtilNamespace() = myFixture.addFileToProject("src/app/util.phel", "(ns app.util)\n(defn helper [x] x)\n")

    private fun assertPreview(inspection: Class<out LocalInspectionTool>?, name: String, source: String, expected: String) {
        inspection?.let { myFixture.enableInspections(it) }
        myFixture.configureByText("preview.phel", source)
        val fix = myFixture.availableIntentions.singleOrNull { it.text == name }
            ?: error("'$name' is not offered, only ${myFixture.availableIntentions.map(IntentionAction::getText)}")

        assertEquals(expected, myFixture.getIntentionPreviewText(fix))
        myFixture.launchAction(fix)
        assertEquals(expected, myFixture.file.text)
    }
}
