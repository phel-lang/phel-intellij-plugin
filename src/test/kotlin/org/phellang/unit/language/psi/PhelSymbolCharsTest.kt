package org.phellang.unit.language.psi

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.phellang.language.PhelLexer
import org.phellang.language.psi.PhelSymbolChars
import org.phellang.language.psi.PhelTypes

/** Rename and completion judge a name by these characters, so they have to be those of the lexer. */
class PhelSymbolCharsTest {

    private val ascii = (' '..'~') + listOf('\n', '\r', '\t')

    /** A digit or a `:` starts a token of another kind. Who asks for the start of a name rules them out. */
    @Test
    fun `the first character of a name`() {
        for (char in ascii - ('0'..'9') - ':') {
            assertEquals(isName("${char}name"), PhelSymbolChars.isSymbolStart(char), "'$char'")
        }
    }

    /** `a"b` is one name for the lexer, but the completion popup must not take the quote of a string for a name. */
    @Test
    fun `the other characters of a name`() {
        for (char in ascii - '"') assertEquals(isName("na${char}me"), PhelSymbolChars.isSymbolPart(char), "'$char'")
        assertFalse(PhelSymbolChars.isSymbolPart('"'))
    }

    private fun isName(text: String): Boolean {
        val lexer = PhelLexer(null)
        lexer.reset(text, 0, text.length, PhelLexer.YYINITIAL)

        return lexer.advance() == PhelTypes.SYM && lexer.tokenEnd == text.length
    }
}
