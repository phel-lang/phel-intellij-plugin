package org.phellang.integration.inspection

import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.inspection.PhelUnusedLetBindingInspection
import org.phellang.language.psi.files.PhelFile

class PhelUnusedLetBindingInspectionIntegrationTest : PhelIntegrationTestCase() {

    fun testBareSymbolValueCountsAsUsage() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let [x 1 y x]\n    (println y)))\n")
        assertTrue("x is used as y's value, so nothing should be flagged: $warnings", warnings.isEmpty())
    }

    fun testABindingReadByALaterFormOfTheBodyIsNotFlagged() {
        val warnings = inspect("(ns app.m)\n(defn f []\n  (let [x 1]\n    (println 0)\n    (println x)))\n")
        assertTrue("x is read by the second form: $warnings", warnings.isEmpty())
    }

    fun testTrulyUnusedBindingIsFlagged() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let [unused 1]\n    42))\n")
        assertEquals(listOf("Binding 'unused' is never used."), warnings)
    }

    fun testUnusedNameInsideADestructuringPatternIsFlagged() {
        val warnings = inspect("(ns app\\m)\n(defn f [m]\n  (let [{used :a unused :b} m]\n    (println used)))\n")
        assertEquals(listOf("Binding 'unused' is never used."), warnings)
    }

    fun testPatternKeysAndDefaultsAreNotBindings() {
        val warnings = inspect("(ns app\\m)\n(defn f [m]\n  (let [{n :name :or {n 1} :as all} m]\n    (println n all)))\n")
        assertTrue("nothing to flag: $warnings", warnings.isEmpty())
    }

    /** An `:or` default is evaluated, after the names before its pattern are bound. */
    fun testABindingReadByADefaultOfALaterPatternIsNotFlagged() {
        val warnings = inspect("(ns app.m)\n(defn f [m]\n  (let [a 1 {:keys [n] :or {n a}} m]\n    n))\n")
        assertTrue("a is the default of n: $warnings", warnings.isEmpty())
    }

    fun testANameWithADefaultIsStillFlagged() {
        val warnings = inspect("(ns app.m)\n(defn f [m]\n  (let [{:keys [n] :or {n 1}} m]\n    m))\n")
        assertEquals(listOf("Binding 'n' is never used."), warnings)
    }

    fun testUnusedBindingInAnIfSomeIsFlagged() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (if-some [unused 1]\n    42\n    43))\n")
        assertEquals(listOf("Binding 'unused' is never used."), warnings)
    }

    fun testUnusedBindingInAWhenFirstIsFlagged() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (when-first [unused [1 2]]\n    42))\n")
        assertEquals(listOf("Binding 'unused' is never used."), warnings)
    }

    /** What runs is `(case x 1 y 0)`. */
    fun testABindingReadByTheResultOfACaseInAThreadingMacroIsNotFlagged() {
        val warnings = inspect("(ns app.m)\n(defn f [x]\n  (let [y 1]\n    (-> x (case 1 y 0))))\n")
        assertTrue("y is the result for 1: $warnings", warnings.isEmpty())
    }

    fun testUnderscorePrefixedBindingIsIgnored() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let [_ignored 1]\n    42))\n")
        assertTrue("intentionally-unused _-prefixed binding should be ignored: $warnings", warnings.isEmpty())
    }

    fun testDiscardBeforeBindingVectorStillInspects() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let #_junk [unused 1]\n    42))\n")
        assertEquals(listOf("Binding 'unused' is never used."), warnings)
    }

    fun testDiscardInsideBindingVectorKeepsPairingAligned() {
        // `#_gap` is discarded, so `used` is the name and `1` its value.
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let [#_gap used 1]\n    (println used)))\n")
        assertTrue("pairing must stay aligned past the discard: $warnings", warnings.isEmpty())
    }

    fun testTypeTagOfTheSameNameIsNotAUsage() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let [atom 1]\n    (fn [^atom x] x)))\n")
        assertEquals(listOf("Binding 'atom' is never used."), warnings)
    }

    /** The code that comes in with `~@body` can read `it`, but not `it#`, which Phel renames. */
    fun testABindingOfATemplateThatPutsInCode() {
        fun warningsFor(template: String) = inspect("(ns app.m)\n(defmacro with-it [& body] `$template)\n")

        assertEmpty(warningsFor("(let [it 1] ~@body)"))
        assertEmpty(warningsFor("(let [it 1] (println (do ~@body)))"))
        assertEmpty(warningsFor("(let [it 1 result# (do ~@body)] result#)"))
        assertEquals(listOf("Binding 'it#' is never used."), warningsFor("(let [it# 1] ~@body)"))
        assertEquals(listOf("Binding 'it' is never used."), warningsFor("(let [other ~(first body) it 1] other)"))
    }

    fun testABindingOfTheMacroItselfIsNotReadByItsTemplate() {
        assertEquals(
            listOf("Binding 'unused' is never used."),
            inspect("(ns app.m)\n(defmacro m [x] (let [unused 1 used x] `(println ~used)))\n"),
        )
    }

    private fun inspect(text: String): List<String> {
        val file = myFixture.configureByText("a.phel", text) as PhelFile
        return problemsIn(file, PhelUnusedLetBindingInspection::class.java).map { it.descriptionTemplate }
    }
}
