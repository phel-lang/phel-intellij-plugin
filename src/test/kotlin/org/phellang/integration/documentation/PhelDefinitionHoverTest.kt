package org.phellang.integration.documentation

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.documentation.resolvers.PhelBasicDocumentation
import org.phellang.documentation.resolvers.PhelSymbolDocumentationResolver
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

class PhelDefinitionHoverTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun zebraIn(source: String): PhelSymbol {
        val file = myFixture.configureByText("definition_hover${fileIndex++}.phel", source)

        return PsiTreeUtil.findElementOfClassAtOffset(file, source.indexOf("zebra"), PhelSymbol::class.java, false)!!
    }

    fun testADefinitionIsDescribedByItsKind() {
        val descriptions = mapOf(
            "(def zebra 1)" to "Variable Definition",
            "(def- zebra 1)" to "Variable Definition",
            "(defonce zebra 1)" to "Variable Definition",
            "(defn zebra [x] x)" to "Function Definition",
            "(deftrace zebra [x] x)" to "Function Definition",
            "(defmacro- zebra [x] x)" to "Macro Definition",
            "(defstruct* zebra [x])" to "Struct Definition",
            "(definterface zebra (m [this]))" to "Interface Definition",
            "(defexception zebra)" to "Exception Definition",
            "(defenum zebra :a)" to "Enum Definition",
            "(defprotocol zebra (m [this]))" to "Protocol Definition",
            "(defrecord zebra [x])" to "Record Definition",
            "(deftype zebra [x])" to "Type Definition",
            "(defmulti zebra :kind)" to "Multimethod Definition",
            "(deftest zebra 1)" to "Test Definition",
            "(defbench zebra 1)" to "Benchmark Definition",
            "(declare zebra)" to "Declaration",
        )

        for ((source, description) in descriptions) {
            assertEquals(source, description, PhelBasicDocumentation.generateBasicDocForElement(zebraIn(source)))
        }
    }

    fun testADefinitionOfAFileWithoutANamespaceIsDescribedByItsKindOnHover() {
        val zebra = zebraIn("(def- zebra 1)\n")
        val doc = PhelSymbolDocumentationResolver().resolveDocumentation(zebra, zebra).orEmpty()

        assertTrue(doc, doc.contains("Variable Definition"))
    }

    fun testAPrivateDefinitionShowsWhatAPublicOneShows() {
        val definitions = mapOf(
            "(def- zebra 1)" to "def in app.hover",
            "(defn- zebra [x & more] x)" to "(zebra x &amp; more)",
            "(defn ^:private zebra ([] 1) ([x] x))" to "(zebra)<br />(zebra x)",
            "(do (defn zebra [x] x))" to "(zebra x)",
            "(declare zebra)\n(defn- zebra [x y] x)" to "(zebra x y)",
            "(defprotocol ^:private Stripes (zebra [this n]))" to "(zebra this n)",
            "(defrecord ^:private zebra [stripes])" to "(zebra stripes)",
            "(deftype ^:private zebra [stripes legs])" to "(zebra stripes legs)",
        )

        for ((definition, expected) in definitions) {
            for (source in listOf(definition, "$definition\n(println zebra)")) {
                val file = myFixture.configureByText("private_hover${fileIndex++}.phel", "(ns app.hover)\n$source\n") as PhelFile
                val zebra = symbolAtLast(file, "zebra")
                val doc = PhelSymbolDocumentationResolver().resolveDocumentation(zebra, zebra).orEmpty()

                assertTrue("$source: $doc", doc.contains("hover/zebra") && doc.contains(expected))
            }
        }
    }

    fun testADocstringIsShownAsItIsWritten() {
        val docstring = "Puts <li>a & b</li>\n  into a \\\"list\\\"."
        val shown = "Puts &lt;li&gt;a &amp; b&lt;/li&gt;<br />  into a &quot;list&quot;."

        for (source in listOf("(ns app.hover)\n(def zebra \"$docstring\" 1)", "(def zebra \"$docstring\" 1)")) {
            val zebra = zebraIn(source)
            val doc = PhelSymbolDocumentationResolver().resolveDocumentation(zebra, zebra).orEmpty()

            assertTrue("$source: $doc", doc.contains(shown))
        }
    }

    fun testWhatDefinesNothingIsNoDefinition() {
        for (source in listOf("(println zebra)", "(defmethod zebra :small [x] x)")) {
            assertEquals(source, "Symbol", PhelBasicDocumentation.generateBasicDocForElement(zebraIn(source)))
        }
        assertEquals("Let Binding", PhelBasicDocumentation.generateBasicDocForElement(zebraIn("(let [zebra 1] 1)")))
    }

    /** The last `zebra` of each source is looked at. */
    fun testALocalIsDescribedByWhatIntroducesIt() {
        val descriptions = mapOf(
            "(let [zebra 1] zebra)" to "Let Binding",
            "(defn f [zebra] zebra)" to "Function Argument",
            "(defn f [zebra] 1)" to "Function Parameter",
            "(letfn [(zebra [x] x)] (zebra 1))" to "Local Function",
            "(try 1 (catch Exception zebra zebra))" to "Local Name",
            "(defstruct s [zebra] Shape (area [this] zebra))" to "Field",
            "(defn zebra [] 1)\n(defn f [zebra] zebra)" to "Function Argument",
        )

        for ((source, description) in descriptions) {
            val file = myFixture.configureByText("local_hover${fileIndex++}.phel", source) as PhelFile
            val zebra = symbolAtLast(file, "zebra")
            val doc = PhelSymbolDocumentationResolver().resolveDocumentation(zebra, zebra).orEmpty()

            assertTrue("$source: $doc", doc.contains(description))
        }
    }

    private fun hoverOn(definition: String): String {
        val zebra = zebraIn("(ns app.hover)\n$definition\n")

        return PhelSymbolDocumentationResolver().resolveDocumentation(zebra, zebra).orEmpty()
    }

    fun testADocstringIsShownFromEveryPlaceItCanBeIn() {
        val definitions = listOf(
            "(def- zebra \"Has stripes.\" 1)",
            "(def- zebra {:doc \"Has stripes.\"} 1)",
            "(defn- zebra \"Has stripes.\" [x] x)",
            "(defn- #_horse zebra \"Has stripes.\" [x] x)",
        )

        for (definition in definitions) {
            val doc = hoverOn(definition)
            assertTrue("$definition: $doc", doc.contains("Has stripes."))
        }
    }

    fun testAStringOfTheValueIsNoDocstring() {
        for (definition in listOf("(def- zebra [\"localhost\"])", "(def- zebra \"localhost\")")) {
            val doc = hoverOn(definition)

            assertFalse(doc, doc.contains("localhost"))
            assertTrue(doc, doc.contains("def in app.hover"))
        }
    }

    fun testAStringOfTheBodyIsNoDocstring() {
        val doc = hoverOn("(defn- zebra [x] \"localhost\" x)")

        assertFalse(doc, doc.contains("localhost"))
    }

    fun testAStringBesideAnArgumentIsNoDocstring() {
        val doc = hoverOn("(println zebra \"localhost\")")

        assertFalse(doc, doc.contains("localhost"))
    }
}
