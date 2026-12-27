package org.phellang.unit.language.psi

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.phellang.language.psi.PhelNamespaceNames

class PhelNamespaceNamesTest {

    @Test
    fun `the namespace in front of a name`() {
        assertEquals("str", PhelNamespaceNames.extractNamespace("str/join"))
        assertEquals("schema.coercer", PhelNamespaceNames.extractNamespace("schema.coercer/coerce"))
        assertNull(PhelNamespaceNames.extractNamespace("contains?"))
        assertNull(PhelNamespaceNames.extractNamespace("/"), "the division function")
    }

    @Test
    fun `core and the interop prefix are never required`() {
        for (qualifier in listOf(null, "core", "php")) assertTrue(PhelNamespaceNames.isNeverRequired(qualifier), qualifier)
        assertFalse(PhelNamespaceNames.isNeverRequired("string"))
    }

    @Test
    fun `the last part of a namespace, with either separator`() {
        val expected = mapOf(
            "phel.string" to "string",
            "phel-project\\utils" to "utils",
            "a\\b.c\\deep" to "deep",
            "utils" to "utils",
            "phel\\" to "",
            "\\test" to "test",
        )

        for ((namespace, last) in expected) {
            assertEquals(last, PhelNamespaceNames.extractShortNamespace(namespace), namespace)
        }
    }
}
