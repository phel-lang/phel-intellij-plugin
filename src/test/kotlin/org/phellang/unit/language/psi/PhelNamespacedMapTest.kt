package org.phellang.unit.language.psi

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.phellang.language.psi.analysis.PhelNamespacedMap

class PhelNamespacedMapTest {

    @Test
    fun `a key without a namespace takes the one of the map`() {
        val expected = mapOf(
            ":a" to ":foo/a",
            ":bar/a" to ":bar/a",
            ":_/a" to ":a",
            "::a" to "::a",
            "a" to "foo/a",
            "bar/a" to "bar/a",
            "/" to "foo//",
        )

        assertEquals(expected, expected.keys.associateWith { PhelNamespacedMap.qualified(it, "foo") })
        assertEquals(":a", PhelNamespacedMap.qualified(":a", null))
    }
}
