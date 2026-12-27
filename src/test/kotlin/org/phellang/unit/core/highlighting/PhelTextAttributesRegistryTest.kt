package org.phellang.unit.core.highlighting

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.phellang.core.highlighting.PhelTextAttributesRegistry

/** The color schemes of users store these names, so a renamed one loses what they have set. */
class PhelTextAttributesRegistryTest {

    @Test
    fun `the names stay as they are`() {
        val expectedNames = mapOf(
            PhelTextAttributesRegistry.COMMENT to "PHEL_COMMENT",
            PhelTextAttributesRegistry.STRING to "PHEL_STRING",
            PhelTextAttributesRegistry.NUMBER to "PHEL_NUMBER",
            PhelTextAttributesRegistry.KEYWORD to "PHEL_SEMANTIC_KEYWORD",
            PhelTextAttributesRegistry.BOOLEAN to "PHEL_BOOLEAN",
            PhelTextAttributesRegistry.NIL_LITERAL to "PHEL_NIL",
            PhelTextAttributesRegistry.NAN_LITERAL to "PHEL_NAN",
            PhelTextAttributesRegistry.CHARACTER to "PHEL_CHARACTER",
            PhelTextAttributesRegistry.PARENTHESES to "PHEL_PARENTHESES",
            PhelTextAttributesRegistry.BRACKETS to "PHEL_BRACKETS",
            PhelTextAttributesRegistry.BRACES to "PHEL_BRACES",
            PhelTextAttributesRegistry.QUOTE to "PHEL_QUOTE",
            PhelTextAttributesRegistry.SYNTAX_QUOTE to "PHEL_SYNTAX_QUOTE",
            PhelTextAttributesRegistry.UNQUOTE to "PHEL_UNQUOTE",
            PhelTextAttributesRegistry.UNQUOTE_SPLICING to "PHEL_UNQUOTE_SPLICING",
            PhelTextAttributesRegistry.SYMBOL to "PHEL_SYMBOL",
            PhelTextAttributesRegistry.METADATA to "PHEL_METADATA",
            PhelTextAttributesRegistry.DOT_OPERATOR to "PHEL_DOT",
            PhelTextAttributesRegistry.TAG to "PHEL_TAG",
            PhelTextAttributesRegistry.BAD_CHARACTER to "PHEL_BAD_CHARACTER"
        )

        expectedNames.forEach { (attribute, expectedName) ->
            assertEquals(expectedName, attribute.externalName, "Attribute should have expected name")
        }
    }
}
