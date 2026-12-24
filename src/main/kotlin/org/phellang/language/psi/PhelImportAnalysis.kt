package org.phellang.language.psi

import org.phellang.language.psi.files.PhelFile

object PhelImportAnalysis {

    /**
     * True when [currentSymbol] requires [namespace] again and adds neither an alias nor a referred name.
     * The first require is never the duplicate, and one that `#_` discards is no import.
     */
    fun isDuplicateImport(file: PhelFile, currentSymbol: PhelSymbol, namespace: String): Boolean {
        val nsDeclaration = PhelNamespaceForm.findNamespaceDeclaration(file) ?: return false
        val target = PhelNamespaceNames.normalizeNamespace(namespace)

        val specs = PhelNamespaceForm.findRequireForms(nsDeclaration)
            .flatMap(PhelRequireClauseAnalyzer::specsIn)
            .filter { PhelNamespaceNames.normalizeNamespace(it.namespace) == target }
        val current = specs.firstOrNull { it.namespaceSymbol === currentSymbol } ?: return false
        val earlier = specs.takeWhile { it !== current }

        return earlier.any { it.alias == current.alias } && earlier.flatMap(::namesReferredBy).containsAll(namesReferredBy(current))
    }

    private fun namesReferredBy(spec: PhelRequireClauseAnalyzer.Spec): List<String> = spec.referredSymbols.map { it.text }
}
