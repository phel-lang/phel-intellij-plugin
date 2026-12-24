package org.phellang.completion.infrastructure

import com.intellij.codeInsight.completion.CompletionResultSet
import org.phellang.indexing.PhelProjectSymbols
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelStandardLibraryNamespaces
import org.phellang.language.psi.files.PhelFile
import org.phellang.registry.PhelCompletionPriority
import org.phellang.indexing.PhelProjectSymbol
import org.phellang.registry.SymbolType

/** Offers the definitions of other project files, written with the qualifier they need in this one. */
object PhelProjectCompletionHelper {

    fun addProjectCompletions(result: CompletionResultSet, file: PhelFile) {
        val symbols = PhelProjectSymbols.of(file.project)

        val imported = addImportedSymbols(result, symbols, file)
        addUnimportedSymbols(result, symbols, file, imported)
    }

    /** From the namespaces the file requires. Returns those, normalized. */
    private fun addImportedSymbols(
        result: CompletionResultSet,
        project: PhelProjectSymbols,
        file: PhelFile,
    ): Set<String> {
        val handled = mutableSetOf<String>()

        for (import in PhelNamespaceUtils.extractImports(file)) {
            val namespace = PhelNamespaceNames.normalizeNamespace(import.fullNamespace)
            if (!handled.add(namespace)) continue
            // The registry offers these, under this alias too.
            if (PhelStandardLibraryNamespaces.isStandardLibrary(namespace)) continue

            val qualifier = requiredQualifier(file, namespace)
            for (symbol in project.symbolsInNamespace(namespace)) addCompletion(result, symbol, "$qualifier/${symbol.name}")
        }

        return handled
    }

    /** From the namespaces the file does not require: accepting one adds the require. */
    private fun addUnimportedSymbols(
        result: CompletionResultSet,
        project: PhelProjectSymbols,
        file: PhelFile,
        handled: Set<String>,
    ) {
        val ownNamespace = PhelNamespaceForm.fileNamespace(file)?.let(PhelNamespaceNames::normalizeNamespace)
        // Completion works on a copy of the edited file, and a copy has no virtual file.
        val ownFile = file.originalFile.virtualFile

        for ((namespace, symbols) in project.byNamespace) {
            // These come from the registry. The index may hold a vendored copy.
            if (namespace in handled || PhelStandardLibraryNamespaces.isStandardLibrary(namespace)) continue

            // From the other files of the namespace, such as an `in-ns` one. The local completions offer those of this file.
            if (namespace == ownNamespace) {
                symbols.filter { it.file != ownFile }.forEach { addCompletion(result, it, it.name) }
                continue
            }

            val qualifier = unrequiredQualifier(file, namespace) ?: continue

            for (symbol in symbols) addCompletion(result, symbol, "$qualifier/${symbol.name}")
        }
    }

    /**
     * How a required [namespace] is written in front of a name: its alias, or its short name after a plain require,
     * while that still names it; else its full name, which always does. The compiler keeps the last alias of a name,
     * so a later require can take either one over.
     */
    private fun requiredQualifier(file: PhelFile, namespace: String): String {
        val shortName = PhelNamespaceNames.extractShortNamespace(namespace)

        return PhelNamespaceUtils.extractImports(file)
            .filter { PhelNamespaceNames.normalizeNamespace(it.fullNamespace) == namespace }
            .map { it.alias ?: shortName }
            .firstOrNull { PhelNamespaceUtils.normalizedNamespaceFor(file, it) == namespace }
            ?: namespace
    }

    /**
     * How a [namespace] that completion will require is written: by its short name, which a plain require makes its
     * alias. When that already means another namespace here, the require would re-point the file's existing calls, so
     * it gets an alias of its own (`app-util` for `app.util`). Null when even that is taken.
     */
    private fun unrequiredQualifier(file: PhelFile, namespace: String): String? {
        val shortName = PhelNamespaceNames.extractShortNamespace(namespace)
        if (PhelNamespaceUtils.normalizedNamespaceFor(file, shortName) == null) return shortName

        return namespace.replace('.', '-').takeIf { PhelNamespaceUtils.normalizedNamespaceFor(file, it) == null }
    }

    private fun addCompletion(result: CompletionResultSet, symbol: PhelProjectSymbol, displayName: String) {
        PhelCompletionUtils.addRankedCompletionWithNamespace(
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
