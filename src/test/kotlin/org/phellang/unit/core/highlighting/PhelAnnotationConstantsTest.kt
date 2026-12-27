package org.phellang.unit.core.highlighting

import com.intellij.openapi.editor.DefaultLanguageHighlighterColors
import com.intellij.openapi.editor.colors.CodeInsightColors
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.phellang.core.highlighting.PhelAnnotationConstants

class PhelAnnotationConstantsTest {

    /** The color schemes of users store the names, so a renamed one loses what they have set. */
    @Test
    fun `the name and the default color of each key`() {
        val expected = mapOf(
            PhelAnnotationConstants.NAMESPACE_SYMBOL to ("PHEL_NAMESPACE_SYMBOL" to DefaultLanguageHighlighterColors.CLASS_REFERENCE),
            PhelAnnotationConstants.FUNCTION_NAME to ("PHEL_FUNCTION_NAME" to DefaultLanguageHighlighterColors.CONSTANT),
            PhelAnnotationConstants.ANONYMOUS_FUNCTION to ("PHEL_SHORT_FUNCTION" to DefaultLanguageHighlighterColors.FUNCTION_DECLARATION),
            PhelAnnotationConstants.PHP_INTEROP to ("PHEL_PHP_INTEROP" to DefaultLanguageHighlighterColors.NUMBER),
            PhelAnnotationConstants.FUNCTION_CALL to ("PHEL_FUNCTION_CALL" to DefaultLanguageHighlighterColors.KEYWORD),
            PhelAnnotationConstants.COMMENTED_OUT_FORM to ("PHEL_COMMENTED_OUT_FORM" to DefaultLanguageHighlighterColors.LINE_COMMENT),
            PhelAnnotationConstants.FUNCTION_PARAMETER to ("PHEL_FUNCTION_PARAMETER" to DefaultLanguageHighlighterColors.PARAMETER),
            PhelAnnotationConstants.REGULAR_SYMBOL to ("PHEL_REGULAR_SYMBOL" to DefaultLanguageHighlighterColors.LOCAL_VARIABLE),
            PhelAnnotationConstants.VARIADIC_PARAMETER to ("PHEL_VARIADIC_PARAMETER" to DefaultLanguageHighlighterColors.STATIC_FIELD),
            PhelAnnotationConstants.DEPRECATED_SYMBOL to ("PHEL_DEPRECATED_SYMBOL" to CodeInsightColors.DEPRECATED_ATTRIBUTES),
        )

        assertEquals(expected.values.toList(), expected.keys.map { it.externalName to it.fallbackAttributeKey })
    }
}
