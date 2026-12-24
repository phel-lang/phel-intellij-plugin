package org.phellang.annotator.highlighters.rules

import org.phellang.annotator.analyzers.PhelSymbolPositionAnalyzer
import org.phellang.core.highlighting.PhelAnnotationConstants.FUNCTION_CALL
import org.phellang.core.highlighting.PhelAnnotationConstants.FUNCTION_NAME
import org.phellang.core.highlighting.PhelAnnotationConstants.REGULAR_SYMBOL
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.references.PhelDefinitionSearcher

/** An unqualified symbol in head position: a call when a `:refer` brings the name in, else a name of this namespace. */
object FunctionCallPositionRule : PhelHighlightRule {
    override fun decide(context: PhelSymbolContext): PhelHighlightDecision? {
        if (!PhelSymbolPositionAnalyzer.isInFunctionCallPosition(context.symbol)) return null

        val file = context.file
        val referred = file != null && PhelNamespaceUtils.isReferredSymbol(file, context.text) &&
            !PhelDefinitionSearcher.isOwnName(context.symbol)

        return PhelHighlightDecision.Paint(if (referred) FUNCTION_CALL else FUNCTION_NAME)
    }
}

/** The last rule of the chain: it decides about every symbol. */
object RegularSymbolRule : PhelHighlightRule {
    override fun decide(context: PhelSymbolContext): PhelHighlightDecision =
        PhelHighlightDecision.Paint(REGULAR_SYMBOL)
}
