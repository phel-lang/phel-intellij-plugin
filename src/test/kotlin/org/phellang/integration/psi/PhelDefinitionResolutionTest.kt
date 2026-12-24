package org.phellang.integration.psi

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.language.psi.files.PhelFile

/**
 * What go-to-definition treats as a definition.
 *
 * Both directions are load-bearing. `PhelDefinitionFinder` used to fall back onto the SPECIAL_FORMS
 * and MACROS completion priorities, which are *ranking* buckets holding `do`, `try`, `throw`,
 * `when`, `cond`, `and`, `or` and `->` — so a bare symbol argued to one of those registered as a
 * definition of itself, and navigation landed on an arbitrary usage. Narrowing the gate has to keep
 * every real definition form resolving, which is why the first test enumerates all of them.
 */
class PhelDefinitionResolutionTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    /** The line the last occurrence of [needle] resolves to, or null when it resolves nowhere. */
    private fun resolvedLineOf(text: String, needle: String): Int? {
        // A fresh file per call: reusing one name across configureByText leaves a later file with
        // empty PSI, which reads as "unresolved" and would pass or fail for the wrong reason.
        myFixture.configureByText("r${fileIndex++}.phel", text)

        val reference = myFixture.file.findReferenceAt(myFixture.file.text.lastIndexOf(needle)) ?: return null
        val target = reference.resolve() ?: return null

        return myFixture.file.text.take(target.textOffset).count { it == '\n' } + 1
    }

    fun testEveryDefinitionFormResolves() {
        val cases = listOf(
            "(def alpha 1)" to "alpha",
            "(defn beta [] 1)" to "beta",
            "(defn- beta2 [] 1)" to "beta2",
            "(defmacro gamma [] 1)" to "gamma",
            "(defstruct delta [a])" to "delta",
            "(definterface epsilon (m [this]))" to "epsilon",
            "(defexception zeta)" to "zeta",
            "(declare eta)" to "eta",
            "(defonce theta 1)" to "theta",
            "(defenum iota :a :b)" to "iota",
            "(defrecord kappa [a])" to "kappa",
            "(deftype lambda [a])" to "lambda",
            "(defprotocol mu (m [this]))" to "mu",
            "(defmulti nu (fn [x] x))" to "nu",
        )

        for ((definition, name) in cases) {
            val line = resolvedLineOf("(ns my\\app)\n$definition\n(defn user [] ($name))", name)

            assertEquals("$definition should resolve to its own definition on line 2", 2, line)
        }
    }

    /**
     * `defonce` is the one that needed the named set rather than the fallback: the generated
     * registry classifies it CORE_FUNCTIONS while every other `def*` form is MACROS, so neither
     * the hand-written list nor the priority fallback reached it.
     */
    fun testDefonceResolves() {
        val line = resolvedLineOf("(ns my\\app)\n(defonce cached 1)\n(defn user [] (cached))", "cached")

        assertEquals(2, line)
    }

    fun testArgumentsOfNonDefiningFormsAreNotDefinitions() {
        for (form in listOf("do", "try", "throw", "recur", "when", "cond", "and", "or", "->", "let")) {
            val line = resolvedLineOf("(ns my\\app)\n(defn a [] ($form zzz))\n(defn b [] (zzz))", "zzz")

            assertNull("($form zzz) must not make `zzz` a definition, resolved to line $line", line)
        }
    }

    /** Narrowing the definition gate must not disturb the scope-based resolvers beside it. */
    fun testLocalAndSameFileResolutionAreUnaffected() {
        assertEquals(2, resolvedLineOf("(ns my\\app)\n(defn f [prm] (prm))", "prm"))
        assertEquals(2, resolvedLineOf("(ns my\\app)\n(defn f [] (let [lb 1] (lb)))", "lb"))
        assertEquals(2, resolvedLineOf("(ns my\\app)\n(defn helper [] 1)\n(defn g [] (helper))", "helper"))
    }

    /** The functions a type defines, which lead to the name they come from. */
    fun testFunctionsOfATypeResolve() {
        val cases = listOf(
            "(defrecord Person [name])" to "->Person",
            "(defrecord Person [name])" to "map->Person",
            "(defrecord Person [name])" to "Person?",
            "(deftype Point [x y])" to "->Point",
            "(deftype Point [x y])" to "Point?",
            "(defstruct pt [x y])" to "pt?",
            "(defenum Suit :hearts :spades)" to "Suit?",
            "(defexception my-error)" to "my-error?",
            "(defprotocol Shape (area [this]))" to "area",
            "(definterface Named (full-name [this]))" to "full-name",
        )

        for ((definition, name) in cases) {
            assertEquals("$name comes from $definition", 2, resolvedLineOf("(ns my.app)\n$definition\n(defn user [x] ($name x))", name))
        }
    }

    fun testAFunctionAnotherKindOfTypeHasDoesNotResolve() {
        assertNull(resolvedLineOf("(ns my.app)\n(defstruct pt [x y])\n(defn user [x] (->pt x))", "->pt"))
        assertNull(resolvedLineOf("(ns my.app)\n(deftype Point [x y])\n(defn user [x] (map->Point x))", "map->Point"))
    }

    fun testTracedFunctionsAndBenchmarksResolve() {
        assertEquals(2, resolvedLineOf("(ns my.app)\n(deftrace traced [x] x)\n(traced 1)", "traced"))
        assertEquals(2, resolvedLineOf("(ns my.app)\n(defbench sorting (sort [2 1]))\n(sorting)", "sorting"))
    }

    fun testTheNameAfterADiscardedOneIsTheDefinition() {
        val file = myFixture.configureByText("discarded_name.phel", "(ns my.app)\n(defn #_old fresh [x] x)\n(fresh 1)\n(old 1)\n") as PhelFile
        val names = PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java)
        val (definition, call) = names.filter { it.text == "fresh" }

        assertTrue(PhelSymbolAnalyzer.isDefinition(definition))
        assertFalse(names.filter { it.text == "old" }.any(PhelSymbolAnalyzer::isDefinition))
        assertSame(definition, call.reference?.resolve())
        assertTrue(PhelSymbolAnalyzer.isLocalFunctionReference(call))
        assertFalse(PhelSymbolAnalyzer.isLocalFunctionReference(symbolAtLast(file, "old")))
    }
}
