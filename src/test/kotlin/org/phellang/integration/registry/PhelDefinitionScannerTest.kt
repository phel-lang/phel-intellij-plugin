package org.phellang.integration.registry

import org.phellang.indexing.scanner.PhelDefinitionScanner
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.files.PhelFile

class PhelDefinitionScannerTest : PhelIntegrationTestCase() {

    private fun scanOne(def: String) =
        PhelDefinitionScanner
            .definitionsIn(myFixture.configureByText("a.phel", "(ns my\\app)\n$def") as PhelFile)
            .first().definition

    private fun signatureOf(def: String) = scanOne(def).signature

    private fun docstringOf(def: String) = scanOne(def).docstring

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

    fun testDefinitionWithoutADocstringHasNone() {
        assertNull(docstringOf("(defn f [x] x)"))
    }

    fun testNonStringBodyIsNotReadAsADocstring() {
        assertNull(docstringOf("(def x 42)"))
    }
}
