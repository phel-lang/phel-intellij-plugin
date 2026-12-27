package org.phellang.integration.inspection

import com.intellij.lang.annotation.HighlightSeverity
import org.phellang.inspection.PhelUnresolvedSymbolInspection
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.files.PhelFile

class PhelUnresolvedSymbolInspectionTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun inspect(source: String): List<String> {
        val file = myFixture.configureByText("i${fileIndex++}.phel", "(ns my\\app)\n$source") as PhelFile

        return problemsIn(file, PhelUnresolvedSymbolInspection::class.java).map { it.descriptionTemplate }
    }

    private fun assertSilent(source: String) {
        val problems = inspect(source)

        assertTrue("expected no report for:\n$source\ngot $problems", problems.isEmpty())
    }

    fun testTheAskedAboutCaseIsReported() {
        val problems = inspect("(defn my-function [a b]\n  (+ a b inexistent-param))")

        assertEquals(listOf("Cannot resolve symbol 'inexistent-param'"), problems)
    }

    fun testAnotherFunctionsParameterIsReported() {
        val problems = inspect("(defn f [stray] stray)\n(defn g [] stray)")

        assertEquals(listOf("Cannot resolve symbol 'stray'"), problems)
    }

    fun testAnUnknownNameInACatchIsReported() {
        val problems = inspect("(defn f [] (try 1 (catch \\Exception e (println nope))))")

        assertEquals(listOf("Cannot resolve symbol 'nope'"), problems)
    }

    fun testAnUnknownNameInAMethodIsReported() {
        val types = mapOf(
            "defprotocol" to listOf("defrecord Box [size]", "deftype Box [size]"),
            "definterface" to listOf("defstruct box [size]", "defstruct* box [size]", "defenum Box :small", "reify"),
        )

        for ((kind, implementations) in types) for (type in implementations) {
            val source = "($kind Shape (area [this]))\n($type Shape (area [this] (nope this)))"

            assertEquals(source, listOf("Cannot resolve symbol 'nope'"), inspect(source))
        }
    }

    fun testTheNameOfAnAnonymousFunctionIsReportedOutsideOfIt() {
        val problems = inspect("(fn helper [x] (helper x))\n(helper 1)")

        assertEquals(listOf("Cannot resolve symbol 'helper'"), problems)
    }

    fun testNamesBoundByTheCallOfAShortFunctionAreSilent() {
        assertSilent("(defn f [] #(as-> % stray (inc stray)))")
        assertSilent("(defn f [] #(letfn [(twice-it [stray] (* 2 stray))] (twice-it %)))")
    }

    fun testParametersAndBindingsAreSilent() {
        assertSilent("(defn f [a b] (+ a b))")
        assertSilent("(defn f [] (let [x 1 y 2] (+ x y)))")
        assertSilent("(defn f [] (loop [acc 0] (recur acc)))")
        assertSilent("(defn f [] (foreach [v [1 2]] v))")
        assertSilent("(defn f [] (if-some [v 1] v 2))")
        assertSilent("(defn f [] (#_when let [x 1] x))")
    }

    fun testSpecialFormsAndDefinitionNamesAreSilent() {
        assertSilent("(defn f [] (if true 1 2))")
        assertSilent("(defn f [] (do (when true 1)))")
        assertSilent("(def answer 42)\n(defn f [] answer)")
        assertSilent("(declare later)\n(defn f [] (later))\n(defn later [] 1)")
    }

    /** Phel: "deftest is in phel.test: add (:require phel.test :refer [deftest])". */
    fun testAMacroOutsideOfCoreHasToBeReferred() {
        val calls = mapOf(
            "deftest" to "(deftest adds 1)",
            "is" to "(is true)",
            "are" to "(are [x] (= x 1) 1)",
            "testing" to "(testing \"adding\" 1)",
            "deftrace" to "(deftrace f [x] x)",
            "defbench" to "(defbench adding 1)",
            "defspec" to "(defspec adds 1)",
            "import" to "(import 'DateTime)",
        )

        for ((name, call) in calls) assertEquals(call, listOf("Cannot resolve symbol '$name'"), inspect(call))
        // The REPL knows it.
        assertSilent("(require 'phel.string)")
    }

    /** Phel: "thrown? is in phel.test: add (:require phel.test :refer [thrown?])". */
    fun testAnAssertionIsKnownOnlyDirectlyInAnIs() {
        for (call in listOf(
            "(println (thrown? Exception 1))", "(phel.test/is (= 1 (thrown? Exception 1)))", "(phel.test/is thrown?)",
            "(phel.test/is true (thrown? Exception 1))", "(phel.test/are [x] (= x 1) (thrown? Exception 1))",
        )) {
            assertEquals(call, listOf("Cannot resolve symbol 'thrown?'"), inspect(call))
        }
        assertEquals(listOf("Cannot resolve symbol 'throwm?'"), inspect("(phel.test/is (throwm? Exception 1))"))
    }

    /** The compiler runs the metadata of a name that it defines. */
    fun testAListInTheTagOfADefinitionIsACall() {
        for (source in listOf("(def ^{:tag (int nope)} x 1)", "(def ^{:tag [int nope]} x 1)", "(defn ^{:tag (int nope)} f [] 1)")) {
            assertEquals(source, listOf("Cannot resolve symbol 'nope'"), inspect(source))
        }
    }

    fun testForwardAndBackwardFileReferencesAreSilent() {
        assertSilent("(defn f [] (helper))\n(defn helper [] 1)")
        assertSilent("(defn helper [] 1)\n(defn f [] (helper))")
    }

    fun testAFunctionWithTheNameOfAMacroIsNoMacro() {
        val problems = inspect("(defmacro join [& body] `(let [it 1] ~@body))\n(phel.string/join it [1])")

        assertEquals(listOf("Cannot resolve symbol 'it'"), problems)
    }

    /** A macro's expansion can bind names that appear nowhere in the source. */
    fun testAnythingInsideAProjectMacroCallIsSilent() {
        assertSilent("(defmacro with-it [& body] `(let [it 1] ~@body))\n(defn f [] (with-it (+ it 1)))")
        assertSilent("(defmacro with-it [& body] `(let [it 1] ~@body))\n(defn f [] #(with-it (+ it %)))")

        myFixture.addFileToProject("src/xns_macros/util.phel", "(ns xnsmacros.util)\n(defmacro with-that [& body] `(let [that 1] ~@body))\n")
        assertSilent("(defn f [] (with-that (+ that 1)))")
        assertSilent("(defn f [] (xnsmacros.util/with-that (+ that 1)))")
    }

    fun testRestMarkerAndShortFunctionParametersAreSilent() {
        assertSilent("(defn f [& rest] rest)")
        assertSilent("(defn f [] (map #(+ $ 1) [1 2]))")
    }

    // Shapes taken from phel-lang/src/phel: none of these symbols is a Phel name being read.

    fun testPhpInteropCallsAreSilent() {
        assertSilent("(defn f [p] (php/-> p (getName)))")
        assertSilent("(defn f [] (php/:: SomeClass (create 1)))")
        assertSilent("(defn f [p] (php/-> p (getNamespace) (decodeNs)))")
    }

    /** The arguments of a short function are `%`, `%1`, `%2`. */
    fun testShortFunctionAnaphorsAreSilent() {
        assertSilent("(defn f [] (map #(+ % 1) [1 2]))")
        assertSilent("(defn f [] (reduce #(union (difference %1 %2) %2) [] []))")
    }

    /** `foreach` binds three slots, `for` and `dofor` take verbs, and any of them may destructure. */
    fun testBindingFormsWithNonPairShapesAreSilent() {
        assertSilent("(defn f [m] (foreach [k v m] (println k v)))")
        assertSilent("(defn f [m] (for [[k v] :pairs m] (println k v)))")
        assertSilent("(defn f [xs] (doseq [x xs] (println x)))")
        assertSilent("(defn f [xs] (dofor [x :in xs] (println x)))")
    }

    fun testAnUnknownNamespaceIsReportedOnce() {
        myFixture.enableInspections(PhelUnresolvedSymbolInspection::class.java)
        myFixture.configureByText("qualified.phel", "(ns my.app)\n(defn f [] (nope/missing 1))\n")

        assertEquals(listOf("Namespace 'nope' does not exist"), myFixture.doHighlighting(HighlightSeverity.WARNING).map { it.description })
    }

    /** `PHEL001` in the compiler too: another namespace's private definition, and a bare name not referred. */
    fun testAnotherNamespacesPrivateDefinitionIsReported() {
        myFixture.addFileToProject("src/xns_private/util.phel", "(ns xnsprivate.util)\n(defn- xns-secret [] 1)\n")

        assertEquals(listOf("Cannot resolve symbol 'xns-secret'"), inspect("(defn f [] (xns-secret))"))
    }

    /** Lenient on purpose: any indexed public definition of the name keeps it silent. */
    fun testAnotherNamespacesPublicDefinitionStaysSilent() {
        myFixture.addFileToProject(
            "src/xns_public/util.phel", "(ns xnspublic.util)\n(defn xns-shared [] 1)\n"
        )

        assertSilent("(defn f [] (xns-shared))")
    }
}
