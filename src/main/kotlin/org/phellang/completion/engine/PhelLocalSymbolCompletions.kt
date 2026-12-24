package org.phellang.completion.engine

import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.psi.PsiElement
import org.phellang.completion.engine.locals.PhelBindingCollector
import org.phellang.completion.engine.locals.PhelFileDefinitionCollector
import org.phellang.completion.engine.locals.PhelLocalSymbolSink
import org.phellang.completion.engine.locals.PhelParameterCollector

/** The names a file can use without a qualifier: parameters, bindings, and its own top-level definitions. */
object PhelLocalSymbolCompletions {

    /** Narrowest scope first: the sink keeps the first offer of a name, so a parameter hides a definition. */
    fun addLocalSymbols(result: CompletionResultSet, position: PsiElement) {
        val sink = PhelLocalSymbolSink(result)

        PhelParameterCollector.collect(position, sink)
        PhelBindingCollector.collect(position, sink)
        PhelFileDefinitionCollector.collect(position, sink)
    }
}
