package org.phellang.unit.refactoring

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.phellang.refactoring.PhelNamesValidator

/** What Rename takes as a name, and what the spell checker leaves alone as a word of the language. */
class PhelNamesValidatorTest {

    private val validator = PhelNamesValidator()

    @Test
    fun `what can be a name`() {
        val names = listOf(
            "foo", "foo-bar", "foo_bar", "nil?", "set!", "+", "-", "*", "=", "<=",
            "%", "%1", ".method", ".-field", "\\DateTimeImmutable",
        )

        assertEquals(names, names.filter { validator.isIdentifier(it, null) })
    }

    @Test
    fun `what the lexer reads as something else is no name`() {
        val texts = listOf("", "1foo", ":foo", "'foo", "`foo", "~foo", "@foo", "#foo", "foo bar", "(foo)")

        assertEquals(emptyList<String>(), texts.filter { validator.isIdentifier(it, null) })
    }

    @Test
    fun `special forms and literals are keywords`() {
        val words = listOf(
            "def", "defn", "ns", "defstruct*", "definterface*", "defexception*", "defonce", "defenum", "defprotocol",
            "defrecord", "deftype", "defmulti", "deftest", "if-let", "when-let", "case", "cond", "for", "foreach", "binding",
            "true", "false", "nil",
        )

        assertEquals(words, (words + "foo").filter { validator.isKeyword(it, null) })
    }
}
