package org.phellang.completion.engine.locals

import com.intellij.icons.AllIcons
import com.intellij.psi.PsiElement
import org.phellang.completion.infrastructure.PhelLocalSymbolKind
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelParameterAnalyzer

/** Offers the parameters of the functions around the caret, the innermost first: a closure sees the outer ones. */
internal object PhelParameterCollector {

    val ICON = AllIcons.Nodes.Parameter

    fun collect(position: PsiElement, sink: PhelLocalSymbolSink) {
        for (list in PhelFormWalker.enclosingLists(position)) {
            // A destructured parameter such as `[{n :name}]` offers `n`.
            PhelParameterAnalyzer.parameterVectorsAround(position, list)
                .flatMap(PhelDestructuringAnalyzer::parameterNames)
                .forEach { sink.addScopedSymbol(it, PhelLocalSymbolKind.FUNCTION_PARAMETER, ICON) }
        }
    }
}
