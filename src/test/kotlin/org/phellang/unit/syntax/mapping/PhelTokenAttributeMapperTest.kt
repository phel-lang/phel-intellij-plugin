package org.phellang.unit.syntax.mapping

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.phellang.core.highlighting.PhelTextAttributesRegistry
import org.phellang.syntax.mapping.PhelTokenAttributeMapper
import org.phellang.syntax.classification.PhelTokenClassifier.TokenCategory

class PhelTokenAttributeMapperTest {

    @ParameterizedTest
    @EnumSource(TokenCategory::class)
    fun `getTextAttributes should return non-null arrays for all categories`(category: TokenCategory) {
        val attributes = PhelTokenAttributeMapper.getTextAttributes(category)

        assertNotNull(attributes, "Attributes array should not be null for category: $category")

        if (category == TokenCategory.UNKNOWN) {
            assertEquals(0, attributes.size, "UNKNOWN category should have empty attributes")
        } else {
            assertTrue(attributes.isNotEmpty(), "Non-UNKNOWN category should have attributes: $category")
            attributes.forEach { attribute ->
                assertNotNull(attribute, "Individual attribute should not be null in category: $category")
            }
        }
    }

    @Test
    fun `getTextAttributes should return correct attributes for each category`() {
        val expectedMappings = mapOf(
            TokenCategory.COMMENT to arrayOf(PhelTextAttributesRegistry.COMMENT),
            TokenCategory.STRING to arrayOf(PhelTextAttributesRegistry.STRING),
            TokenCategory.NUMBER to arrayOf(PhelTextAttributesRegistry.NUMBER),
            TokenCategory.BOOLEAN to arrayOf(PhelTextAttributesRegistry.BOOLEAN),
            TokenCategory.NIL to arrayOf(PhelTextAttributesRegistry.NIL_LITERAL),
            TokenCategory.NAN to arrayOf(PhelTextAttributesRegistry.NAN_LITERAL),
            TokenCategory.CHARACTER to arrayOf(PhelTextAttributesRegistry.CHARACTER),
            TokenCategory.PARENTHESES to arrayOf(PhelTextAttributesRegistry.PARENTHESES),
            TokenCategory.BRACKETS to arrayOf(PhelTextAttributesRegistry.BRACKETS),
            TokenCategory.BRACES to arrayOf(PhelTextAttributesRegistry.BRACES),
            TokenCategory.QUOTE to arrayOf(PhelTextAttributesRegistry.QUOTE),
            TokenCategory.SYNTAX_QUOTE to arrayOf(PhelTextAttributesRegistry.SYNTAX_QUOTE),
            TokenCategory.UNQUOTE to arrayOf(PhelTextAttributesRegistry.UNQUOTE),
            TokenCategory.UNQUOTE_SPLICING to arrayOf(PhelTextAttributesRegistry.UNQUOTE_SPLICING),
            TokenCategory.KEYWORD to arrayOf(PhelTextAttributesRegistry.KEYWORD),
            TokenCategory.METADATA to arrayOf(PhelTextAttributesRegistry.METADATA),
            TokenCategory.DOT_OPERATOR to arrayOf(PhelTextAttributesRegistry.DOT_OPERATOR),
            TokenCategory.SYMBOL to arrayOf(PhelTextAttributesRegistry.SYMBOL),
            TokenCategory.REGEX to arrayOf(PhelTextAttributesRegistry.STRING),
            TokenCategory.DEREF to arrayOf(PhelTextAttributesRegistry.QUOTE),
            TokenCategory.BAD_CHARACTER to arrayOf(PhelTextAttributesRegistry.BAD_CHARACTER)
        )

        expectedMappings.forEach { (category, expectedAttributes) ->
            val actualAttributes = PhelTokenAttributeMapper.getTextAttributes(category)
            assertArrayEquals(expectedAttributes, actualAttributes, "Mapping should be correct for category: $category")
        }
    }

    @Test
    fun `attribute arrays should be immutable references`() {
        val category = TokenCategory.COMMENT
        val firstArray = PhelTokenAttributeMapper.getTextAttributes(category)
        val secondArray = PhelTokenAttributeMapper.getTextAttributes(category)

        // Arrays should be the same reference (for performance)
        assertSame(firstArray, secondArray, "Should return same array reference for performance")
    }
}
