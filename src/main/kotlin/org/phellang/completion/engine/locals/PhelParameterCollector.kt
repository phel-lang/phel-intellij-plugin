package org.phellang.completion.engine.locals

import com.intellij.icons.AllIcons
import com.intellij.psi.PsiElement
import org.phellang.completion.infrastructure.PhelLocalSymbolKind
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer
import org.phellang.language.psi.analysis.PhelParameterAnalyzer

/** Offers the parameters of the function being edited. */
internal object PhelParameterCollector {

    val ICON = AllIcons.Nodes.Parameter

    fun collect(position: PsiElement, sink: PhelLocalSymbolSink) {
        for (form in PhelEnclosingForms.from(position)) {
            // Read through the destructuring analyzer, which walks active forms only: a `#_`-discarded
            // parameter is still in the tree but is not bound, so offering it would complete a name that
            // does not exist at runtime. A destructured parameter (`[{n :name}]`) offers `n`.
            PhelParameterAnalyzer.parameterVectorsAround(position, form.list)
                .flatMap(PhelDestructuringAnalyzer::parameterNames)
                .forEach { sink.addScopedSymbol(it, PhelLocalSymbolKind.FUNCTION_PARAMETER, ICON) }

            // The search stops at a `defn` or a `fn`, even one without a parameter vector, so an
            // enclosing function's parameters never leak into it. A method or a `letfn` function lets
            // the ones of the function it is in through.
            if (form.head in PhelSpecialForms.FUNCTION_DEFINING) return
        }
    }
}
