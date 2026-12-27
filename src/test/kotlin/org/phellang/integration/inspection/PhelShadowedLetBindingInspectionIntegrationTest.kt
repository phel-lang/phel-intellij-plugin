package org.phellang.integration.inspection

import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.inspection.PhelShadowedLetBindingInspection
import org.phellang.language.psi.files.PhelFile

class PhelShadowedLetBindingInspectionIntegrationTest : PhelIntegrationTestCase() {

    fun testInnerLetShadowsOuterLet() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let [x 1]\n    (let [x 2]\n      x)))\n")
        assertEquals(listOf("Binding 'x' shadows an outer binding."), warnings)
    }

    fun testLetShadowsFunctionParameter() {
        val warnings = inspect("(ns app\\m)\n(defn f [x]\n  (let [x 2]\n    x))\n")
        assertEquals(listOf("Binding 'x' shadows an outer binding."), warnings)
    }

    fun testNoShadowingWhenNamesDiffer() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let [x 1]\n    (let [y 2]\n      y)))\n")
        assertTrue("distinct names should not be flagged: $warnings", warnings.isEmpty())
    }

    fun testDiscardInBindingVectorStillDetectsShadow() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let [x 1]\n    (let [#_gap x 2]\n      x)))\n")
        assertEquals(listOf("Binding 'x' shadows an outer binding."), warnings)
    }

    fun testDiscardBeforeOuterBindingVectorStillShadows() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let #_junk [x 1]\n    (let [x 2]\n      x)))\n")
        assertEquals(listOf("Binding 'x' shadows an outer binding."), warnings)
    }

    fun testLetShadowsAParameterOfALaterArity() {
        val warnings = inspect("(ns app.m)\n(defn f\n  ([x] x)\n  ([y z] (let [z 2] (+ y z))))\n")
        assertEquals(listOf("Binding 'z' shadows an outer binding."), warnings)
    }

    fun testLetDoesNotShadowAParameterOfAnotherArity() {
        assertEmpty(inspect("(ns app.m)\n(defn f\n  ([x] x)\n  ([y z] (let [x 2] (+ x y z))))\n"))
    }

    /** The value of a binding and the `else` of an `if-let` do not know the name. */
    fun testABindingWhereTheOuterOneIsNotKnown() {
        for (form in listOf(
            "(let [x (let [x 1] (inc x))] x)", "(let [a (let [b 1] b) b 2] (+ a b))", "(if-let [x 1] x (let [x 2] x))",
            "(let [x 1 x (inc x)] x)", "'(let [x 1] (let [x 2] x))",
        )) {
            assertEmpty(form, inspect("(ns app.m)\n(defn f [] $form)\n"))
        }
    }

    fun testABindingInTheTemplateOfAMacro() {
        assertEmpty(inspect("(ns app.m)\n(defmacro m [x] `(let [x ~x] x))\n"))
        assertSize(1, inspect("(ns app.m)\n(defmacro m [y] `(let [x 1] (let [x ~y] x)))\n"))
        assertSize(1, inspect("(ns app.m)\n(defmacro m [x] `(inc ~(let [x 1] x)))\n"))
    }

    fun testLetShadowsAParameterOfAMethod() {
        assertSize(1, inspect("(ns app.m)\n(defrecord R [a] Countable (count [this] (let [this 1] this)))\n"))
        assertSize(1, inspect("(ns app.m)\n(defn f [] (letfn [(g [x] (let [x 1] x))] (g 2)))\n"))
    }

    fun testABindingInTheValueOfAnother() {
        assertSize(2, inspect("(ns app.m)\n(defn f [] (let [x 1] (let [y (let [x 3] x) x 2] (+ x y))))\n"))
    }

    private fun inspect(text: String): List<String> {
        val file = myFixture.configureByText("a.phel", text) as PhelFile
        return problemsIn(file, PhelShadowedLetBindingInspection::class.java).map { it.descriptionTemplate }
    }
}
