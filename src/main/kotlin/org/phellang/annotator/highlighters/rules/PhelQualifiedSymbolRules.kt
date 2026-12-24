package org.phellang.annotator.highlighters.rules

import org.phellang.annotator.analyzers.PhelSymbolPositionAnalyzer
import org.phellang.annotator.validators.PhelFunctionReferenceValidator
import org.phellang.annotator.validators.PhelNamespaceValidator
import org.phellang.core.highlighting.PhelAnnotationConstants.NAMESPACE_SYMBOL

/** `ns/name` symbols: reported when the namespace or the name does not resolve, else coloured. */
object QualifiedSymbolRule : PhelHighlightRule {
    override fun decide(context: PhelSymbolContext): PhelHighlightDecision? {
        if (!isQualified(context.text)) return null

        val namespaceProblems = PhelNamespaceValidator.validateNamespace(context.symbol)
        if (namespaceProblems.isNotEmpty()) return PhelHighlightDecision.Report(namespaceProblems)

        val functionProblems = PhelFunctionReferenceValidator.validateFunctionReference(context.symbol)
        if (functionProblems.isNotEmpty()) return PhelHighlightDecision.Report(functionProblems)

        return PhelHighlightDecision.Paint(NAMESPACE_SYMBOL)
    }

    /** `/` alone is the division function. */
    private fun isQualified(text: String): Boolean =
        text.contains("/") && !text.startsWith("/") && !text.endsWith("/")
}

/** `my-ns\func`. Its namespace is not checked. */
object NamespacePrefixRule : PhelHighlightRule {
    override fun decide(context: PhelSymbolContext): PhelHighlightDecision? {
        if (!PhelSymbolPositionAnalyzer.hasNamespacePrefix(context.text)) return null

        return PhelHighlightDecision.Paint(NAMESPACE_SYMBOL)
    }
}
