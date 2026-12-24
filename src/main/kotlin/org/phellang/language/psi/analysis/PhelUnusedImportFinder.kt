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

/**
 * Decides whether a required namespace is never used in the file that requires it.
 *
 * Started in `annotator/validators/PhelImportValidator`, which still owns the two problems that are
 * genuinely annotator concerns (a duplicate import, and one that does not resolve), then moved to
 * `inspection/analysis` so it could be switched off or re-levelled from Settings.
 *
 * Now in `language` for the reason [PhelImportRemoval] is: a second feature package needs it.
 * `PhelUnusedImportInspection` reports these one at a time and
 * `editor.imports.PhelImportOptimizer` removes them all at once, and a feature package may not reach
 * into another's internals. Detection and removal now sit side by side, one layer down.
 */
object PhelUnusedImportFinder {

    private val USED_QUALIFIERS_KEY: Key<CachedValue<Set<String>>> =
        Key.create("phel.usedNamespaceQualifiers")

    fun isUnusedImport(namespaceSymbol: PhelSymbol): Boolean {
        val fullNamespace = namespaceSymbol.text ?: return false
        if (!PhelNamespaceNames.looksLikeNamespace(fullNamespace)) return false

        val containingFile = namespaceSymbol.containingFile as? PhelFile ?: return false

        // `:refer` pulls names in unqualified, so no `ns/name` qualifier will ever appear for it.
        // Judging such an import by qualifier use would report every one of them as unused. Its own
        // spec's `:refer` only: one clause can require several namespaces.
        if (PhelRequireClauseAnalyzer.refersFrom(PhelNamespaceUtils.environmentDeclaration(containingFile), fullNamespace)) return false

        // A duplicate is trivially also unused, and the annotator already reports it as a duplicate.
        // Saying both on the same symbol is the noise this precedence rule exists to avoid.
        if (PhelImportAnalysis.isDuplicateImport(containingFile, namespaceSymbol, fullNamespace)) return false

        // A qualifier is a use of the import it names, read as the compiler reads it: an alias, a plain
        // require's short name, or the full name, the last require claiming a name winning. Matching
        // by short namespace credited `u/x` to every `*.util` and nothing to `app.util/x`.
        val namespace = PhelNamespaceNames.normalizeNamespace(fullNamespace)
        val qualifiers = usedNamespaceQualifiers(containingFile) +
                filesSharingRequires(containingFile).flatMap(::usedNamespaceQualifiers)

        return qualifiers.none { qualifier ->
            PhelNamespaceUtils.importedNamespaceFor(containingFile, qualifier)
                ?.let(PhelNamespaceNames::normalizeNamespace) == namespace
        }
    }

    /**
     * The files that call under [file]'s requires without one of their own: those joining its namespace
     * with `(in-ns ...)`. A require only they use is used, and Optimize Imports deleted it.
     */
    private fun filesSharingRequires(file: PhelFile): List<PhelFile> {
        val namespace = PhelNamespaceForm.declaredNamespace(file) ?: return emptyList()

        return PhelNamespaceFiles.filesOf(file.project, namespace).filter { other ->
            other != file && PhelNamespaceUtils.environmentDeclaration(other)?.containingFile == file
        }
    }

    /**
     * Qualifiers (`str` in `str/join`) used by namespace-qualified symbols outside the `(ns …)`
     * declaration. Every import in the file asks the same question, so the scan is cached per file
     * rather than re-run per import.
     */
    private fun usedNamespaceQualifiers(file: PhelFile): Set<String> =
        cachedPerPsi(file, USED_QUALIFIERS_KEY) { computeUsedNamespaceQualifiers(file) }

    private fun computeUsedNamespaceQualifiers(file: PhelFile): Set<String> {
        val nsDeclaration = PhelNamespaceForm.findNamespaceDeclaration(file)
        val qualifiers = HashSet<String>()

        for (symbol in PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java)) {
            // A qualifier inside the declaration is the import itself, not a use of it.
            if (nsDeclaration != null && PsiTreeUtil.isAncestor(nsDeclaration, symbol, false)) continue

            val text = symbol.text ?: continue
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
