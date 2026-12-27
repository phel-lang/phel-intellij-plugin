package org.phellang.integration.completion

import org.phellang.integration.PhelIntegrationTestCase

/** Macros and special forms cannot be passed as values, so only the head of a form offers them. */
class PhelCallPositionCompletionTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun completionsAt(source: String): List<String> {
        myFixture.configureByText("cp${fileIndex++}.phel", "(ns my\\app)\n$source")
        myFixture.completeBasic()

        return myFixture.lookupElementStrings ?: emptyList()
    }

    fun testMacrosAndSpecialFormsAreNotOfferedAsArguments() {
        val completions = completionsAt("(defn f [] (println w<caret>))")

        for (callOnly in listOf("when", "when-let", "when-not", "when-some", "while", "with-open")) {
            assertFalse("`$callOnly` cannot be an argument, got $completions", completions.contains(callOnly))
        }
    }

    fun testSpecialFormsAreNotOfferedAsArguments() {
        val completions = completionsAt("(defn f [] (println <caret>))")

        for (specialForm in listOf("let", "do", "fn", "try", "quote", "recur")) {
            assertFalse("`$specialForm` cannot be an argument, got ${completions.take(20)}", completions.contains(specialForm))
        }
    }

    fun testFunctionsAreStillOfferedAsArguments() {
        val completions = completionsAt("(defn f [xs] (map i<caret> xs))")

        assertTrue("expected inc in $completions", completions.contains("inc"))
    }

    /** `not` sits in the CONTROL_FLOW ranking bucket but is an ordinary function. */
    fun testNotIsOfferedAsAnArgumentDespiteItsRankingBucket() {
        val completions = completionsAt("(defn f [xs] (map no<caret> xs))")

        assertTrue("`not` is a function and valid here, got $completions", completions.contains("not"))
    }

    fun testMacrosAreStillOfferedInHeadPosition() {
        val completions = completionsAt("(defn f [] (w<caret>))")

        assertTrue("expected when in $completions", completions.contains("when"))
        assertTrue("expected when-let in $completions", completions.contains("when-let"))
    }

    /** A threading macro's arguments become heads once it expands: `(-> x (when-let [y v] y))`. */
    fun testMacrosAreOfferedInsideThreadingMacros() {
        val completions = completionsAt("(defn f [x] (-> x (w<caret>)))")

        assertTrue("expected when-let inside -> in $completions", completions.contains("when-let"))
    }

    fun testMacrosAreOfferedInsideDoto() {
        val completions = completionsAt("(defn f [x] (doto x (w<caret>)))")

        assertTrue("expected when inside doto in $completions", completions.contains("when"))
    }

    fun testDefinitionFormsDoNotDominateHeadPosition() {
        val top = completionsAt("(defn f [] (<caret>))").take(12)

        assertSize(12, top)
        for (definitionForm in listOf("def", "defstruct", "definterface", "defexception")) {
            assertFalse("`$definitionForm` should not crowd the top of a call position: $top", top.contains(definitionForm))
        }
    }

    /** An unfiltered lookup is capped before it reaches so low a rank, so the test types a prefix. */
    fun testDefinitionFormsRemainReachableByPrefix() {
        val completions = completionsAt("(defn f [] (defs<caret>))")

        assertTrue("expected defstruct in $completions", completions.contains("defstruct"))
    }
}
