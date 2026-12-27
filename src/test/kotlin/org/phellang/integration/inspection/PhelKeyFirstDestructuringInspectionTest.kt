package org.phellang.integration.inspection

import com.intellij.lang.annotation.HighlightSeverity
import org.phellang.inspection.deprecated.PhelKeyFirstDestructuringInspection
import org.phellang.integration.PhelIntegrationTestCase

class PhelKeyFirstDestructuringInspectionTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun inspect(source: String): List<String> {
        val file = myFixture.configureByText("k${fileIndex++}.phel", "(ns app\\m)\n$source")
        return problemsIn(file, PhelKeyFirstDestructuringInspection::class.java).map { it.descriptionTemplate }
    }

    fun testKeywordKeyFirstPairInLetIsFlagged() {
        val warnings = inspect("(defn f [m] (let [{:name n} m] n))")
        assertEquals(1, warnings.size)
        assertTrue("should name the pair: $warnings", warnings[0].contains("{:name n}"))
        assertTrue("should say deprecated since 0.51: $warnings", warnings[0].contains("deprecated since Phel 0.51"))
        assertTrue("should name the flipped spelling: $warnings", warnings[0].contains("{n :name}"))
    }

    fun testIndexAndStringKeysAreFlaggedToo() {
        assertEquals(1, inspect("(defn f [v] (let [{0 first-one} v] first-one))").size)
        assertEquals(1, inspect("(defn f [m] (let [{\"name\" n} m] n))").size)
    }

    fun testKeyFirstPairInParametersIsFlagged() {
        assertEquals(1, inspect("(defn f [{:id id}] id)").size)
        assertEquals(1, inspect("(fn [{:id id}] id)").size)
    }

    fun testKeyFirstPairInAMultiArityFunctionIsFlagged() {
        assertEquals(1, inspect("(defn f ([x] x) ([x {:id id}] id))").size)
    }

    fun testNestedKeyFirstPairIsFlagged() {
        val warnings = inspect("(defn f [m] (let [{{:city c} :address} m] c))")
        assertEquals(1, warnings.size)
        assertTrue(warnings[0].contains("{:city c}"))
    }

    fun testEveryKeyFirstPairIsReported() {
        assertEquals(2, inspect("(defn f [m] (let [{:a a :b b} m] (+ a b)))").size)
    }

    fun testBindingFirstPairsAreSilent() {
        assertTrue(inspect("(defn f [m] (let [{n :name a :age} m] (str n a)))").isEmpty())
        assertTrue(inspect("(defn f [{id :id}] id)").isEmpty())
        assertTrue(inspect("(defn f [m] (let [{{:keys [c]} :inner} m] c))").isEmpty())
        assertTrue(inspect("(defn f [m] (let [{[a b] :pair} m] (+ a b)))").isEmpty())
    }

    fun testOrDefaultsAreSilent() {
        assertTrue(inspect("(defn f [m] (let [{:keys [a] :or {a 1}} m] a))").isEmpty())
    }

    fun testOrdinaryMapLiteralsAreSilent() {
        assertTrue(inspect("(defn f [n] (let [m {:name n}] m))").isEmpty())
        assertTrue(inspect("(defn f [n] (g {:name n}))").isEmpty())
        assertTrue(inspect("(def cfg {:debug true})").isEmpty())
        assertTrue(inspect("(defn f {:private true} [x] x)").isEmpty())
    }

    fun testIteratedMapLiteralsInLoopHeadsAreSilent() {
        assertTrue(inspect("(defn f [x y] (for [[k v] :pairs {:a x :b y}] k))").isEmpty())
        assertTrue(inspect("(defn f [x] (dofor [[k v] :pairs {:a x}] k))").isEmpty())
        assertTrue(inspect("(defn f [x] (foreach [k v {:a x}] (println k v)))").isEmpty())
    }

    fun testAnInnerFnInTheBodyIsNotReportedTwice() {
        assertEquals(1, inspect("(defn f [m] ((fn [{:id id}] id) m))").size)
    }

    fun testAnAmbiguousPairIsReportedWithoutAQuickFix() {
        myFixture.enableInspections(PhelKeyFirstDestructuringInspection::class.java)
        myFixture.configureByText("ambiguous.phel", "(ns app.m)\n(defn f [m k] (let [{k v} m] v))")

        val warning = myFixture.doHighlighting(HighlightSeverity.WEAK_WARNING).single().description
        assertTrue(warning, warning.startsWith("Ambiguous"))
        assertEmpty(quickFixes())
    }
}
