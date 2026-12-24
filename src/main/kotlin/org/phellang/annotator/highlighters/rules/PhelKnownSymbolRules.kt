package org.phellang.annotator.highlighters.rules

import org.phellang.core.highlighting.PhelAnnotationConstants.DEPRECATED_SYMBOL
import org.phellang.core.highlighting.PhelAnnotationConstants.FUNCTION_CALL
import org.phellang.language.psi.PhelStandardLibraryFunctions
import org.phellang.registry.PhelCompletionPriority
import org.phellang.registry.PhelFunctionRegistry

/** Standard library and PHP functions the registry marks deprecated. Applies strikethrough. */
object DeprecatedSymbolRule : PhelHighlightRule {
    override fun decide(context: PhelSymbolContext): PhelHighlightDecision? {
        if (PhelStandardLibraryFunctions.namedBy(context.symbol)?.isDeprecated != true) return null

        return PhelHighlightDecision.Paint(DEPRECATED_SYMBOL)
    }
}

/** Anything the language layer recognises as a built-in form, macro, or core/collection function. */
object KnownFormRule : PhelHighlightRule {
    private val PRIORITIES = listOf(
        PhelCompletionPriority.SPECIAL_FORMS,
        PhelCompletionPriority.CONTROL_FLOW,
        PhelCompletionPriority.CORE_FUNCTIONS,
        PhelCompletionPriority.COLLECTION_FUNCTIONS,
        PhelCompletionPriority.MACROS,
    )

    override fun decide(context: PhelSymbolContext): PhelHighlightDecision? {
        if (PRIORITIES.none { PhelFunctionRegistry.hasFunctionWithName(it, context.text) }) return null

        return PhelHighlightDecision.Paint(FUNCTION_CALL)
    }
}
