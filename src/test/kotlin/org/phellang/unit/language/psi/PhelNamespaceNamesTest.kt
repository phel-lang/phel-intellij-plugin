package org.phellang.unit.language.psi

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.phellang.language.psi.PhelNamespaceNames

class PhelNamespaceNamesTest {

    /** `u/` is a name that is still being typed. */
    @Test
    fun `a name and the namespace in front of it`() {
        val expected = mapOf(
            "contains?" to (null to "contains?"),
            "str/join" to ("str" to "join"),
            "core\\str/upper-case" to ("core\\str" to "upper-case"),
            "schema.coercer/coerce" to ("schema.coercer" to "coerce"),
            "/" to (null to "/"),
            "c//" to ("c" to "/"),
            "a/b/c" to ("a" to "b/c"),
            "/symbol" to (null to "/symbol"),
            "u/" to ("u" to "u/"),
        )

        assertEquals(expected, expected.keys.associateWith {
            PhelNamespaceNames.extractNamespace(it) to it.substring(PhelNamespaceNames.nameStart(it))
        })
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
