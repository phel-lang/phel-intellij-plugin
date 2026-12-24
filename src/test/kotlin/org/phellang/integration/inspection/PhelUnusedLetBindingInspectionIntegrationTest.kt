package org.phellang.integration.inspection

import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiRecursiveElementVisitor
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.inspection.PhelUnusedLetBindingInspection
import org.phellang.language.psi.files.PhelFile

/**
 * Fixture-level checks for the unused-let-binding inspection. In particular guards the
 * regression where a binding used only as a *bare symbol value* of a later binding —
 * `(let [x 1 y x] ...)` — was wrongly flagged as unused.
 */
class PhelUnusedLetBindingInspectionIntegrationTest : PhelIntegrationTestCase() {

    fun testBareSymbolValueCountsAsUsage() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let [x 1 y x]\n    (println y)))\n")
        assertTrue("x is used as y's value, so nothing should be flagged: $warnings", warnings.isEmpty())
    }

    fun testTrulyUnusedBindingIsFlagged() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let [unused 1]\n    42))\n")
        assertEquals(listOf("Binding 'unused' is never used."), warnings)
    }

    fun testUsedBindingIsNotFlagged() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let [used 1]\n    (println used)))\n")
        assertTrue("used binding should not be flagged: $warnings", warnings.isEmpty())
    }

    /** A map pattern binds several names at once; each is checked on its own. */
    fun testUnusedNameInsideADestructuringPatternIsFlagged() {
        val warnings = inspect("(ns app\\m)\n(defn f [m]\n  (let [{used :a unused :b} m]\n    (println used)))\n")
        assertEquals(listOf("Binding 'unused' is never used."), warnings)
    }

    /** The lookup key half of a binding-first pair, and an `:or` default, introduce no names. */
    fun testPatternKeysAndDefaultsAreNotBindings() {
        val warnings = inspect("(ns app\\m)\n(defn f [m]\n  (let [{n :name :or {n 1} :as all} m]\n    (println n all)))\n")
        assertTrue("nothing to flag: $warnings", warnings.isEmpty())
    }

    /** An `:or` default is evaluated, after the names before its pattern are bound. */
    fun testABindingReadByADefaultOfALaterPatternIsNotFlagged() {
        val warnings = inspect("(ns app.m)\n(defn f [m]\n  (let [a 1 {:keys [n] :or {n a}} m]\n    n))\n")
        assertTrue("a is the default of n: $warnings", warnings.isEmpty())
    }

    /** The key of an `:or` names the binding it is for, and reads nothing. */
    fun testANameWithADefaultIsStillFlagged() {
        val warnings = inspect("(ns app.m)\n(defn f [m]\n  (let [{:keys [n] :or {n 1}} m]\n    m))\n")
        assertEquals(listOf("Binding 'n' is never used."), warnings)
    }

    /**
     * `if-some` and `when-some` bind a vector exactly as `if-let` and `when-let` do. They were
     * absent from PhelSpecialForms.LET_LIKE, so the inspection never looked inside them at all.
     */
    fun testUnusedBindingInAnIfSomeIsFlagged() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (if-some [unused 1]\n    42\n    43))\n")
        assertEquals(listOf("Binding 'unused' is never used."), warnings)
    }

    fun testUsedBindingInAWhenSomeIsNotFlagged() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (when-some [used 1]\n    (println used)))\n")
        assertTrue("used binding should not be flagged: $warnings", warnings.isEmpty())
    }

    /**
     * `when-first` binds the head of a collection with `when-let`'s shape, and was the same omission
     * a second time: absent from LET_LIKE, so nothing looked inside it either.
     */
    fun testUnusedBindingInAWhenFirstIsFlagged() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (when-first [unused [1 2]]\n    42))\n")
        assertEquals(listOf("Binding 'unused' is never used."), warnings)
    }

    fun testUsedBindingInAWhenFirstIsNotFlagged() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (when-first [used [1 2]]\n    (println used)))\n")
        assertTrue("used binding should not be flagged: $warnings", warnings.isEmpty())
    }

    /** Either branch counts as usage: the binding is in scope for both. */
    fun testBindingUsedOnlyInTheElseBranchOfAnIfSomeIsNotFlagged() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (if-some [v 1]\n    42\n    (println v)))\n")
        assertTrue("v is used in the else branch: $warnings", warnings.isEmpty())
    }

    fun testUnderscorePrefixedBindingIsIgnored() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let [_ignored 1]\n    42))\n")
        assertTrue("intentionally-unused _-prefixed binding should be ignored: $warnings", warnings.isEmpty())
    }

    /** A `#_` before the binding vector must not hide the let form from the inspection. */
    fun testDiscardBeforeBindingVectorStillInspects() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let #_junk [unused 1]\n    42))\n")
        assertEquals(listOf("Binding 'unused' is never used."), warnings)
    }

    /** A `#_`-discarded binding must not shift the name/value pairing in the binding vector. */
    fun testDiscardInsideBindingVectorKeepsPairingAligned() {
        // Active bindings are `[used 1]`: `used` is the name, `1` the value, and it is used.
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let [#_gap used 1]\n    (println used)))\n")
        assertTrue("pairing must stay aligned past the discard: $warnings", warnings.isEmpty())
    }

    /** `^atom` names a type: it is not a read of a binding that happens to be called `atom`. */
    fun testTypeTagOfTheSameNameIsNotAUsage() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let [atom 1]\n    (fn [^atom x] x)))\n")
        assertEquals(listOf("Binding 'atom' is never used."), warnings)
    }

    /** Runs the inspection's visitor over every element and returns the reported messages. */
    private fun inspect(text: String): List<String> {
        val file = myFixture.configureByText("a.phel", text) as PhelFile
        val holder = ProblemsHolder(InspectionManager.getInstance(project), file, true)
        val visitor = PhelUnusedLetBindingInspection().buildVisitor(holder, true)
        file.accept(object : PsiRecursiveElementVisitor() {
            override fun visitElement(element: PsiElement) {
                element.accept(visitor)
                super.visitElement(element)
            }
        })
        return holder.results.map { it.descriptionTemplate }
    }
}
