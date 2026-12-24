package org.phellang.annotator.highlighters.rules

import org.phellang.core.highlighting.PhelAnnotationConstants.FUNCTION_PARAMETER
import org.phellang.core.highlighting.PhelAnnotationConstants.VARIADIC_PARAMETER
import org.phellang.language.psi.analysis.PhelLocals
import org.phellang.language.psi.analysis.PhelParameterAnalyzer

/** The `&` of `[a & rest]`. Outside a parameter vector it is an ordinary symbol. */
object VariadicMarkerRule : PhelHighlightRule {
    private const val VARIADIC_MARKER = "&"

    override fun decide(context: PhelSymbolContext): PhelHighlightDecision? {
        if (context.text != VARIADIC_MARKER) return null
        if (!PhelParameterAnalyzer.isInParameterVector(context.symbol)) return null

        return PhelHighlightDecision.Paint(VARIADIC_PARAMETER)
    }
}

/** A local, where it is introduced and where it is used. */
object LocalBindingRule : PhelHighlightRule {
    override fun decide(context: PhelSymbolContext): PhelHighlightDecision? {
        if (PhelLocals.of(context.symbol) == null) return null

        return PhelHighlightDecision.Paint(FUNCTION_PARAMETER)
    }
}
