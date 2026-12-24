package org.phellang.integration.completion

import org.phellang.integration.PhelIntegrationTestCase

class PhelCompletionSuppressionTest : PhelIntegrationTestCase() {

    private fun completionsAt(source: String): List<String> {
        myFixture.configureByText("a.phel", "(ns my\\app)\n$source")
        myFixture.completeBasic()

        return myFixture.lookupElementStrings ?: emptyList()
    }

    private fun assertSuppressed(source: String) {
        val before = "(ns my\\app)\n$source".replace("<caret>", "")

        val completions = completionsAt(source)

        assertTrue("expected no completions, got $completions", completions.isEmpty())
        assertEquals("nothing should have been inserted", before, myFixture.file.text)
    }

    private fun assertOffersCompletions(source: String) {
        val completions = completionsAt(source)

        assertTrue("expected completions at this position", completions.isNotEmpty())
    }

    fun testSuppressedWhileNamingADef() = assertSuppressed("(def <caret>)")

    fun testSuppressedWhileNamingAnyDefinitionForm() {
        for (form in listOf(
            "def", "def-", "defn", "defn-", "defmacro", "defmacro-",
            "defstruct", "definterface", "defexception", "defonce", "defenum",
            "declare", "defprotocol", "defrecord", "deftype", "defmulti", "ns",
        )) {
            assertSuppressed("($form <caret>)")
        }
    }

    fun testSuppressedWhileNamingADefinitionNestedInAFunction() =
        assertSuppressed("(defn outer [] (def <caret>))")

    /** The one `def` head whose second slot names an existing multimethod. */
    fun testOffersCompletionsOnADefmethodTarget() =
        assertOffersCompletions("(defmethod area <caret>)")

    fun testOffersCompletionsInTheBodyOfANonDeclaringSpecialForm() {
        for (form in listOf("do", "try", "throw", "recur", "quote", "catch", "finally")) {
            assertOffersCompletions("(defn f [] ($form <caret>))")
        }
    }

    fun testSuppressedInsideAnFnParameterVector() = assertSuppressed("(fn [<caret>] 1)")

    /** Their registry signatures require a `[` next. */
    fun testSuppressedWhereOnlyAVectorCanFollow() {
        for (form in listOf(
            "fn", "let", "loop", "if-let", "when-let", "if-some", "when-some",
            "for", "foreach", "binding", "dofor",
        )) {
            assertSuppressed("(defn f [] ($form <caret>))")
        }
    }

    /** In a `defn`, slot 2 also accepts a docstring or metadata. */
    fun testOffersCompletionsWhereADocstringOrMetadataMayFollowInstead() =
        assertOffersCompletions("(defn f <caret>)")

    fun testOffersCompletionsInABodyAfterTheVector() =
        assertOffersCompletions("(defn f [] (let [a 1] <caret>))")

    fun testSuppressedInsideADefnParameterVector() = assertSuppressed("(defn f [<caret>] 1)")

    fun testSuppressedInsideADeftraceParameterVector() = assertSuppressed("(deftrace f [<caret>] 1)")

    fun testOffersCompletionsInAVectorOfAFormWithoutParameters() = assertOffersCompletions("(println f [<caret>] 1)")

    fun testSuppressedOnTheNameHalfOfALetBinding() = assertSuppressed("(defn f [] (let [<caret> 1] 1))")

    fun testOffersCompletionsOnTheValueHalfOfALetBinding() =
        assertOffersCompletions("(defn f [] (let [x <caret>] x))")

    fun testOffersCompletionsOnTheValueHalfOfALoopBinding() =
        assertOffersCompletions("(defn f [] (loop [acc <caret>] acc))")

    fun testOffersCompletionsOnALaterValueInTheSameVector() =
        assertOffersCompletions("(defn f [] (let [a 1 b <caret>] b))")

    fun testSuppressedOnTheNameHalfOfALoopBinding() =
        assertSuppressed("(defn f [] (loop [<caret> 0] 1))")

    fun testSuppressedOnALaterNameInTheSameVector() =
        assertSuppressed("(defn f [] (let [a 1 <caret> 2] a))")

    fun testSuppressedOnTheNameHalfOfAnIfLetBinding() =
        assertSuppressed("(defn f [] (if-let [<caret> 1] 1 2))")

    fun testSuppressedOnTheNameHalfOfAnIfSomeBinding() =
        assertSuppressed("(defn f [] (if-some [<caret> 1] 1 2))")

    fun testOffersCompletionsOnTheValueHalfOfAWhenSomeBinding() =
        assertOffersCompletions("(defn f [] (when-some [v <caret>] v))")

    /** `#_` leaves the discarded form in the tree, so counting raw children flips the name/value parity. */
    fun testDiscardedEntryDoesNotFlipTheNameValueParity() {
        assertOffersCompletions("(defn f [] (let [#_gone keep <caret>] 1))")
        assertSuppressed("(defn f [] (let [#_gone <caret> 1] 1))")
    }

    fun testOffersCompletionsInACallPosition() = assertOffersCompletions("(defn f [] (<caret>))")

    fun testOffersCompletionsInsideABody() = assertOffersCompletions("(defn f [x] <caret>)")

    /** Only the first vector after the name declares parameters. */
    fun testOffersCompletionsInsideALiteralVectorInTheBody() =
        assertOffersCompletions("(defn f [x] [<caret>])")

    fun testSuppressedWhileNamingAHalfTypedDefinition() {
        assertSuppressed("(defn <caret>")
        assertSuppressed("(defn <caret> \"abc")
        assertSuppressed("(defn ] <caret>)")
    }

    /** `#_` leaves the old name in the tree, and the new one is still to be written. */
    fun testSuppressedOnTheNameAfterADiscardedOne() {
        assertSuppressed("(defn #_old <caret>)")
        assertOffersCompletions("(defn #_old fresh [x] <caret>)")
    }

    /** `args` in the template would be a new name, `~args` reads the one of the macro. */
    fun testOffersCompletionsForAnUnquotedNameInATemplate() {
        for (template in listOf(
            "`(def ~<caret> 1)", "`(defn f [~@<caret>] 1)", "`(do (defn f [~@<caret>] 1))",
            "`(let [~<caret> 1] 1)", "`(do (let [~<caret> 1] 1))", "`(do (fn ~<caret>))",
            "`(defn f [~(first <caret>)] 1)", "`(let [~(first <caret>) 1] 1)",
        )) {
            assertTrue(template, "args" in completionsAt("(defmacro m [args] $template)"))
        }
        assertSuppressed("(defmacro m [args] `(do (defn f [<caret>] 1)))")
        assertSuppressed("(defmacro m [args] `(do (defn ~'<caret> [] 1)))")
    }

    fun testOffersCompletionsInTheDefaultValueOfAParameter() {
        assertOffersMap("(defn f [{:keys [n] :or {n (ma<caret> inc [])}}] n)")
        assertOffersMap("(defn f [{:keys [n] :or {n ma<caret>}}] n)")
        assertSuppressed("(defn f [{<caret> :a}] 1)")
    }

    private fun assertSuppressedInNs(rest: String) {
        val source = "(ns app.main\n  $rest)"
        myFixture.configureByText("ns.phel", source)
        myFixture.completeBasic()

        assertEquals(source, emptyList<String>(), myFixture.lookupElementStrings.orEmpty())
        assertEquals("nothing should have been inserted", source.replace("<caret>", ""), myFixture.file.text)
    }

    fun testSuppressedWhereANamespaceOrAClassIsWritten() {
        for (clause in listOf(
            "(:require <caret>)", "(:require ph<caret>)", "(:require [ph<caret>])",
            "(:require phel.html :as h ph<caret>)",
            "(:require phel.html :as h :refer [html] ph<caret>)", "(:require [phel.html :as h] ph<caret>)",
            "(:use <caret>)", "(:use Da<caret>)", "(:use DateTime :as D Da<caret>)",
        )) {
            assertSuppressedInNs(clause)
        }
    }

    fun testSuppressedWhileNamingAnAlias() {
        for (clause in listOf(
            "(:require phel.string :as <caret>)", "(:require phel.string :as s<caret>)",
            "(:require [phel.string :as s<caret>])", "(:use DateTime :as D<caret>)",
        )) {
            assertSuppressedInNs(clause)
        }
    }

    fun testSuppressedInNsWhereNoNameCanFollow() {
        for (rest in listOf(
            "ma<caret>", "(:require phel.string :refer ma<caret>)", "(:refer-clojure :exclude ma<caret>)",
            "(:refer-clojure ma<caret>)", "(:require-file ma<caret>)",
            "(:use DateTime :refer [ma<caret>])", "(:require phel.string :exclude [ma<caret>])",
        )) {
            assertSuppressedInNs(rest)
        }
    }

    /** All that follows is inside the `ns` form then. */
    fun testOffersFunctionsBelowAnNsFormWithoutItsClosingBracket() {
        val ns = "(ns app.main\n  (:require phel.string)\n\n"

        assertOffersMap("$ns(defn f [] (ma<caret>))\n")
        assertOffersMap("$ns(def numbers ma<caret>)\n")
        assertOffersMap("$ns(:name ma<caret>)\n")
    }

    fun testOffersFunctionsBelowAClauseWithoutItsClosingBracket() {
        val ns = "(ns app.main\n  (:require phel.string\n\n"

        assertOffersMap("$ns(defn f [] (ma<caret>))\n")
        assertOffersMap("$ns(def numbers ma<caret>)\n")
        assertOffersMap("$ns(map ma<caret>)\n")
    }

    fun testOffersFunctionsInTheUnquotedCodeOfAnNsTemplate() {
        assertOffersMap("(defmacro m [n names] `(ns ~n (:require ~@(ma<caret> symbol names))))")
        assertOffersMap("(defmacro m [n names] `(ns ~n (:require ~(first (filter ma<caret> names)))))")
    }

    private fun assertOffersMap(source: String) {
        myFixture.configureByText("ns.phel", source)
        myFixture.completeBasic()

        assertTrue(source, "map" in myFixture.lookupElementStrings.orEmpty())
    }

    fun testOffersTheCoreNamesThatReferClojureChoosesFrom() {
        for (option in listOf(":exclude", ":only")) {
            assertOffersMap("(ns app.main\n  (:refer-clojure $option [filter ma<caret>]))")
        }
    }
}
