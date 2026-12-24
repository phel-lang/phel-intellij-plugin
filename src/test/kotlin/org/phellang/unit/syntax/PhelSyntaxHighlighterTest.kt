package org.phellang.unit.syntax

import com.intellij.psi.TokenType
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.phellang.syntax.PhelSyntaxHighlighter
import org.phellang.language.lexer.PhelLexerAdapter
import org.phellang.language.psi.PhelTypes
import org.phellang.core.highlighting.PhelTextAttributesRegistry

class PhelSyntaxHighlighterTest {
    @Test
    fun `getHighlightingLexer should return PhelLexerAdapter`() {
        val syntaxHighlighter = PhelSyntaxHighlighter()
        val lexer = syntaxHighlighter.highlightingLexer

        assertNotNull(lexer, "Lexer should not be null")
        assertTrue(lexer is PhelLexerAdapter, "Should return PhelLexerAdapter instance")
    }

    @Test
    fun `getTokenHighlights should return correct attributes for all token types`() {
        val syntaxHighlighter = PhelSyntaxHighlighter()

        val testCases = mapOf(
            // Comments
            PhelTypes.LINE_COMMENT to PhelTextAttributesRegistry.COMMENT,
            PhelTypes.FORM_COMMENT to PhelTextAttributesRegistry.COMMENT,

            // Literals
            PhelTypes.STRING to PhelTextAttributesRegistry.STRING,
            PhelTypes.NUMBER to PhelTextAttributesRegistry.NUMBER,
            PhelTypes.HEXNUM to PhelTextAttributesRegistry.NUMBER,
            PhelTypes.BINNUM to PhelTextAttributesRegistry.NUMBER,
            PhelTypes.OCTNUM to PhelTextAttributesRegistry.NUMBER,
            PhelTypes.BOOL to PhelTextAttributesRegistry.BOOLEAN,
            PhelTypes.NIL to PhelTextAttributesRegistry.NIL_LITERAL,
            PhelTypes.NAN to PhelTextAttributesRegistry.NAN_LITERAL,
            PhelTypes.CHAR to PhelTextAttributesRegistry.CHARACTER,

            // Delimiters
            PhelTypes.PAREN1 to PhelTextAttributesRegistry.PARENTHESES,
            PhelTypes.PAREN2 to PhelTextAttributesRegistry.PARENTHESES,
            PhelTypes.BRACKET1 to PhelTextAttributesRegistry.BRACKETS,
            PhelTypes.BRACKET2 to PhelTextAttributesRegistry.BRACKETS,
            PhelTypes.BRACE1 to PhelTextAttributesRegistry.BRACES,
            PhelTypes.BRACE2 to PhelTextAttributesRegistry.BRACES,

            // Quote and macro syntax
            PhelTypes.QUOTE to PhelTextAttributesRegistry.QUOTE,
            PhelTypes.SYNTAX_QUOTE to PhelTextAttributesRegistry.SYNTAX_QUOTE,
            PhelTypes.TILDE to PhelTextAttributesRegistry.UNQUOTE,
            PhelTypes.TILDE_AT to PhelTextAttributesRegistry.UNQUOTE_SPLICING,

            // Tagged literals
            PhelTypes.TAG to PhelTextAttributesRegistry.TAG,

            // Keywords
            PhelTypes.KEYWORD to PhelTextAttributesRegistry.KEYWORD,
            PhelTypes.KEYWORD_TOKEN to PhelTextAttributesRegistry.KEYWORD,
            PhelTypes.COLON to PhelTextAttributesRegistry.KEYWORD,
            PhelTypes.COLONCOLON to PhelTextAttributesRegistry.KEYWORD,

            // Metadata and operators
            PhelTypes.HAT to PhelTextAttributesRegistry.METADATA,
            PhelTypes.DOT to PhelTextAttributesRegistry.DOT_OPERATOR,
            PhelTypes.DOTDASH to PhelTextAttributesRegistry.DOT_OPERATOR,

            // Symbols
            PhelTypes.SYM to PhelTextAttributesRegistry.SYMBOL,

            // Bad characters
            TokenType.BAD_CHARACTER to PhelTextAttributesRegistry.BAD_CHARACTER
        )

        testCases.forEach { (tokenType, expectedAttribute) ->
            val attributes = syntaxHighlighter.getTokenHighlights(tokenType)

            assertNotNull(attributes, "Attributes should not be null for token: $tokenType")
            assertEquals(1, attributes.size, "Should have exactly one attribute for token: $tokenType")
            assertEquals(expectedAttribute, attributes[0], "Should have correct attribute for token: $tokenType")
        }
    }
}
