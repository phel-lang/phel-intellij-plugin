package org.phellang.integration.psi

import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.PlatformTestUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.language.psi.files.PhelFile

/** `do`, `when`, `->` and the like share a completion priority with `def` forms, and define nothing. */
class PhelDefinitionResolutionTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun resolvedLineOf(text: String, needle: String): Int? {
        // One file name per call: reusing a name across configureByText calls leaves the later file with empty PSI.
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

    /** The registry ranks `defonce` as CORE_FUNCTIONS, unlike the other `def` forms. */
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

    /** What Rename, Find Usages and Safe Delete work on. */
    fun testADefinitionAtTheCaretIsTheTargetHoweverOftenItIsUsed() {
        for (uses in listOf("", "(total)", "(total) (total)")) {
            myFixture.configureByText("r${fileIndex++}.phel", "(ns my.app$fileIndex)\n(defn <caret>total [] 1)\n$uses\n")

            assertEquals(uses, myFixture.file.text.indexOf("total"), myFixture.elementAtCaret.textOffset)
        }
    }

    fun testAKeyWithANamespaceAtTheCaretIsTheTargetHoweverOftenItIsUsed() {
        for (key in listOf("user/<caret>id", "<caret>user/id", "user/id<caret>")) {
            for (uses in listOf("1", "id", "(+ id id)")) {
                myFixture.configureByText("r${fileIndex++}.phel", "(ns my.app)\n(defn f [{:keys [$key]}] $uses)\n")

                assertEquals("$key $uses", myFixture.file.text.indexOf("id"), myFixture.elementAtCaret.textOffset)
            }
        }
    }

    fun testGoToDeclarationOnADefinitionOpensItsOnlyUse() {
        myFixture.configureByText("r${fileIndex++}.phel", "(ns my.app)\n(defn <caret>total [] 1)\n(total)\n")

        myFixture.performEditorAction(IdeActions.ACTION_GOTO_DECLARATION)
        PlatformTestUtil.dispatchAllEventsInIdeEventQueue()

        assertEquals(myFixture.file.text.lastIndexOf("total"), myFixture.caretOffset)
    }

    fun testLocalAndSameFileResolutionAreUnaffected() {
        assertEquals(2, resolvedLineOf("(ns my\\app)\n(defn f [prm] (prm))", "prm"))
        assertEquals(2, resolvedLineOf("(ns my\\app)\n(defn f [] (let [lb 1] (lb)))", "lb"))
        assertEquals(2, resolvedLineOf("(ns my\\app)\n(defn helper [] 1)\n(defn g [] (helper))", "helper"))
    }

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
