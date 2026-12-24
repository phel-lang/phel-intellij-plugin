package org.phellang.integration.completion

import com.intellij.codeInsight.lookup.Lookup
import com.intellij.codeInsight.lookup.LookupElementPresentation
import org.phellang.integration.PhelIntegrationTestCase

/**
 * The completions that come from the edited file itself: parameters, binding-vector entries, and
 * its own top-level definitions.
 *
 * These are asserted through the real completion pipeline rather than against the collectors, so
 * scope order and de-duplication (which only exist once the three collectors share a sink) are
 * covered as the user experiences them.
 */
class PhelLocalSymbolCompletionTest : PhelIntegrationTestCase() {

    /** Completion offers the whole standard library too, so tests assert containment, not equality. */
    private fun completionsFor(source: String): List<String> {
        myFixture.configureByText("a.phel", "(ns my\\app)\n$source")
        myFixture.completeBasic()

        return myFixture.lookupElementStrings ?: emptyList()
    }

    fun testFunctionParametersAreOffered() {
        val completions = completionsFor("(defn f [alpha beta] al<caret>)")

        assertTrue("expected alpha in $completions", completions.contains("alpha"))
    }

    fun testAnInnerFunctionSeesTheParametersOfTheOuterOne() {
        val completions = completionsFor("(defn outer [outer-arg shared] (fn [inner-arg shared] <caret>))")

        assertTrue("expected both in $completions", completions.containsAll(listOf("inner-arg", "outer-arg")))
        assertEquals("shared is one name in $completions", 1, completions.count { it == "shared" })
    }

    fun testParametersOfAFunctionWithoutADefnAreOffered() {
        val method = completionsFor("(defn f [outer] (reify P (m [this inner] <caret>)))")
        assertTrue("expected this, inner and outer in $method", method.containsAll(listOf("this", "inner", "outer")))

        val letfn = completionsFor("(letfn [(twice [zfactor] zfac<caret>)] 1)")
        assertTrue("expected zfactor in $letfn", letfn.contains("zfactor") || "zfactor)" in myFixture.file.text.substringAfter(']'))
    }

    fun testOnlyTheArityAtTheCaretOffersItsParameters() {
        val completions = completionsFor("(defn f ([one] <caret>) ([two three] 1))")

        assertTrue("expected one in $completions", completions.contains("one"))
        assertFalse("two belongs to the other arity: $completions", completions.contains("two"))
    }

    fun testNamesWrittenWithoutAVectorAreOffered() {
        val completions = completionsFor("(letfn [(twice [x] x)] (as-> 1 total (try <caret> (catch Exception failure 1))))")

        assertTrue("expected twice and total in $completions", completions.containsAll(listOf("twice", "total")))
        assertFalse("failure is bound in its catch only: $completions", completions.contains("failure"))
    }

    fun testBindingsInAShortFunctionOrATemplateAreOffered() {
        for (body in listOf("#(let [yankee %] <caret>)", "`(let [yankee 1] <caret>)", "(let [yankee 1] #(println % <caret>))")) {
            val completions = completionsFor("(defn f [] $body)")

            assertTrue("$body: expected yankee in $completions", completions.contains("yankee"))
        }
    }

    fun testLetBindingsAreOffered() {
        val completions = completionsFor("(defn f [] (let [total 1] to<caret>))")

        assertTrue("expected total in $completions", completions.contains("total"))
    }

    /**
     * A binding entry may be a pattern rather than a name. Phel 0.51 made the Clojure order,
     * `{local :key}`, the canonical spelling of a map pattern; the names it binds must be offered
     * the same as a plain binding, nested patterns included.
     */
    fun testDestructuredLetBindingsAreOffered() {
        val bindingFirst = completionsFor("(defn f [m] (let [{total :total} m] to<caret>))")
        assertTrue("expected total in $bindingFirst", bindingFirst.contains("total"))

        val nested = completionsFor("(defn f [m] (let [{{:keys [city]} :address} m] ci<caret>))")
        assertTrue("expected city in $nested", nested.contains("city"))

        val vector = completionsFor("(defn f [xs] (let [[head & tail] xs] ta<caret>))")
        assertTrue("expected tail in $vector", vector.contains("tail"))
    }

    fun testDestructuredParametersAreOffered() {
        val completions = completionsFor("(defn f [{name :name :as user} [x y]] na<caret>)")

        assertTrue("expected name in $completions", completions.contains("name"))
    }

    /** The lookup key of a binding-first pair is not a name; it must not be offered. */
    fun testTheLookupKeyOfAPatternIsNotOffered() {
        val completions = completionsFor("(defn f [m] (let [{total \"total-key\"} m] to<caret>))")

        assertTrue("expected total in $completions", completions.contains("total"))
        assertFalse("total-key is a lookup key, not a binding: $completions", completions.contains("total-key"))
    }

    /** Both `let` scopes are live at the caret, so both must be offered. */
    fun testNestedLetBindingsAreAllOffered() {
        val completions = completionsFor("(defn f [] (let [outer 1] (let [inner 2] <caret>)))")

        assertTrue("expected outer in $completions", completions.contains("outer"))
        assertTrue("expected inner in $completions", completions.contains("inner"))
    }

    fun testLoopAndForBindingsAreOffered() {
        val loop = completionsFor("(defn f [] (loop [acc 0] ac<caret>))")
        assertTrue("expected acc in $loop", loop.contains("acc"))

        val forForm = completionsFor("(defn f [] (for [item :in [1 2]] it<caret>))")
        assertTrue("expected item in $forForm", forForm.contains("item"))
    }

    /**
     * The binding forms that neither `PhelSpecialForms.LET_LIKE` nor the collector's own set used to
     * cover. `if-some` / `when-some` were absent from both; `if-let` / `when-let` / `foreach` /
     * `dofor` were in the canonical set but missing from the collector's private copy. In every case
     * the name was offered by nothing at all.
     *
     * A unique prefix leaves one candidate, which is inserted rather than offered, so the completed
     * text is what to assert.
     */
    fun testEveryBindingFormOffersItsNames() {
        val cases = listOf(
            "if-some" to "(if-some [zebra 1] zeb<caret> 2)",
            "when-some" to "(when-some [zebra 1] zeb<caret>)",
            "if-let" to "(if-let [zebra 1] zeb<caret> 2)",
            "when-let" to "(when-let [zebra 1] zeb<caret>)",
            "foreach" to "(foreach [zebra [1 2]] zeb<caret>)",
            "dofor" to "(dofor [zebra :in [1 2]] zeb<caret>)",
            "when-first" to "(when-first [zebra [1 2]] zeb<caret>)",
        )

        // A fresh file per case: reusing one name across configureByText calls leaves a later file
        // with empty PSI, which reads as "no completion" and would fail for the wrong reason.
        cases.forEachIndexed { index, (form, source) ->
            myFixture.configureByText("case$index.phel", "(ns my\\app)\n(defn f [] $source)")
            myFixture.completeBasic()

            assertTrue(
                "$form binding was not completed, got: ${myFixture.file.text}",
                myFixture.file.text.contains("] zebra"),
            )
        }
    }

    fun testTopLevelFunctionsOfTheSameFileAreOffered() {
        val completions = completionsFor("(defn helper [x] x)\n(defn g [] <caret>)")

        assertTrue("expected helper in $completions", completions.contains("helper"))
    }

    /**
     * A `def` ranks at PROJECT_SYMBOLS, below the RECENT_DEFINITIONS a `defn` gets, so it can fall
     * off the end of an unfiltered lookup list. Typed against a prefix it comes before the PHP functions
     * that match too, such as `php/set_time_limit`, so it is the one that Enter inserts.
     */
    fun testTopLevelDefinitionsOfTheSameFileAreOffered() {
        myFixture.configureByText("a.phel", "(ns my\\app)\n(def limit 10)\n(defn g [] lim<caret>)")
        myFixture.completeBasic()
        myFixture.finishLookup(Lookup.NORMAL_SELECT_CHAR)

        assertTrue("expected `limit` completed in ${myFixture.file.text}", myFixture.file.text.contains("(defn g [] limit)"))
    }

    fun testEachNameIsOfferedOnlyOnce() {
        val completions = completionsFor("(defn dup [x] x)\n(defn g [dup] du<caret>)")

        assertEquals("dup offered more than once in $completions", 1, completions.count { it == "dup" })
    }

    /**
     * `#_` discards the form that follows it, so the discarded name is never bound. Reading the raw
     * PSI children instead of the active forms offers `old`, a name that does not exist at runtime.
     */
    fun testDiscardedDefinitionNameIsNotOffered() {
        val completions = completionsFor("(defn #_old new-name [x] x)\n(defn g [] <caret>)")

        assertTrue("expected new-name in $completions", completions.contains("new-name"))
        assertFalse("discarded name must not be offered in $completions", completions.contains("old"))
    }

    fun testDiscardedParameterIsNotOffered() {
        val completions = completionsFor("(defn f [kept #_dropped] <caret>)")

        assertTrue("expected kept in $completions", completions.contains("kept"))
        assertFalse("discarded parameter must not be offered in $completions", completions.contains("dropped"))
    }

    /** One file name for every case: the index would offer the `zebra` of another file as well. */
    private fun completedBodyAfter(definition: String): String {
        myFixture.configureByText("own.phel", "(ns own.app)\n$definition\n(defn g [] zeb<caret>)")
        myFixture.completeBasic()

        return myFixture.file.text.substringAfterLast("(defn g [] ").removeSuffix(")")
    }

    fun testEveryKindOfDefinitionOfTheSameFileIsOffered() {
        val definitions = listOf(
            "(def zebra 1)", "(def- zebra 1)", "(defonce zebra 1)",
            "(defn zebra [x] x)", "(defn- zebra [x] x)", "(deftrace zebra [x] x)",
            "(defmacro zebra [x] x)", "(defmulti zebra :kind)",
            "(defstruct zebra [x])", "(defrecord zebra [x])", "(deftype zebra [x])", "(defenum zebra :a)",
            "(defprotocol zebra (stripes [this]))", "(definterface zebra (stripes [this]))", "(defexception zebra)",
            "(t/deftrace zebra [x] x)",
        )

        for (definition in definitions) assertEquals(definition, "zebra", completedBodyAfter(definition))
    }

    fun testWhatIsNotCalledByItsNameIsNotOffered() {
        val forms = listOf(
            "(deftest zebra 1)", "(defspec zebra 1)", "(defbench zebra 1)", "(declare zebra)",
            "(println zebra)", "(let [zebra 1] 1)", "(defmethod zebra :small [x] x)", "#_(defonce zebra 1)",
            "'(def zebra 1)",
        )

        for (form in forms) assertEquals(form, "zeb", completedBodyAfter(form))
    }

    fun testADefinitionIsLabelledByItsKind() {
        myFixture.configureByText(
            "labels.phel",
            "(ns own.labels)\n(defrecord zebra-point [x])\n(defmulti zebra-area :kind)\n(defonce zebra-state 1)\n(defn g [] zebra-<caret>)",
        )
        myFixture.completeBasic()

        val labels = myFixture.lookupElements.orEmpty().associate { element ->
            element.lookupString to LookupElementPresentation().also(element::renderElement).tailText?.trim()
        }
        assertEquals("Local Record", labels["zebra-point"])
        assertEquals("Local Multimethod", labels["zebra-area"])
        assertEquals("Local Variable", labels["zebra-state"])
    }
}
