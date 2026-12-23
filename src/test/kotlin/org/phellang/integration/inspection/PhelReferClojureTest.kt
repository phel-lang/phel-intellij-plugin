package org.phellang.integration.inspection

import org.phellang.inspection.PhelArityMismatchInspection
import org.phellang.inspection.PhelUnresolvedSymbolInspection
import org.phellang.integration.PhelIntegrationTestCase

/** `(:refer-clojure ...)` takes names of `phel.core` out of the namespace, as Phel 1.0.0 answers for each source. */
class PhelReferClojureTest : PhelIntegrationTestCase() {

    private fun problemsIn(clause: String, body: String): List<String> {
        myFixture.enableInspections(PhelUnresolvedSymbolInspection(), PhelArityMismatchInspection())
        myFixture.configureByText("core.phel", "(ns app.main\n  $clause)\n$body\n")

        return myFixture.doHighlighting().mapNotNull { it.description }
    }

    fun testAnExcludedNameIsNotInScope() {
        assertEquals(listOf("Cannot resolve symbol 'map'"), problemsIn("(:refer-clojure :exclude [map])", "(println (map inc [1]))"))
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
