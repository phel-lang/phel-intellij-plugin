package org.phellang.integration.inspection

import org.phellang.inspection.PhelUnresolvedSymbolInspection
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.files.PhelFile

class PhelUnresolvedSymbolInspectionTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun inspect(source: String): List<String> {
        val file = myFixture.configureByText("i${fileIndex++}.phel", "(ns my\\app)\n$source") as PhelFile

        return problemsIn(file, PhelUnresolvedSymbolInspection()).map { it.descriptionTemplate }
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

    fun testStandardLibraryIsSilent() {
        assertSilent("(defn f [] (map inc [1 2 3]))")
        assertSilent("(defn f [] (str/join \",\" [1 2]))")
        assertSilent("(defn f [] (println (count [1 2])))")
    }

    fun testSpecialFormsAndDefinitionNamesAreSilent() {
        assertSilent("(defn f [] (if true 1 2))")
        assertSilent("(defn f [] (do (when true 1)))")
        assertSilent("(def answer 42)\n(defn f [] answer)")
        assertSilent("(declare later)\n(defn f [] (later))\n(defn later [] 1)")
    }

    fun testForwardAndBackwardFileReferencesAreSilent() {
        assertSilent("(defn f [] (helper))\n(defn helper [] 1)")
        assertSilent("(defn helper [] 1)\n(defn f [] (helper))")
    }

    fun testQuotedDataIsSilent() {
        assertSilent("(defn f [] 'not-a-reference)")
        assertSilent("(defn f [] `(some-template thing))")
    }

    /** A macro's expansion can bind names that appear nowhere in the source. */
    fun testAnythingInsideAProjectMacroCallIsSilent() {
        assertSilent("(defmacro with-it [& body] `(let [it 1] ~@body))\n(defn f [] (with-it (+ it 1)))")
        assertSilent("(defmacro with-it [& body] `(let [it 1] ~@body))\n(defn f [] #(with-it (+ it %)))")
    }

    fun testPhpInteropIsSilent() {
        assertSilent("(defn f [] (php/strlen \"s\"))")
        assertSilent("(defn f [o] (.method o))")
        assertSilent("(defn f [o] (.-field o))")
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

    fun testTheNsFormIsSilent() {
        assertSilent("(ns other\\app (:require phel\\str :refer [split join]))")
    }

    fun testTypeDeclarationsAreSilent() {
        assertSilent("(defstruct point [x y])")
        assertSilent("(defstruct router [routes]\n  Router\n  (match-by-path [this path] (get routes path)))")
        assertSilent("(definterface Shape (area [this]))")
    }

    fun testCatchBindingsAreSilent() {
        assertSilent("(defn g [] 1)\n(defn f [] (try (g) (catch \\Exception e (println e))))")
    }

    /**
     * The compiler injects `&form` and `&env` into every macro body. Asserted by name: the call around them uses
     * a helper of a sibling file, which this fixture reports.
     */
    fun testMacroImplicitParametersAreNeverReported() {
        val problems = inspect("(defn build [& xs] xs)\n(defmacro m [name & fdecl] (apply build &form &env name fdecl))")

        assertTrue("&form/&env must not be reported, got $problems", problems.none { "&" in it })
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

    /** A type tag names a type, not a var: `?map` and `map|null` (Phel 0.53, phel-lang #3319). */
    fun testTypeTagsAreSilent() {
        assertSilent("(defn f [^int n ^string s] (+ n (count s)))")
        assertSilent("(defn f [^map m ^vector v ^set s ^list l ^keyword k ^symbol y ^atom a] [m v s l k y a])")
        assertSilent("(defn f [^?map m ^map|null n ^?vector v] [m n v])")
        assertSilent("(defn ^map f [] {})")
    }

    fun testQualifiedSymbolsAreLeftToTheOtherValidators() {
        assertSilent("(defn f [] (nope/missing 1))")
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
