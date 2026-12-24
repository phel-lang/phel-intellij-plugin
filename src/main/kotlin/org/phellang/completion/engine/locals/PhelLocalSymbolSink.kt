package org.phellang.completion.engine.locals

import com.intellij.codeInsight.completion.CompletionResultSet
import org.phellang.completion.infrastructure.PhelCompletionUtils
import org.phellang.completion.infrastructure.PhelLocalSymbolKind
import org.phellang.registry.PhelCompletionPriority
import javax.swing.Icon

/** Keeps the first offer of each name. Collectors run innermost scope first, so an inner binding hides an outer one. */
internal class PhelLocalSymbolSink(private val result: CompletionResultSet) {

    private val added = HashSet<String>()

    fun addScopedSymbol(name: String, kind: PhelLocalSymbolKind, icon: Icon?) {
        if (!claim(name)) return

        PhelCompletionUtils.addLocalSymbolCompletion(result, name, kind, icon)
    }

    fun addFileDefinition(name: String, description: String, priority: PhelCompletionPriority) {
        if (!claim(name)) return

        PhelCompletionUtils.addRankedCompletion(result, name, "", description, priority)
    }

    private fun claim(name: String): Boolean = name.isNotBlank() && added.add(name)
}
