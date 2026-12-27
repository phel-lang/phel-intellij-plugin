package org.phellang.integration.documentation

import org.phellang.integration.PhelIntegrationTestCase

class PhelTypeTagHoverTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    /** Opens [source] and returns where the tag starts, behind its `^`. */
    private fun open(source: String): Int {
        myFixture.configureByText("tag_hover${fileIndex++}.phel", source)

        return source.indexOf("^") + 1
    }

    private fun hoverOnTheTagOf(source: String): String = hoverAt(open(source)).orEmpty()

    fun testATagHasNoFunctionSignature() {
        assertNull(hintAt(open("(ns app\\t)\n(defn f [^map m] m)\n")))
    }

    fun testAValueTagNamesItsClassAndNotTheFunction() {
        assertEquals(
            "^map Type tag map: Phel value type, \\Phel\\Lang\\Collections\\Map\\PersistentMapInterface",
            hoverOnTheTagOf("(ns app\\t)\n(defn f [^map m] m)\n"),
        )
    }

    fun testANullableScalarTag() {
        assertEquals("^?int Type tag int: nullable PHP type", hoverOnTheTagOf("(ns app\\t)\n(defn f [^?int n] n)\n"))
    }

    fun testAUnionTagDescribesEachMember() {
        val doc = hoverOnTheTagOf("(ns app\\t)\n(defn f [^map|null m] m)\n")

        assertTrue(doc, doc.contains("map: Phel value type"))
        assertTrue(doc, doc.contains("null: PHP type"))
    }

    fun testAClassTag() {
        assertEquals(
            "^DateTime Type tag DateTime: PHP class",
            hoverOnTheTagOf("(ns app\\t (:use DateTime))\n(defn f [^DateTime d] d)\n"),
        )
    }
}
