package org.phellang.annotator.highlighters.rules

import org.phellang.annotator.analyzers.PhelSymbolPositionAnalyzer
import org.phellang.core.highlighting.PhelAnnotationConstants.DEPRECATED_SYMBOL
import org.phellang.core.highlighting.PhelAnnotationConstants.FUNCTION_CALL
import org.phellang.core.highlighting.PhelAnnotationConstants.FUNCTION_NAME
import org.phellang.core.highlighting.PhelAnnotationConstants.REGULAR_SYMBOL
import org.phellang.language.psi.PhelStandardLibraryFunctions
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.registry.PhelCompletionPriority
import org.phellang.registry.PhelFunctionRegistry

/** A function of the file itself, which hides one of the standard library. */
object OwnFunctionRule : PhelHighlightRule {
    override fun decide(context: PhelSymbolContext): PhelHighlightDecision? {
        if (!PhelSymbolAnalyzer.isLocalFunctionReference(context.symbol)) return null
        val isCalled = PhelSymbolPositionAnalyzer.isInFunctionCallPosition(context.symbol)

        return PhelHighlightDecision.Paint(if (isCalled) FUNCTION_NAME else REGULAR_SYMBOL)
    }
}

object DeprecatedSymbolRule : PhelHighlightRule {
    override fun decide(context: PhelSymbolContext): PhelHighlightDecision? {
        if (PhelStandardLibraryFunctions.namedBy(context.symbol)?.isDeprecated != true) return null

        return PhelHighlightDecision.Paint(DEPRECATED_SYMBOL)
    }
}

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
