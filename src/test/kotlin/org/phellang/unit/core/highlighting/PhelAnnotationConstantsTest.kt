package org.phellang.unit.core.highlighting

import com.intellij.openapi.editor.DefaultLanguageHighlighterColors
import com.intellij.openapi.editor.colors.CodeInsightColors
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.phellang.core.highlighting.PhelAnnotationConstants

class PhelAnnotationConstantsTest {
    @Test
    fun `constants should have appropriate fallback colors`() {
        val expectedFallbacks = mapOf(
            PhelAnnotationConstants.NAMESPACE_SYMBOL to DefaultLanguageHighlighterColors.CLASS_REFERENCE,
            PhelAnnotationConstants.FUNCTION_NAME to DefaultLanguageHighlighterColors.CONSTANT,
            PhelAnnotationConstants.ANONYMOUS_FUNCTION to DefaultLanguageHighlighterColors.FUNCTION_DECLARATION,
            PhelAnnotationConstants.PHP_INTEROP to DefaultLanguageHighlighterColors.NUMBER,
            PhelAnnotationConstants.FUNCTION_CALL to DefaultLanguageHighlighterColors.KEYWORD,
            PhelAnnotationConstants.COMMENTED_OUT_FORM to DefaultLanguageHighlighterColors.LINE_COMMENT,
            PhelAnnotationConstants.FUNCTION_PARAMETER to DefaultLanguageHighlighterColors.PARAMETER,
            PhelAnnotationConstants.KEYWORD to DefaultLanguageHighlighterColors.INSTANCE_FIELD,
            PhelAnnotationConstants.REGULAR_SYMBOL to DefaultLanguageHighlighterColors.LOCAL_VARIABLE,
            PhelAnnotationConstants.VARIADIC_PARAMETER to DefaultLanguageHighlighterColors.STATIC_FIELD,
            PhelAnnotationConstants.DEPRECATED_SYMBOL to CodeInsightColors.DEPRECATED_ATTRIBUTES
        )

        expectedFallbacks.forEach { (constant, expectedFallback) ->
            assertEquals(
                expectedFallback,
                constant.fallbackAttributeKey,
                "Constant ${constant.externalName} should have correct fallback color"
            )
        }
    }

    @Test
    fun `constants should have meaningful names`() {
        val expectedNames = mapOf(
            PhelAnnotationConstants.NAMESPACE_SYMBOL to "PHEL_NAMESPACE_SYMBOL",
            PhelAnnotationConstants.FUNCTION_NAME to "PHEL_FUNCTION_NAME",
            PhelAnnotationConstants.ANONYMOUS_FUNCTION to "PHEL_SHORT_FUNCTION",
            PhelAnnotationConstants.PHP_INTEROP to "PHEL_PHP_INTEROP",
            PhelAnnotationConstants.FUNCTION_CALL to "PHEL_FUNCTION_CALL",
            PhelAnnotationConstants.COMMENTED_OUT_FORM to "PHEL_COMMENTED_OUT_FORM",
            PhelAnnotationConstants.FUNCTION_PARAMETER to "PHEL_FUNCTION_PARAMETER",
            PhelAnnotationConstants.KEYWORD to "PHEL_SEMANTIC_KEYWORD",
            PhelAnnotationConstants.REGULAR_SYMBOL to "PHEL_REGULAR_SYMBOL",
            PhelAnnotationConstants.VARIADIC_PARAMETER to "PHEL_VARIADIC_PARAMETER",
            PhelAnnotationConstants.DEPRECATED_SYMBOL to "PHEL_DEPRECATED_SYMBOL"
        )

        expectedNames.forEach { (constant, expectedName) ->
            assertEquals(
                expectedName, constant.externalName, "Constant should have expected external name"
            )
        }
    }
}
