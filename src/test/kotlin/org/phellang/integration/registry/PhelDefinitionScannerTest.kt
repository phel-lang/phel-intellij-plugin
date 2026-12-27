package org.phellang.integration.registry

import org.phellang.indexing.scanner.PhelDefinition
import org.phellang.indexing.scanner.PhelDefinitionScanner
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.files.PhelFile

class PhelDefinitionScannerTest : PhelIntegrationTestCase() {

    private fun scan(source: String): List<PhelDefinition> {
        val file = myFixture.configureByText("a.phel", "(ns my\\app)\n$source") as PhelFile

        return PhelDefinitionScanner.definitionsIn(file).map { it.definition }
    }

    private fun namesIn(source: String) = scan(source).map { it.name }

    private fun signatureOf(def: String) = scan(def).first().signature

    private fun docstringOf(def: String) = scan(def).first().docstring

    /** `defn-`, a `^` flag on the name, or a keyword or map between name and value (`DefSymbol.php`). */
    fun testAPrivateDefinitionIsLeftOut() {
        for (definition in listOf(
            "(defn- a [] 1)", "(def- a 1)", "(defmacro- a [] 1)",
            "(def ^:private a 1)", "(def ^{:private true} a 1)", "(defmacro ^:private a [] 1)",
            "(def a :private 1)", "(def a {:private true :doc \"d\"} 1)", "(defn a {:private true} [x] x)",
            "(defn a \"d\" {:private true} [x] x)",
            // The value of `:kind` first, and a key of its own after it.
            "(def a {:kind :private :private true} 1)",
        )) {
            assertEmpty(definition, namesIn(definition))
        }
    }

    fun testADefinitionThatOnlyMentionsPrivateIsPublic() {
        for (definition in listOf(
            "(defn a [] (get opts :private-mode))", "(defn a \"Returns :public or :private for x.\" [x] x)",
            "(def ^{:private false} a 1)", "(def a {:kind :private :private false} 1)",
            // The map is the value here: no form follows it.
            "(def a {:private true})",
        )) {
            assertEquals(definition, listOf("a"), namesIn(definition))
        }
    }

    fun testAPrivateDefinitionDoesNotHideItsNeighbours() {
        assertEquals(
            listOf("public-one", "public-two"),
            namesIn("(def ^:private secret 1)\n(defn public-one [] secret)\n(defn- hidden [] 1)\n(defn public-two [] 2)"),
        )
    }

    fun testADiscardedOrQuotedDefinitionIsLeftOut() {
        assertEquals(listOf("a", "e"), namesIn("(defn a [] 1)\n#_(defn b [] 2)\n#_#_(defn c [] 3) (defn d [] 4)\n(defn e [] 5)"))
        assertEquals(listOf("d"), namesIn("'(defn a [] 1)\n`(defn b [] 2)\n(quote (defn c [] 3))\n(defn d [] 4)"))
    }

    /** It would shift every place behind it. */
    fun testADiscardedFormInADefinitionIsSkipped() {
        assertEquals(listOf("real"), namesIn("(defn #_old real [x] x)"))
        assertEquals(listOf("real"), namesIn("(defn #_#_a b real [x] x)"))
        assertEquals("(f a b)", signatureOf("(defn #_junk f [a b] \"doc\" body)"))
        assertEquals("(f a c)", signatureOf("(defn f [a #_b c] body)"))
    }

    fun testNoArgumentFunctionRendersBareName() {
        assertEquals("(f)", signatureOf("(defn f [] 1)"))
    }

    fun testVariadicMarkerIsKeptInTheSignature() {
        assertEquals("(f a & rest)", signatureOf("(defn f [a & rest] rest)"))
    }

    fun testMultiArityRendersOneLinePerArity() {
        assertEquals("(f a)\n(f a b)", signatureOf("(defn f ([a] a) ([a b] b))"))
    }

    /** `([10 20 30] i)` is a vector used as a function, not an arity clause. */
    fun testVectorCalledAsAFunctionIsNotMistakenForAnArityClause() {
        assertEquals("(idx i)", signatureOf("(defn idx [i] ([10 20 30] i))"))
    }

    fun testMetadataMapDoesNotShiftTheParameterVector() {
        assertEquals("(f x)", signatureOf("(defn f {:added \"1.0\"} [x] x)"))
    }

    fun testDeftraceRendersItsParameters() {
        assertEquals("(f x)", signatureOf("(deftrace f [x] x)"))
    }

    fun testATypeRendersItsFields() {
        assertEquals("(point x y)", signatureOf("(defstruct point [x y])"))
        assertEquals("(Point x y)", signatureOf("(defrecord Point [x y] Shape (area [this] 1))"))
        assertEquals("(Point x y)", signatureOf("(deftype Point [x y])"))
        assertEquals("(Nobody)", signatureOf("(defrecord Nobody [])"))
    }

    /** `(f)` would say that it takes no arguments. */
    fun testParametersThatAMistakeHidesRenderAnEllipsis() {
        for (definition in listOf("(defn f [x (g x))", "(defn f ([x] x) ([x (g x))", "(defmacro f [x (g x))", "(defstruct f [x)", "(defrecord f [x)", "(deftype f)")) {
            assertEquals(definition, "(f ...)", signatureOf(definition))
        }
    }

    fun testInterfaceRendersAnEllipsis() {
        assertEquals("(shape ...)", signatureOf("(definterface shape (area [this]))"))
    }

    fun testDefIsNoCall() {
        assertEquals("answer", signatureOf("(def answer 42)"))
    }

    fun testDocstringInTheCanonicalSlot() {
        assertEquals("what it does", docstringOf("(defn f \"what it does\" [x] x)"))
    }

    /** Phel answers nil to `(:doc (meta (var f)))` for each of these. */
    fun testAStringInTheBodyOrTheValueIsNoDocstring() {
        assertNull(docstringOf("(defn f [x] \"not a doc\" x)"))
        assertNull(docstringOf("(defn f [x] (println x) \"bye\")"))
        assertNull(docstringOf("(def greeting \"hello\")"))
        assertNull(docstringOf("(def config {:doc \"a value\"})"))
    }

    fun testADefinitionWithoutADocstringHasNone() {
        assertNull(docstringOf("(defn f [x] x)"))
        assertNull(docstringOf("(def x 42)"))
    }

    fun testDocstringFromAMetadataMap() {
        assertEquals("from meta", docstringOf("(def x {:doc \"from meta\"} 1)"))
        assertEquals("from meta", docstringOf("(def ^{:doc \"from meta\"} x 1)"))
        assertEquals("from meta", docstringOf("(defn ^:pure ^{:doc \"from meta\"} f [x] x)"))
        assertEquals("from meta", docstringOf("(defprotocol ^{:doc \"from meta\"} Shape)"))
    }

    /** What Phel answers to `(:doc (meta (var f)))`. */
    fun testMetadataWinsOverTheDocstring() {
        assertEquals("name", docstringOf("(defn ^{:doc \"name\"} f \"string\" {:doc \"map\"} [x] x)"))
        assertEquals("map", docstringOf("(defn f \"string\" {:doc \"map\"} [x] x)"))
        assertEquals("string", docstringOf("(defn ^{:tag int} f \"string\" {:private false} [x] x)"))
        assertEquals("string", docstringOf("(def config \"string\" {:doc \"a value\"})"))
        assertNull(docstringOf("(defn ^{:doc nil} f \"string\" [x] x)"))
    }

    fun testADocstringIsReadWithItsEscapes() {
        assertEquals("a \"quoted\" word\nand a \\ too", docstringOf("(def x \"a \\\"quoted\\\" word\\nand a \\\\ too\" 1)"))
        assertEquals("matches \\d+ and costs \$5", docstringOf("(def x \"matches \\d+ and costs \\\$5\" 1)"))
    }
}
