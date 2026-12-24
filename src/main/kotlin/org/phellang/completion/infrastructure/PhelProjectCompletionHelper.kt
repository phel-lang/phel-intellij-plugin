package org.phellang.completion.infrastructure

import com.intellij.codeInsight.completion.CompletionResultSet
import org.phellang.indexing.PhelProjectSymbol
import org.phellang.indexing.PhelProjectSymbols
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelStandardLibraryNamespaces
import org.phellang.language.psi.files.PhelFile
import org.phellang.registry.PhelCompletionPriority
import org.phellang.registry.SymbolType

/** Offers the definitions of other project files, written with the qualifier they need in this one. */
object PhelProjectCompletionHelper {

    fun addProjectCompletions(result: CompletionResultSet, file: PhelFile) {
        val project = PhelProjectSymbols.of(file.project)
        val ownNamespace = PhelNamespaceForm.fileNamespace(file)?.let(PhelNamespaceNames::normalizeNamespace)
        val required = PhelNamespaceUtils.extractImports(file)
            .mapTo(LinkedHashSet()) { PhelNamespaceNames.normalizeNamespace(it.fullNamespace) }

        // The required ones come first in the list. Accepting a name from another one adds the require.
        for (namespace in required + project.byNamespace.keys) {
            // These come from the registry. The index may hold a vendored copy.
            if (PhelStandardLibraryNamespaces.isStandardLibrary(namespace)) continue

            val symbols = project.symbolsInNamespace(namespace)
            if (namespace == ownNamespace) {
                addOfOtherFiles(result, symbols, file)
                continue
            }

            val qualifier = PhelQualifiers.qualifierOf(namespace, file) ?: continue
            for (symbol in symbols) addCompletion(result, symbol, "$qualifier/${symbol.name}")
        }
    }

    /** The [symbols] of the file's own namespace that an `in-ns` file defines. The local completions offer the rest. */
    private fun addOfOtherFiles(result: CompletionResultSet, symbols: List<PhelProjectSymbol>, file: PhelFile) {
        // Completion works on a copy of the edited file, and a copy has no virtual file.
        val ownFile = file.originalFile.virtualFile

        symbols.filter { it.file != ownFile }.forEach { addCompletion(result, it, it.name) }
    }

    private fun addCompletion(result: CompletionResultSet, symbol: PhelProjectSymbol, displayName: String) {
        PhelCompletionUtils.addRankedCompletion(
            result,
            displayName,
            symbol.signature,
            symbol.type.description,
            PhelCompletionPriority.PROJECT_SYMBOLS,
            symbol.namespace,
        )
    }

    private val SymbolType.description: String
        get() = when (this) {
            SymbolType.FUNCTION -> "function"
            SymbolType.MACRO -> "macro"
            SymbolType.VALUE -> "value"
            SymbolType.STRUCT -> "struct"
            SymbolType.INTERFACE -> "interface"
            SymbolType.EXCEPTION -> "exception"
            SymbolType.ENUM -> "enum"
            SymbolType.PROTOCOL -> "protocol"
            SymbolType.RECORD -> "record"
            SymbolType.TYPE -> "type"
            SymbolType.MULTIMETHOD -> "multimethod"
        }
}
