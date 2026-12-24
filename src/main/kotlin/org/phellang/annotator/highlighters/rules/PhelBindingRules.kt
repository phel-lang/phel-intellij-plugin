package org.phellang.annotator.highlighters.rules

import org.phellang.core.highlighting.PhelAnnotationConstants.FUNCTION_PARAMETER
import org.phellang.core.highlighting.PhelAnnotationConstants.VARIADIC_PARAMETER
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer

/** The `&` of `[a & rest]`. Outside a parameter vector it is an ordinary symbol. */
object VariadicMarkerRule : PhelHighlightRule {
    private const val VARIADIC_MARKER = "&"

    override fun decide(context: PhelSymbolContext): PhelHighlightDecision? {
        if (context.text != VARIADIC_MARKER) return null
        if (!PhelParameterAnalyzer.isInParameterVector(context.symbol)) return null

        return PhelHighlightDecision.Paint(VARIADIC_PARAMETER)
    }
}

/** Function parameters and let bindings, where they are bound and where they are used. */
object LocalBindingRule : PhelHighlightRule {
    override fun decide(context: PhelSymbolContext): PhelHighlightDecision? {
        if (!PhelSymbolAnalyzer.isLocalBindingOrReference(context.symbol)) return null

        return PhelHighlightDecision.Paint(FUNCTION_PARAMETER)
    }
}
