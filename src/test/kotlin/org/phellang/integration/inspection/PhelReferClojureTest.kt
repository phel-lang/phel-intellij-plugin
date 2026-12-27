package org.phellang.integration.inspection

import org.phellang.inspection.PhelArityMismatchInspection
import org.phellang.inspection.PhelUnresolvedSymbolInspection
import org.phellang.integration.PhelIntegrationTestCase

class PhelReferClojureTest : PhelIntegrationTestCase() {

    private fun problemsIn(clause: String, body: String): List<String> {
        myFixture.enableInspections(PhelUnresolvedSymbolInspection::class.java, PhelArityMismatchInspection::class.java)
        myFixture.configureByText("core.phel", "(ns app.main\n  $clause)\n$body\n")

        return myFixture.doHighlighting().mapNotNull { it.description }
    }

    fun testAnExcludedNameIsNotInScope() {
        assertEquals(listOf("Cannot resolve symbol 'map'"), problemsIn("(:refer-clojure :exclude [map])", "(println (map inc [1]))"))
    }

    /** Go to Declaration still finds the function in `vendor/`. */
    fun testAnExcludedNameIsNotInScopeWithTheSourcesOfPhelInVendor() {
        withExcludedPhelFile("core.phel", "(ns phel.core)\n(defn map [f & xs] xs)\n") {
            assertEquals(listOf("Cannot resolve symbol 'map'"), problemsIn("(:refer-clojure :exclude [map])", "(println (map inc [1]))"))
        }
    }

    fun testOnlyTheListedNamesAreInScope() {
        assertEquals(listOf("Cannot resolve symbol 'inc'"), problemsIn("(:refer-clojure :only [println])", "(println (inc 1))"))
    }

    fun testAnExcludedNameCanBeDefinedAnew() {
        assertEmpty(problemsIn("(:refer-clojure :exclude [map])", "(defn map [x] x)\n(println (map 1))"))
        assertEmpty(problemsIn("(:refer-clojure :exclude [map])", "(defn- map [x] x)\n(println (map 1))"))
    }

    fun testAQualifiedNameAndASpecialFormStay() {
        assertEmpty(problemsIn("(:refer-clojure :only [println])", "(println (phel.core/inc 1) (let [x 1] (if x 2 3)))"))
    }

    fun testWithoutOptionsEveryNameIsInScope() {
        assertEmpty(problemsIn("(:refer-clojure)", "(println (map inc [1]))"))
    }
}
