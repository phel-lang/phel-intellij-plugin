package org.phellang.core.highlighting

import com.intellij.openapi.editor.DefaultLanguageHighlighterColors
import com.intellij.openapi.editor.colors.CodeInsightColors
import com.intellij.openapi.editor.colors.TextAttributesKey

object PhelAnnotationConstants {

    /** `string/join`, `my-ns\func` */
    val NAMESPACE_SYMBOL: TextAttributesKey by lazy {
        TextAttributesKey.createTextAttributesKey(
            "PHEL_NAMESPACE_SYMBOL", DefaultLanguageHighlighterColors.CLASS_REFERENCE
        )
    }

    /** The name in call position, unless a `:refer` brings it in: that one gets [FUNCTION_CALL]. */
    val FUNCTION_NAME: TextAttributesKey by lazy {
        TextAttributesKey.createTextAttributesKey(
            "PHEL_FUNCTION_NAME", DefaultLanguageHighlighterColors.CONSTANT
        )
    }

    /** `#(+ %1 %2)`. The key PHEL_SHORT_FUNCTION is saved in the color settings of users: do not rename it. */
    val ANONYMOUS_FUNCTION: TextAttributesKey by lazy {
        TextAttributesKey.createTextAttributesKey(
            "PHEL_SHORT_FUNCTION", DefaultLanguageHighlighterColors.FUNCTION_DECLARATION
        )
    }

    /** `php/array`, `.method`, `Class/CONST` */
    val PHP_INTEROP: TextAttributesKey by lazy {
        TextAttributesKey.createTextAttributesKey(
            "PHEL_PHP_INTEROP", DefaultLanguageHighlighterColors.NUMBER
        )
    }

    /** Core functions, macros and special forms anywhere, and `:refer`'d names in call position. */
    val FUNCTION_CALL: TextAttributesKey by lazy {
        TextAttributesKey.createTextAttributesKey(
            "PHEL_FUNCTION_CALL", DefaultLanguageHighlighterColors.KEYWORD
        )
    }

    /** The form after `#_` */
    val COMMENTED_OUT_FORM: TextAttributesKey by lazy {
        TextAttributesKey.createTextAttributesKey(
            "PHEL_COMMENTED_OUT_FORM", DefaultLanguageHighlighterColors.LINE_COMMENT
        )
    }

    val FUNCTION_PARAMETER: TextAttributesKey by lazy {
        TextAttributesKey.createTextAttributesKey(
            "PHEL_FUNCTION_PARAMETER", DefaultLanguageHighlighterColors.PARAMETER
        )
    }

    val KEYWORD: TextAttributesKey by lazy {
        TextAttributesKey.createTextAttributesKey(
            "PHEL_SEMANTIC_KEYWORD", DefaultLanguageHighlighterColors.INSTANCE_FIELD
        )
    }

    val REGULAR_SYMBOL: TextAttributesKey by lazy {
        TextAttributesKey.createTextAttributesKey(
            "PHEL_REGULAR_SYMBOL", DefaultLanguageHighlighterColors.LOCAL_VARIABLE
        )
    }

    /** The `&` of `[a & rest]` */
    val VARIADIC_PARAMETER: TextAttributesKey by lazy {
        TextAttributesKey.createTextAttributesKey(
            "PHEL_VARIADIC_PARAMETER", DefaultLanguageHighlighterColors.STATIC_FIELD
        )
    }

    val DEPRECATED_SYMBOL: TextAttributesKey by lazy {
        TextAttributesKey.createTextAttributesKey(
            "PHEL_DEPRECATED_SYMBOL", CodeInsightColors.DEPRECATED_ATTRIBUTES
        )
    }
}
