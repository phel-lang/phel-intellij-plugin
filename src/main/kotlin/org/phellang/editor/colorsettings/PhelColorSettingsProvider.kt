package org.phellang.editor.colorsettings

import com.intellij.openapi.options.colors.AttributesDescriptor
import org.phellang.core.highlighting.PhelAnnotationConstants
import org.phellang.core.highlighting.PhelTextAttributesRegistry

class PhelColorSettingsProvider {

    fun getAttributeDescriptors(): Array<AttributesDescriptor> {
        return arrayOf(
            AttributesDescriptor("Comments", PhelTextAttributesRegistry.COMMENT),
            AttributesDescriptor("Strings", PhelTextAttributesRegistry.STRING),
            AttributesDescriptor("Numbers", PhelTextAttributesRegistry.NUMBER),
            AttributesDescriptor("Booleans", PhelTextAttributesRegistry.BOOLEAN),
            AttributesDescriptor("Nil", PhelTextAttributesRegistry.NIL_LITERAL),
            AttributesDescriptor("NAN", PhelTextAttributesRegistry.NAN_LITERAL),
            AttributesDescriptor("Characters", PhelTextAttributesRegistry.CHARACTER),

            AttributesDescriptor("Parentheses", PhelTextAttributesRegistry.PARENTHESES),
            AttributesDescriptor("Brackets", PhelTextAttributesRegistry.BRACKETS),
            AttributesDescriptor("Braces", PhelTextAttributesRegistry.BRACES),

            AttributesDescriptor("Quote", PhelTextAttributesRegistry.QUOTE),
            AttributesDescriptor("Syntax quote", PhelTextAttributesRegistry.SYNTAX_QUOTE),
            AttributesDescriptor("Unquote", PhelTextAttributesRegistry.UNQUOTE),
            AttributesDescriptor("Unquote splicing", PhelTextAttributesRegistry.UNQUOTE_SPLICING),
            AttributesDescriptor("Metadata", PhelTextAttributesRegistry.METADATA),

            AttributesDescriptor("Function names (in call position)", PhelAnnotationConstants.FUNCTION_NAME),
            AttributesDescriptor("Function calls", PhelAnnotationConstants.FUNCTION_CALL),
            AttributesDescriptor("Function parameters", PhelAnnotationConstants.FUNCTION_PARAMETER),
            AttributesDescriptor("Variadic parameters (&)", PhelAnnotationConstants.VARIADIC_PARAMETER),
            AttributesDescriptor("PHP interop", PhelAnnotationConstants.PHP_INTEROP),
            AttributesDescriptor("Namespace symbols", PhelAnnotationConstants.NAMESPACE_SYMBOL),
            AttributesDescriptor("Anonymous function shorthand", PhelAnnotationConstants.ANONYMOUS_FUNCTION),
            AttributesDescriptor("Commented out forms", PhelAnnotationConstants.COMMENTED_OUT_FORM),
            AttributesDescriptor("Regular symbols", PhelAnnotationConstants.REGULAR_SYMBOL),
            AttributesDescriptor("Keywords (semantic)", PhelAnnotationConstants.KEYWORD),
            AttributesDescriptor("Deprecated symbols", PhelAnnotationConstants.DEPRECATED_SYMBOL),

            AttributesDescriptor("Symbols", PhelTextAttributesRegistry.SYMBOL),
            AttributesDescriptor("Dot operator", PhelTextAttributesRegistry.DOT_OPERATOR),
            AttributesDescriptor("Tagged literal dispatch", PhelTextAttributesRegistry.TAG),
            AttributesDescriptor("Bad characters", PhelTextAttributesRegistry.BAD_CHARACTER),
        )
    }
}
