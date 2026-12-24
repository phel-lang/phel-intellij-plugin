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

    fun testAnOptionOfReferClojureIsOfferedOnce() {
        assertEquals(setOf(":only"), keywordsOfferedIn("(ns app.main\n  (:refer-clojure :exclude [map] :<caret>))"))
    }

    fun testTheOptionsOfRequire() {
        assertEquals(setOf(":as", ":refer"), keywordsOfferedIn("(ns app.main\n  (:require phel.string :<caret>))"))
    }

    fun testAnOptionAlreadyGivenIsNotOfferedAgain() {
        assertEquals(setOf(":refer"), keywordsOfferedIn("(ns app.main\n  (:require phel.string :as s :<caret>))"))
    }

    fun testAnOptionGivenInAVectorIsNotOfferedAgain() {
        assertEquals(setOf(":refer"), keywordsOfferedIn("(ns app.main\n  (:require [phel.string :as s :<caret>]))"))
    }

    fun testTheNextNamespaceOfAClauseTakesItsOwnOptions() {
        assertEquals(setOf(":as"), keywordsOfferedIn("(ns app.main\n  (:use DateTime :as D DateTimeZone :<caret>))"))
    }

    fun testADiscardedClauseHeadIsNotTheHead() {
        assertEquals(setOf(":as", ":refer"), keywordsOfferedIn("(ns app.main\n  (#_:use :require phel.string :<caret>))"))
    }

    /** Phel answers `First argument in :require must be a symbol or vector`. */
    fun testNoOptionWithoutANamespaceInFrontOfIt() {
        for (clause in listOf("(:require :<caret>)", "(:require [:<caret>])", "(:require [phel.string :as s] :<caret>)")) {
            assertEquals(clause, emptySet<String>(), keywordsOfferedIn("(ns app.main\n  $clause)"))
        }
    }

    /** `(:use [DateTime :as D])` is no way to write it. */
    fun testAUseTakesNoVector() {
        assertEquals(emptySet<String>(), keywordsOfferedIn("(ns app.main\n  (:use [DateTime :<caret>]))"))
    }

    /** `:refer` is none: Phel answers `Expected :as`. */
    fun testTheOptionOfUse() {
        assertEquals(setOf(":as"), keywordsOfferedIn("(ns app.main\n  (:use DateTime :<caret>))"))
    }
}
