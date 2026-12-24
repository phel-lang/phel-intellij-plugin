package org.phellang.integration.inspection

import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.inspection.PhelShadowedLetBindingInspection
import org.phellang.language.psi.files.PhelFile

/**
 * Fixture-level checks for the shadowed-let-binding inspection. Guards against the
 * inspection silently doing nothing — simple symbols parse as PhelAccess, so the head
 * and binding casts have to unwrap them for the inspection to fire at all.
 */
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

    /** A `#_` before the real binding must not shift the pairing that finds the shadow. */
    fun testDiscardInBindingVectorStillDetectsShadow() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let [x 1]\n    (let [#_gap x 2]\n      x)))\n")
        assertEquals(listOf("Binding 'x' shadows an outer binding."), warnings)
    }

    /** The outer scope is still recognized as a binding form when a `#_` precedes its vector. */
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

    private fun inspect(text: String): List<String> {
        val file = myFixture.configureByText("a.phel", text) as PhelFile
        return problemsIn(file, PhelShadowedLetBindingInspection()).map { it.descriptionTemplate }
    }
}
