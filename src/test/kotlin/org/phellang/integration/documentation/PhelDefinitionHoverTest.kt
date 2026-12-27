package org.phellang.integration.documentation

import org.phellang.integration.PhelIntegrationTestCase

class PhelDefinitionHoverTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    /** The popup at [offset], which is the first `zebra` unless said otherwise. */
    private fun hoverIn(source: String, offset: Int = source.indexOf("zebra")): String {
        myFixture.configureByText("definition_hover${fileIndex++}.phel", source)

        return hoverAt(offset).orEmpty()
    }

    private fun hoverOn(definition: String): String = hoverIn("(ns app.hover)\n$definition\n")

    fun testADefinitionOfAFileWithoutANamespaceIsDescribedByItsKind() {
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

        for ((source, description) in descriptions) assertEquals(source, "zebra $description", hoverIn(source))
    }

    fun testAPrivateDefinitionShowsWhatAPublicOneShows() {
        val definitions = mapOf(
            "(def- zebra 1)" to "def in app.hover",
            "(defn- zebra [x & more] x)" to "(zebra x & more)",
            "(defn ^:private zebra ([] 1) ([x] x))" to "(zebra) (zebra x)",
            "(do (defn zebra [x] x))" to "(zebra x)",
            "(declare zebra)\n(defn- zebra [x y] x)" to "(zebra x y)",
            "(defprotocol ^:private Stripes (zebra [this n]))" to "(zebra this n)",
            "(defrecord ^:private zebra [stripes])" to "(zebra stripes)",
            "(deftype ^:private zebra [stripes legs])" to "(zebra stripes legs)",
        )

        for ((definition, expected) in definitions) {
            for (code in listOf(definition, "$definition\n(println zebra)")) {
                val source = "(ns app.hover)\n$code\n"
                val doc = hoverIn(source, source.lastIndexOf("zebra"))

                assertTrue("$source: $doc", doc.contains("hover/zebra") && doc.contains(expected))
            }
        }
    }

    fun testADocstringIsShownAsItIsWritten() {
        val docstring = "Puts <li>a & b</li>\n  into a \\\"list\\\"."
        val shown = "Puts <li>a & b</li> into a \"list\"."

        for (source in listOf("(ns app.hover)\n(def zebra \"$docstring\" 1)", "(def zebra \"$docstring\" 1)")) {
            val doc = hoverIn(source)

            assertTrue("$source: $doc", doc.contains(shown))
        }
    }

    /** The popup reads HTML, where a plain line break is a space. */
    fun testEveryArityAndEveryLineOfADocstringHasItsOwnLine() {
        for (namespace in listOf("(ns app.hover)\n", "")) {
            hoverIn("$namespace(defn zebra \"Has\nstripes.\" ([] 1) ([x] x))")
            val html = hoverHtmlAt(myFixture.file.text.indexOf("zebra")).orEmpty()

            assertTrue(html, html.contains("Has<br />stripes."))
            if (namespace.isNotEmpty()) assertTrue(html, html.contains("(zebra)<br />(zebra x)"))
        }
    }

    fun testWhatDefinesNothingIsNoDefinition() {
        for (source in listOf("(println zebra)", "(defmethod zebra :small [x] x)")) {
            assertEquals(source, "zebra Symbol", hoverIn(source))
        }
    }

    /** The last `zebra` of each source is looked at. */
    fun testALocalIsDescribedByWhatIntroducesIt() {
        val descriptions = mapOf(
            "(let [zebra 1] 1)" to "Let Binding",
            "(let [zebra 1] zebra)" to "Let Binding",
            "(defn f [zebra] zebra)" to "Function Argument",
            "(defn f [zebra] 1)" to "Function Parameter",
            "(letfn [(zebra [x] x)] (zebra 1))" to "Local Function",
            "(try 1 (catch Exception zebra zebra))" to "Local Name",
            "(defstruct s [zebra] Shape (area [this] zebra))" to "Field",
            "(defn zebra [] 1)\n(defn f [zebra] zebra)" to "Function Argument",
        )

        for ((source, description) in descriptions) {
            assertEquals(source, "zebra $description", hoverIn(source, source.lastIndexOf("zebra")))
        }

        val hidingACoreFunction = "(defn f [map] map)"
        assertEquals("map Function Argument", hoverIn(hidingACoreFunction, hidingACoreFunction.lastIndexOf("map")))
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
        assertTrue(doc, doc.contains("(zebra x)"))
    }

    fun testAStringBesideAnArgumentIsNoDocstring() {
        assertEquals("zebra Symbol", hoverOn("(println zebra \"localhost\")"))
    }
}
