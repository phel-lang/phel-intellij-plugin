package org.phellang.unit.language.psi

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.phellang.language.psi.PhelDefinitionKind

class PhelDefinitionKindTest {

    @Test
    fun `every defining keyword maps to the noun navigation shows`() {
        val expected = mapOf(
            "def" to "variable",
            "def-" to "variable",
            "defn" to "function",
            "defn-" to "function",
            "defmacro" to "macro",
            "defmacro-" to "macro",
            "defstruct" to "struct",
            "definterface" to "interface",
            "defexception" to "exception",
            "declare" to "declaration",
        )

        expected.forEach { (keyword, noun) ->
            assertEquals(noun, PhelDefinitionKind.fromKeyword(keyword)?.noun, "keyword `$keyword`")
        }
    }

    @Test
    fun `the enum declares no keyword beyond that mapping`() {
        val declared = PhelDefinitionKind.entries.flatMap { it.keywords }.toSet()

        assertEquals(
            setOf(
                "def", "def-", "defonce", "defn", "defn-", "defmacro", "defmacro-",
                "defstruct", "defstruct*", "definterface", "definterface*",
                "defexception", "defexception*", "defenum", "defprotocol",
                "defrecord", "deftype", "defmulti", "deftest", "defspec",
                "defbench", "deftrace", "declare",
            ),
            declared,
        )
    }

    @Test
    fun `keyword lookup round-trips every constant`() {
        PhelDefinitionKind.entries.forEach { kind ->
            kind.keywords.forEach { keyword ->
                assertEquals(kind, PhelDefinitionKind.fromKeyword(keyword), "keyword `$keyword`")
            }
        }
    }

    @Test
    fun `keywords are not shared between kinds`() {
        val all = PhelDefinitionKind.entries.flatMap { it.keywords }

        assertEquals(all.size, all.toSet().size)
    }

    @Test
    fun `unknown, empty and null keywords resolve to nothing`() {
        assertNull(PhelDefinitionKind.fromKeyword(null))
        assertNull(PhelDefinitionKind.fromKeyword(""))
        assertNull(PhelDefinitionKind.fromKeyword("let"))
        assertNull(PhelDefinitionKind.fromKeyword("fn"))

        // `ns` declares a name but not a program symbol.
        assertNull(PhelDefinitionKind.fromKeyword("ns"))
    }
}
