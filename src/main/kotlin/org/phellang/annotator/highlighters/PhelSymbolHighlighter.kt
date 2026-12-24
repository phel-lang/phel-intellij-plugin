package org.phellang.annotator.highlighters

import com.intellij.lang.annotation.AnnotationHolder
import org.phellang.annotator.highlighters.rules.ConstructorClassArgumentRule
import org.phellang.annotator.highlighters.rules.DeprecatedSymbolRule
import org.phellang.annotator.highlighters.rules.FunctionCallPositionRule
import org.phellang.annotator.highlighters.rules.InteropShorthandRule
import org.phellang.annotator.highlighters.rules.KnownFormRule
import org.phellang.annotator.highlighters.rules.LocalBindingRule
import org.phellang.annotator.highlighters.rules.NamespacePrefixRule
import org.phellang.annotator.highlighters.rules.OwnFunctionRule
import org.phellang.annotator.highlighters.rules.PhelHighlightDecision
import org.phellang.annotator.highlighters.rules.PhelHighlightRule
import org.phellang.annotator.highlighters.rules.PhelSymbolContext
import org.phellang.annotator.highlighters.rules.PhpQualifiedRule
import org.phellang.annotator.highlighters.rules.QualifiedSymbolRule
import org.phellang.annotator.highlighters.rules.RegularSymbolRule
import org.phellang.annotator.highlighters.rules.TypeTagRule
import org.phellang.annotator.highlighters.rules.VariadicMarkerRule
import org.phellang.annotator.infrastructure.PhelAnnotationUtils
import org.phellang.language.psi.PhelSymbol

/**
 * Colours a symbol by the first rule of [RULES] that decides about it, so their order matters:
 *
 * - [TypeTagRule] comes first: `^map` is neither the `map` function nor a local called `map`.
 * - [LocalBindingRule] and [OwnFunctionRule] precede the rules for the standard library, whose names they can hide.
 */
object PhelSymbolHighlighter {

    private val RULES: List<PhelHighlightRule> = listOf(
        TypeTagRule,
        VariadicMarkerRule,
        LocalBindingRule,
        OwnFunctionRule,
        DeprecatedSymbolRule,
        KnownFormRule,
        PhpQualifiedRule,
        InteropShorthandRule,
        ConstructorClassArgumentRule,
        QualifiedSymbolRule,
        NamespacePrefixRule,
        FunctionCallPositionRule,
        RegularSymbolRule,
    )

    fun annotateSymbol(symbol: PhelSymbol, text: String, holder: AnnotationHolder) {
        val context = PhelSymbolContext(symbol, text)
        val decision = RULES.firstNotNullOfOrNull { it.decide(context) } ?: return

        apply(decision, symbol, holder)
    }

    private fun apply(decision: PhelHighlightDecision, symbol: PhelSymbol, holder: AnnotationHolder) {
        when (decision) {
            is PhelHighlightDecision.Paint ->
                PhelAnnotationUtils.createAnnotation(holder, symbol, decision.attributes)

            is PhelHighlightDecision.Report ->
                decision.problems.forEach { PhelAnnotationUtils.report(holder, symbol, it) }
        }
    }
}
