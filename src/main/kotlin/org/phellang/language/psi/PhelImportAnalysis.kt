package org.phellang.language.psi

import org.phellang.language.psi.files.PhelFile

/**
 * Questions about the imports in an `(ns …)` declaration that more than one feature package asks.
 *
 * Lives in `language` because the annotator reports a duplicate import while the unused-import
 * inspection has to stay quiet on that same symbol, and a feature package may not reach into
 * another's internals. Keeping one copy is what makes the precedence rule hold: a duplicate is
 * trivially also unused, and saying both on the same symbol is noise.
 */
object PhelImportAnalysis {

    /**
     * True when [currentSymbol] is a *later* occurrence of a namespace already imported above it, and adds
     * neither an alias nor a referred name.
     *
     * The first occurrence is the original and is never a duplicate, so the warning lands on the
     * copy the user should delete. A `#_`-discarded namespace is no import, so it is neither.
     */
    fun isDuplicateImport(file: PhelFile, currentSymbol: PhelSymbol, namespace: String): Boolean {
        val nsDeclaration = PhelNamespaceUtils.findNamespaceDeclaration(file) ?: return false
        val target = PhelNamespaceUtils.normalizeNamespace(namespace)

        val specs = PhelNamespaceUtils.findRequireForms(nsDeclaration)
            .flatMap(PhelRequireClauseAnalyzer::specsIn)
            .filter { PhelNamespaceUtils.normalizeNamespace(it.namespace) == target }
        val current = specs.firstOrNull { it.namespaceSymbol === currentSymbol } ?: return false
        val earlier = specs.takeWhile { it !== current }

        return earlier.any { it.alias == current.alias } && earlier.flatMap(::namesReferredBy).containsAll(namesReferredBy(current))
    }

    private fun namesReferredBy(spec: PhelRequireClauseAnalyzer.Spec): List<String> = spec.referredSymbols.map { it.text }
}
