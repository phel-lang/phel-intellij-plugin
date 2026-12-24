package org.phellang.language.psi.analysis

import com.intellij.openapi.util.Key
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelImportAnalysis
import org.phellang.language.psi.PhelKeyword
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelRequireClauseAnalyzer
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.cachedPerPsi

object PhelUnusedImportFinder {

    private val USED_QUALIFIERS_KEY: Key<CachedValue<Set<String>>> =
        Key.create("phel.usedNamespaceQualifiers")

    /** The names of the namespaces that [file] requires without a use. */
    fun unusedImportsIn(file: PhelFile): List<PhelSymbol> {
        val declaration = PhelNamespaceForm.findNamespaceDeclaration(file) ?: return emptyList()

        // Read as specs: the name of the file's own namespace and the alias in `:as my.walk` look alike.
        return PhelNamespaceForm.findRequireForms(declaration)
            .flatMap(PhelRequireClauseAnalyzer::specsIn)
            .map { it.namespaceSymbol }
            .filter(::isUnusedImport)
    }

    fun isUnusedImport(namespaceSymbol: PhelSymbol): Boolean {
        val fullNamespace = namespaceSymbol.text
        if (!PhelNamespaceNames.looksLikeNamespace(fullNamespace)) return false

        val containingFile = namespaceSymbol.containingFile as? PhelFile ?: return false

        // `:refer` brings names in without a qualifier, so the search for `ns/name` says nothing about it.
        if (PhelRequireClauseAnalyzer.refersFrom(PhelNamespaceUtils.environmentDeclaration(containingFile), fullNamespace)) return false

        // The annotator already reports it as a duplicate.
        if (PhelImportAnalysis.isDuplicateImport(containingFile, namespaceSymbol, fullNamespace)) return false

        // Read as the compiler reads them: `u/x` uses the import with the alias `u`, not every `*.util`.
        val namespace = PhelNamespaceNames.normalizeNamespace(fullNamespace)

        return (sequenceOf(containingFile) + filesSharingRequires(containingFile))
            .flatMap(::usedNamespaceQualifiers)
            .none { PhelNamespaceUtils.normalizedNamespaceFor(containingFile, it) == namespace }
    }

    /** The files that call under [file]'s requires: those that join its namespace with `(in-ns ...)`. */
    private fun filesSharingRequires(file: PhelFile): Sequence<PhelFile> = sequence {
        val namespace = PhelNamespaceForm.declaredNamespace(file) ?: return@sequence

        for (other in PhelNamespaceFiles.filesOf(file.project, namespace)) {
            if (other != file && PhelNamespaceUtils.environmentDeclaration(other)?.containingFile == file) yield(other)
        }
    }

    /** The qualifiers outside the `(ns ...)` form, such as `str` of `str/join`. */
    private fun usedNamespaceQualifiers(file: PhelFile): Set<String> =
        cachedPerPsi(file, USED_QUALIFIERS_KEY) { computeUsedNamespaceQualifiers(file) }

    private fun computeUsedNamespaceQualifiers(file: PhelFile): Set<String> {
        val nsDeclaration = PhelNamespaceForm.findNamespaceDeclaration(file)
        val qualifiers = HashSet<String>()

        for (symbol in PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java)) {
            // A name in the declaration is the import, not a use of it.
            if (nsDeclaration != null && PsiTreeUtil.isAncestor(nsDeclaration, symbol, false)) continue

            val text = symbol.text
            if (text.contains("/")) {
                qualifiers.add(text.substringBefore("/"))
            }
        }

        // `::s/key` is a key in the namespace the alias `s` stands for.
        PsiTreeUtil.findChildrenOfType(file, PhelKeyword::class.java)
            .map { it.text }
            .filter { it.startsWith("::") && it.contains("/") }
            .mapTo(qualifiers) { it.removePrefix("::").substringBefore("/") }

        return qualifiers
    }

}
