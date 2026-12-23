package org.phellang.unit.language.psi

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.phellang.language.psi.PhelLiteralSyntax

/** Every literal here was run through the released Phel 1.0.0, which accepts or rejects it the same way. */
class PhelLiteralSyntaxTest {

    @ParameterizedTest
    @ValueSource(
        strings = [
            "0", "-1", "+1", "1_000", "-1_000", "42N", "1_000N", "0N", "1.5M", "3M", "1_0.5M", "1e3M", "1.", "-.5", "+.5",
            "1e3", "1.5e-3", "017", "0_7", "01_7", "-017", "0xFF", "0XFF", "0xF_F", "-0xff", "0b101", "0B1_1", "2r101",
            "-2r101", "16rFF", "16RFF", "36rZZ", "1/2", "-3/4", "0/5", "1_0/2", "08.5",
        ]
    )
    fun `a well-formed number has no problem`(text: String) {
        assertNull(PhelLiteralSyntax.numberProblem(text))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "08", "-08", "0_8", "09N", "1_", "1__0", "1_0.5", "1_0e3", "1abc", "1+", "1-2", "1.2.3", "1.5N", "1e", "1/2N",
            "0o17", "0xFFN", "0x_F", "0xG", "0b12", "00x1", "017N", "2r9", "1r0", "37r0", "1.5/2",
        ]
    )
    fun `a malformed number is reported as one`(text: String) {
        assertEquals("Invalid number: $text", PhelLiteralSyntax.numberProblem(text))
    }

    @ParameterizedTest
    @ValueSource(strings = ["1/0", "0/0", "5/0_0"])
    fun `a ratio over zero is reported`(text: String) {
        assertEquals("Invalid ratio $text: the denominator is zero", PhelLiteralSyntax.numberProblem(text))
    }

    @Test
    fun `an integer has the same value in every notation`() {
        val notations = listOf("255", "+255", "2_55", "255N", "0xFF", "0Xff", "0377", "0b1111_1111", "16rFF")

        assertEquals(setOf(255.toBigInteger()), notations.map(PhelLiteralSyntax::integerValue).toSet())
        assertEquals((-8).toBigInteger(), PhelLiteralSyntax.integerValue("-010"))
        assertNull(PhelLiteralSyntax.integerValue("1.0"))
        assertNull(PhelLiteralSyntax.integerValue("08"))
    }

    @ParameterizedTest
    @ValueSource(strings = [":a", "::a", ":a/b", "::a/b", ":a/b/c", ":a/b/", ":/", ":1", ":-", ":a:", ":::a", "::/a"])
    fun `a keyword with a name has no problem`(text: String) {
        assertNull(PhelLiteralSyntax.keywordProblem(text))
    }

    @ParameterizedTest
    @ValueSource(strings = [":", "::", ":a/", "::a/", ":/a", "::/"])
    fun `a keyword without a name is reported`(text: String) {
        assertEquals("Invalid keyword: $text has no name", PhelLiteralSyntax.keywordProblem(text))
    }

    @Test
    fun `an octal escape stops at the highest byte`() {
        assertNull(PhelLiteralSyntax.stringProblem("""\0 \12 \377 \\400 \8 \q""".quoted()))
        assertNull(PhelLiteralSyntax.characterProblem("""\o377"""))
        assertNull(PhelLiteralSyntax.characterProblem("""\o"""))
        assertNull(PhelLiteralSyntax.characterProblem("""\space"""))

        assertEquals(
            """Octal escape sequence out of range: \400 is above \377""",
            PhelLiteralSyntax.stringProblem("""a\400""".quoted()),
        )
        assertEquals(
            """Octal escape sequence out of range: \o400 is above \o377""",
            PhelLiteralSyntax.characterProblem("""\o400"""),
        )
    }

    @Test
    fun `a braced escape names a Unicode character`() {
        assertNull(PhelLiteralSyntax.stringProblem("""\u{41} \u{0010FFFF} \u0041 \uD83D\uDE00""".quoted()))

        for (escape in listOf("""\u{110000}""", """\u{D800}""", """\u{FFFFFFFFFF}""")) {
            assertEquals(
                "Invalid escape sequence $escape: not a Unicode character",
                PhelLiteralSyntax.stringProblem(escape.quoted()),
            )
        }
    }

    private fun String.quoted() = "\"$this\""
}
