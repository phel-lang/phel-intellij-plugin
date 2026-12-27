package org.phellang.unit.language.psi

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.phellang.language.psi.PhelDefinitionKind

class PhelDefinitionKindTest {

    @Test
    fun `the noun for each keyword that defines a name`() {
        val expected = mapOf(
            "variable" to setOf("def", "def-", "defonce"),
            "function" to setOf("defn", "defn-", "deftrace"),
            "macro" to setOf("defmacro", "defmacro-"),
            "struct" to setOf("defstruct", "defstruct*"),
            "interface" to setOf("definterface", "definterface*"),
            "exception" to setOf("defexception", "defexception*"),
            "enum" to setOf("defenum"),
            "protocol" to setOf("defprotocol"),
            "record" to setOf("defrecord"),
            "type" to setOf("deftype"),
            "multimethod" to setOf("defmulti"),
            "test" to setOf("deftest", "defspec"),
            "benchmark" to setOf("defbench"),
            "declaration" to setOf("declare"),
        )

        assertEquals(expected.values.flatten().toSet(), PhelDefinitionKind.coveredKeywords)
        for ((noun, keywords) in expected) {
            for (keyword in keywords) assertEquals(noun, PhelDefinitionKind.fromKeyword(keyword)?.noun, keyword)
        }
    }

    @Test
    fun `a keyword counts behind the alias of its namespace`() {
        assertEquals(PhelDefinitionKind.TEST, PhelDefinitionKind.fromKeyword("t/deftest"))
    }

    /** `ns` declares a name, but none that a program uses. */
    @Test
    fun `what defines no name has no kind`() {
        for (keyword in listOf(null, "", "let", "fn", "ns")) assertNull(PhelDefinitionKind.fromKeyword(keyword), keyword)
    }
}
