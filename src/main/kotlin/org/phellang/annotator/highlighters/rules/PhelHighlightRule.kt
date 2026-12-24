package org.phellang.annotator.highlighters.rules

import com.intellij.openapi.editor.colors.TextAttributesKey
import org.phellang.annotator.validators.PhelValidationProblem
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

sealed interface PhelHighlightDecision {
    data class Paint(val attributes: TextAttributesKey) : PhelHighlightDecision

    /** Never empty. */
    data class Report(val problems: List<PhelValidationProblem>) : PhelHighlightDecision
}

/** One step of the chain in `PhelSymbolHighlighter`. Null passes the symbol on to the next rule. */
fun interface PhelHighlightRule {
    fun decide(context: PhelSymbolContext): PhelHighlightDecision?
}

class PhelSymbolContext(val symbol: PhelSymbol, val text: String) {
    val file: PhelFile? = symbol.containingFile as? PhelFile

    val usedClasses: Set<String> by lazy(LazyThreadSafetyMode.NONE) {
        file?.let { PhelNamespaceUtils.extractUsedClasses(it) } ?: emptySet()
    }
}
