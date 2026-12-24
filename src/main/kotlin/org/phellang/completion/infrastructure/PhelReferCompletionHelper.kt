package org.phellang.completion.infrastructure

import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.completion.PrioritizedLookupElement
import com.intellij.codeInsight.lookup.LookupElementBuilder
import org.phellang.registry.PhelFunctionRegistry
import org.phellang.indexing.PhelProjectSymbolIndex
import org.phellang.language.infrastructure.PhelIcons
import org.phellang.language.psi.PhelStandardLibraryNamespaces
import org.phellang.language.psi.files.PhelFile
import org.phellang.registry.PhelCompletionPriority

object PhelReferCompletionHelper {
    fun addReferCompletions(
        result: CompletionResultSet,
        namespaceText: String,
        file: PhelFile?,
        alreadyReferred: Set<String> = emptySet()
    ) {
        // Null for `app.string` of a project: it offers its own names, not those of `phel.string`.
        val registryNamespace = PhelStandardLibraryNamespaces.registryNamespaceOf(namespaceText)
        if (registryNamespace != null) {
            addStandardLibraryCompletions(result, registryNamespace, alreadyReferred)
        }

        if (file != null) {
            addProjectSymbolCompletions(result, namespaceText, file, alreadyReferred)
        }
    }

    private fun addStandardLibraryCompletions(
        result: CompletionResultSet,
        registryNamespace: String,
        alreadyReferred: Set<String>
    ) {
        val functions = PhelFunctionRegistry.getFunctionsIn(registryNamespace)

        for (function in functions) {
            val functionName = function.name.substringAfter("/")

            if (functionName in alreadyReferred) {
                continue
            }

            val element = LookupElementBuilder.create(functionName)
                .withIcon(PhelIcons.FILE)
                .withTypeText(function.signature)
                .withTailText(" ${function.completion.tailText}", true)

            result.addElement(
                PrioritizedLookupElement.withPriority(element, PhelCompletionPriority.REFER_COMPLETIONS.value)
            )
        }
    }

    private fun addProjectSymbolCompletions(
        result: CompletionResultSet,
        namespace: String,
        file: PhelFile,
        alreadyReferred: Set<String>
    ) {
        val index = PhelProjectSymbolIndex.getInstance(file.project)
        val symbols = index.symbolsInNamespace(namespace)

        for (symbol in symbols) {
            if (symbol.file.path == file.virtualFile?.path) {
                continue
            }

            if (symbol.name in alreadyReferred) {
                continue
            }

            val element = LookupElementBuilder.create(symbol.name)
                .withIcon(PhelIcons.FILE)
                .withTypeText(symbol.signature)
                .withTailText(" - ${symbol.type.name.lowercase()}", true)

            result.addElement(
                PrioritizedLookupElement.withPriority(element, PhelCompletionPriority.PROJECT_SYMBOLS.value)
            )
        }
    }
}
