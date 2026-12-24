package org.phellang.completion.infrastructure

import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.completion.PrioritizedLookupElement
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.icons.AllIcons
import org.phellang.completion.handlers.NamespacedInsertHandler
import org.phellang.registry.PhelCompletionPriority
import javax.swing.Icon

object PhelCompletionUtils {

    fun addLocalSymbolCompletion(result: CompletionResultSet, name: String, kind: PhelLocalSymbolKind, icon: Icon?) =
        addMatching(result, name, kind.priority) {
            withIcon(icon).withTailText(" ${kind.displayText}", true).withBoldness(true)
        }

    /** [namespace] is the one that a [name] with a qualifier needs a require of. */
    fun addRankedCompletion(
        result: CompletionResultSet,
        name: String,
        signature: String,
        description: String,
        priority: PhelCompletionPriority,
        namespace: String? = null,
    ) = addMatching(result, name, priority) {
        withIcon(AllIcons.Nodes.Method).withTailText(" $description", true).withTypeText(signature)
            .let { if ('/' in name) it.withInsertHandler(NamespacedInsertHandler(namespace)) else it }
    }

    /** Builds no element for the many names that do not match. The platform would drop each one afterwards. */
    private inline fun addMatching(
        result: CompletionResultSet,
        name: String,
        priority: PhelCompletionPriority,
        build: LookupElementBuilder.() -> LookupElementBuilder,
    ) {
        if (!result.prefixMatcher.prefixMatches(name)) return

        val element = LookupElementBuilder.create(name).build()
        result.addElement(PrioritizedLookupElement.withPriority(element, priority.value))
    }
}
