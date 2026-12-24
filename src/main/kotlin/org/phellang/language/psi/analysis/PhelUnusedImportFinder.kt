package org.phellang.language.psi.analysis

import com.intellij.openapi.util.Key
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelImportAnalysis
import org.phellang.language.psi.PhelList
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
        val imports = PhelNamespaceForm.findRequireForms(declaration)
            .flatMap(PhelRequireClauseAnalyzer::specsIn)
            .map { it.namespaceSymbol }

        val unusedHere = notIn(usedNamespaces(file, file), imports).filter { needsAUse(it, file, declaration) }
        // Most files use what they require, so the others are seldom read.
        if (unusedHere.isEmpty()) return emptyList()

        return notIn(filesSharingRequires(file).flatMapTo(HashSet()) { usedNamespaces(it, file) }, unusedHere)
    }

    private fun notIn(used: Set<String>, imports: List<PhelSymbol>): List<PhelSymbol> =
        imports.filter { PhelNamespaceNames.normalizeNamespace(it.text) !in used }

    private fun needsAUse(namespaceSymbol: PhelSymbol, file: PhelFile, declaration: PhelList): Boolean {
        val namespace = namespaceSymbol.text

        return PhelNamespaceNames.looksLikeNamespace(namespace) &&
            // `:refer` brings names in without a qualifier, so the search for `ns/name` says nothing about it.
            !PhelRequireClauseAnalyzer.refersFrom(declaration, namespace) &&
            // The annotator already reports it as a duplicate.
            !PhelImportAnalysis.isDuplicateImport(file, namespaceSymbol, namespace)
    }

    /**
     * The namespaces that [user] calls under the requires of [file]. Read as the compiler reads them: `u/x` uses the
     * import with the alias `u`, not every `*.util`.
     */
    private fun usedNamespaces(user: PhelFile, file: PhelFile): Set<String> =
        usedNamespaceQualifiers(user).mapNotNullTo(HashSet()) { PhelNamespaceUtils.normalizedNamespaceFor(file, it) }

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
        val declaration = PhelNamespaceForm.findNamespaceDeclaration(file)
        val qualifiers = HashSet<String>()

        for (form in PhelTopLevelForm.allIn(file)) {
            // A name in the declaration is the import, not a use of it.
            form.symbols
                .filter { '/' in it.text && (declaration == null || !PsiTreeUtil.isAncestor(declaration, it, false)) }
                .mapTo(qualifiers) { it.text.substringBefore('/') }

            // `::s/key` is a key in the namespace the alias `s` stands for.
            form.keywords.map { it.text }
                .filter { it.startsWith("::") && '/' in it }
                .mapTo(qualifiers) { it.removePrefix("::").substringBefore('/') }
        }

        return qualifiers
    }
}
