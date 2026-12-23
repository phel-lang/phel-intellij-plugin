package org.phellang.integration.completion

import org.phellang.integration.PhelIntegrationTestCase

/** The clauses of `ns`, and the options of each, that Phel 1.0 accepts. */
class PhelNsKeywordCompletionTest : PhelIntegrationTestCase() {

    private fun keywordsOfferedIn(ns: String): Set<String> {
        myFixture.configureByText("clauses.phel", ns)

        return myFixture.completeBasic().orEmpty().map { it.lookupString }.filterTo(sortedSetOf()) { it.startsWith(":") }
    }

    fun testTheClauses() {
        assertEquals(setOf(":refer-clojure", ":require", ":require-file", ":use"), keywordsOfferedIn("(ns app.main\n  (:<caret>))"))
    }

    fun testTheOptionsOfReferClojure() {
        assertEquals(setOf(":exclude", ":only"), keywordsOfferedIn("(ns app.main\n  (:refer-clojure :<caret>))"))
    }

    fun testTheOptionsOfRequire() {
        assertEquals(setOf(":as", ":refer"), keywordsOfferedIn("(ns app.main\n  (:require phel.string :<caret>))"))
    }

    /** `:refer` is none: Phel answers `Expected :as`. */
    fun testTheOptionOfUse() {
        assertEquals(setOf(":as"), keywordsOfferedIn("(ns app.main\n  (:use DateTime :<caret>))"))
    }
}
