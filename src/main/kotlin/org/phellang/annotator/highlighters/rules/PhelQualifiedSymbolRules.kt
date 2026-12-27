package org.phellang.annotator.highlighters.rules

import org.phellang.annotator.analyzers.PhelSymbolPositionAnalyzer
import org.phellang.annotator.validators.PhelFunctionReferenceValidator
import org.phellang.annotator.validators.PhelNamespaceValidator
import org.phellang.core.highlighting.PhelAnnotationConstants.NAMESPACE_SYMBOL
import org.phellang.language.psi.utils.PhelQualifiedNames

/** `ns/name` symbols: reported when the namespace or the name does not resolve, else coloured. */
object QualifiedSymbolRule : PhelHighlightRule {
    override fun decide(context: PhelSymbolContext): PhelHighlightDecision? {
        if (PhelQualifiedNames.nameStart(context.text) == 0) return null

        val namespaceProblems = PhelNamespaceValidator.validateNamespace(context.symbol)
        if (namespaceProblems.isNotEmpty()) return PhelHighlightDecision.Report(namespaceProblems)

        val functionProblems = PhelFunctionReferenceValidator.validateFunctionReference(context.symbol)
        if (functionProblems.isNotEmpty()) return PhelHighlightDecision.Report(functionProblems)

        return PhelHighlightDecision.Paint(NAMESPACE_SYMBOL)
    }
}

/** `my-ns\func`. Its namespace is not checked. */
object NamespacePrefixRule : PhelHighlightRule {
    override fun decide(context: PhelSymbolContext): PhelHighlightDecision? {
        if (!PhelSymbolPositionAnalyzer.hasNamespacePrefix(context.text)) return null

        return PhelHighlightDecision.Paint(NAMESPACE_SYMBOL)
    }
}
