package org.phellang.core.highlighting

import com.intellij.openapi.editor.DefaultLanguageHighlighterColors
import com.intellij.openapi.editor.HighlighterColors
import com.intellij.openapi.editor.colors.TextAttributesKey

object PhelTextAttributesRegistry {

    val COMMENT: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_COMMENT", DefaultLanguageHighlighterColors.LINE_COMMENT)

    val STRING: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_STRING", DefaultLanguageHighlighterColors.STRING)

    val NUMBER: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_NUMBER", DefaultLanguageHighlighterColors.NUMBER)

    /** Color schemes that users have changed hold the name of this key, so it stays. */
    val KEYWORD: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_SEMANTIC_KEYWORD", DefaultLanguageHighlighterColors.INSTANCE_FIELD)

    val BOOLEAN: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_BOOLEAN", DefaultLanguageHighlighterColors.KEYWORD)

    val NIL_LITERAL: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_NIL", DefaultLanguageHighlighterColors.CONSTANT)

    val NAN_LITERAL: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_NAN", DefaultLanguageHighlighterColors.CONSTANT)

    val CHARACTER: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_CHARACTER", DefaultLanguageHighlighterColors.STRING)

    val PARENTHESES: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_PARENTHESES", DefaultLanguageHighlighterColors.PARENTHESES)

    val BRACKETS: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_BRACKETS", DefaultLanguageHighlighterColors.BRACKETS)

    val BRACES: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_BRACES", DefaultLanguageHighlighterColors.BRACES)

    val QUOTE: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_QUOTE", DefaultLanguageHighlighterColors.METADATA)

    val SYNTAX_QUOTE: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_SYNTAX_QUOTE", DefaultLanguageHighlighterColors.METADATA)

    val UNQUOTE: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_UNQUOTE", DefaultLanguageHighlighterColors.METADATA)

    val UNQUOTE_SPLICING: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_UNQUOTE_SPLICING", DefaultLanguageHighlighterColors.METADATA
    )

    val SYMBOL: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_SYMBOL", DefaultLanguageHighlighterColors.IDENTIFIER)

    val METADATA: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_METADATA", DefaultLanguageHighlighterColors.METADATA)

    val DOT_OPERATOR: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_DOT", DefaultLanguageHighlighterColors.DOT)

    val TAG: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_TAG", DefaultLanguageHighlighterColors.METADATA)

    val BAD_CHARACTER: TextAttributesKey =
        TextAttributesKey.createTextAttributesKey("PHEL_BAD_CHARACTER", HighlighterColors.BAD_CHARACTER)
}
