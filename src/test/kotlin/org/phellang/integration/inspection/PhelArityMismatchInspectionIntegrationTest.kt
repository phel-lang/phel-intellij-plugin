package org.phellang.integration.inspection

import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.inspection.PhelArityMismatchInspection
import org.phellang.language.psi.files.PhelFile

class PhelArityMismatchInspectionIntegrationTest : PhelIntegrationTestCase() {

    fun testVariadicAcceptsExtraArgs() {
        val warnings = inspect("(ns app\\m)\n(defn h [a & rest] a)\n(h 1 2 3)\n")
        assertTrue("variadic call should not be flagged: $warnings", warnings.isEmpty())
    }

    fun testThreadingMacroArgIsNotFlagged() {
        val warnings = inspect("(ns app\\m)\n(defn g [a b] a)\n(-> 1 (g 2))\n")
        assertTrue("threaded call should not be flagged: $warnings", warnings.isEmpty())
    }

    fun testCallsOfTheStandardLibraryAreNotFlagged() {
        for (call in listOf(
            "(map inc xs)", "(filter even? xs)", "(reduce + 0 xs)", "(println \"hi\" xs)", "(str \"a\" \"b\" \"c\")",
            "(get m :k)", "(assoc m :k 1)", "(count xs)", "(apply + xs)", "(apply + 1 2 xs)", "(apply + 1 2 3 4 xs)",
            "(update m :k inc)", "(update m :k + 1 2)", "(conj)", "(conj xs)", "(conj xs 3)", "(conj xs 3 4 5)",
            "(merge)", "(merge m)", "(merge m m m)",
        )) {
            assertEquals(call, emptyList<String>(), inspect("(ns app.m)\n(defn run [xs m] $call)\n"))
        }
    }

    fun testLocallyShadowedNameIsNotFlagged() {
        val warnings = inspect("(ns app\\m)\n(defn f []\n  (let [inc (fn [a b] a)]\n    (inc 1 2)))\n")
        assertTrue("locally shadowed name should not be flagged: $warnings", warnings.isEmpty())
    }

    fun testQualifiedUserlandCallPrefersOwnNamespaceOverStdlib() {
        val warnings = inspect("(ns app\\m)\n(defn count [a b c] a)\n(m/count 1 2 3)\n")
        assertTrue("qualified userland call should resolve to its own namespace: $warnings", warnings.isEmpty())
    }

    fun testQualifiedUserlandCallWithWrongArityIsFlagged() {
        val warnings = inspect("(ns app\\m)\n(defn ff [a b] a)\n(m/ff 1)\n")
        assertTrue("wrong-arity qualified userland call should be flagged: $warnings", warnings.any { it.contains("'m/ff'") })
    }

    fun testTheDivisionFunctionOfANamespaceIsCounted() {
        val warnings = inspect("(ns app.m)\n(defn / [a b] a)\n(m// 1)\n(m// 1 2)\n")
        assertEquals(warnings.toString(), 1, warnings.count { it.contains("'m//'") })
    }

    fun testVariadicStdlibUpdateBelowMinArityIsFlagged() {
        val warnings = inspect("(ns app\\m)\n(update {:count 5} :count)\n")
        assertTrue("update with too few args should be flagged: $warnings", warnings.any { it.contains("'update'") })
    }

    /** `some` takes two arguments. */
    fun testADiscardedArgumentIsNotCounted() {
        for (call in listOf("(some #_skip pred coll)", "(some pred coll #_extra)", "(some pred coll #_#_ x y)")) {
            assertEquals(call, emptyList<String>(), inspect("(ns app.m)\n$call\n"))
        }
    }

    fun testDiscardTurningValidCallInvalidIsFlagged() {
        val warnings = inspect("(ns app\\m)\n(some pred #_coll)\n")
        assertTrue("discard dropping a required arg should be flagged: $warnings", warnings.any { it.contains("'some'") })
    }

    fun testRemovedShortFnCountsAsTheOneArgumentItWasWrittenAs() {
        val warnings = inspect("(ns app\\m)\n(some |(> % 10) coll)\n")
        assertTrue("the short fn is one argument: $warnings", warnings.isEmpty())
    }

    fun testHashFnArgIsNotMiscounted() {
        val warnings = inspect("(ns app\\m)\n(some #(when (> % 10) %) [5 15 8])\n")
        assertTrue("#(...) short-fn arg should count as one form: $warnings", warnings.isEmpty())
    }

    fun testGenuineExtraArgIsStillFlagged() {
        val warnings = inspect("(ns app\\m)\n(some pred coll extra)\n")
        assertTrue("genuine 3-arg call to 2-arg fn should be flagged: $warnings", warnings.any { it.contains("'some'") })
    }

    /** The forms behind the mistake may belong to the list around. */
    fun testACallWithABracketMistakeIsNotCounted() {
        for (call in listOf(
            "(inc 1 ] 2)", "(let [a (inc 1] b 2] (str a b))", "(inc 1\n(str 2)", "(assoc {:a 1)} :b 2)", "(inc '] 2)", "(inc #_[a 1)",
        )) {
            assertEquals(call, emptyList<String>(), inspect("(ns app\\m)\n$call\n"))
        }
    }

    fun testACallWithAReaderConditionalIsNotCounted() {
        for (call in listOf("(f #?@(:phel [1 2]))", "(f 1 2 #?(:clj 3))")) {
            assertEquals(call, emptyList<String>(), inspect("(ns app\\m)\n(defn f [a b] a)\n$call\n"))
        }
    }

    fun testUserlandFnWithVectorHeadedBodyKeepsItsArity() {
        val warnings = inspect("(ns app\\m)\n(defn idx [i] ([10 20 30] i))\n(idx 1)\n")
        assertTrue("single-arity fn with vector-headed body should not be flagged: $warnings", warnings.isEmpty())
    }

    fun testAPatternOverTwoLinesKeepsTheArity() {
        val warnings = inspect("(ns app\\m)\n(defn f [{:keys [a\n b]} c] a)\n(f {})\n")

        assertEquals(listOf("Wrong number of args (1) passed to 'f'. Expected: 2."), warnings)
    }

    fun testAPatternOverTwoLinesKeepsEveryArity() {
        val warnings = inspect("(ns app\\m)\n(defn f ([{:keys [a\n b]}] a) ([x y] x))\n(f {})\n")

        assertEmpty(warnings)
    }

    fun testABracketInAStringDefaultDoesNotJoinParameters() {
        val warnings = inspect("(ns app\\m)\n(defn f [{:keys [a] :or {a \"(\"}} b] b)\n(f {} 2)\n")

        assertEmpty(warnings)
    }

    fun testADeftraceFunctionOfAnotherNamespaceTakesItsParameters() {
        val lib = "(ns tracing.lib\n  (:require phel.trace :refer [deftrace]))\n(deftrace traced [x] x)\n"
        myFixture.addFileToProject("src/tracing/lib.phel", lib)

        val warnings = inspect("(ns app.main\n  (:require tracing.lib :as lib))\n(lib/traced 1)\n(lib/traced 1 2)\n")

        assertEquals(listOf("Wrong number of args (2) passed to 'lib/traced'. Expected: 1."), warnings)
    }

    fun testAnUnfinishedDefinitionOfAnotherNamespaceIsNotChecked() {
        myFixture.addFileToProject("src/draft/lib.phel", "(ns draft.lib)\n(defn later)\n")

        val warnings = inspect("(ns app.main\n  (:require draft.lib :as lib))\n(lib/later 1)\n")

        assertEmpty(warnings)
    }

    private fun inspect(text: String): List<String> {
        val file = myFixture.configureByText("a.phel", text) as PhelFile
        return problemsIn(file, PhelArityMismatchInspection::class.java).map { it.descriptionTemplate }
    }
}
