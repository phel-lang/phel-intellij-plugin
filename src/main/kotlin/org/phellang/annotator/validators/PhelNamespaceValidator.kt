package org.phellang.annotator.validators

import com.intellij.openapi.project.Project
import org.phellang.annotator.quickfixes.PhelImportNamespaceQuickFix
import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelProjectNamespaceFinder
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelReadForms
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

/** Checks that the namespace qualifying a `ns/name` symbol is both imported and real. */
object PhelNamespaceValidator {

    private const val CORE_NAMESPACE = "phel.core"

    fun validateNamespace(symbol: PhelSymbol): List<PhelValidationProblem> {
        val text = symbol.text ?: return emptyList()
        if (!text.contains("/")) return emptyList()

        val qualifier = PhelPsiUtils.getQualifier(symbol) ?: return emptyList()
        if (PhelNamespaceNames.isNeverRequired(qualifier)) return emptyList()

        val file = symbol.containingFile as? PhelFile ?: return emptyList()
        if (PhelInteropShorthands.isInteropShorthand(symbol) || PhelFormWalker.isQuotedData(symbol)) return emptyList()
        if (needsNoRequire(file, qualifier)) return emptyList()

        val status = importStatus(file, qualifier)
        if (status == ImportStatus.VALID || !PhelReadForms.isRead(symbol)) return emptyList()

        return if (status == ImportStatus.NOT_IMPORTED) reportNotImported(symbol, file, qualifier) else reportMissingImportTarget(symbol, qualifier)
    }

    /**
     * A full name the compiler resolves on its own: the file's namespace, and any of Phel's, which it loads
     * when they are named. Of the Clojure names for those only the ones that stand for core work like that.
     */
    private fun needsNoRequire(file: PhelFile, qualifier: String): Boolean {
        if (!PhelNamespaceNames.looksLikeNamespace(qualifier)) return false
        if (PhelNamespaceForm.fileNamespace(file)?.let { sameNamespace(it, qualifier) } == true) return true

        val namespace = PhelProjectNamespaceFinder.standardLibraryNamespaceOf(qualifier) ?: return false
        return namespace == CORE_NAMESPACE || sameNamespace(namespace, qualifier)
    }

    /**
     * The namespace is imported but nothing resolves it. A fix is only offered when a project file
     * with a matching short namespace exists — otherwise there is nothing to point the import at.
     */
    private fun reportMissingImportTarget(symbol: PhelSymbol, qualifier: String): List<PhelValidationProblem> {
        val suggestion = PhelNamespaceFiles.findByShortName(symbol.project, qualifier)
            ?: return listOf(PhelValidationProblem("Imported namespace does not exist"))

        return listOf(
            PhelValidationProblem(
                message = "Imported namespace does not exist. Did you mean '$suggestion'?",
                quickFix = PhelImportNamespaceQuickFix(suggestion),
            )
        )
    }

    /** Not imported. If the namespace resolves anyway, offer to add the import; otherwise it is a typo. */
    private fun reportNotImported(symbol: PhelSymbol, file: PhelFile, qualifier: String): List<PhelValidationProblem> {
        val importable = PhelProjectNamespaceFinder.getStandardLibraryFullNamespace(qualifier)
            ?: PhelNamespaceFiles.findByShortName(symbol.project, qualifier)
            ?: qualifier.takeIf { isFullNamespace(symbol.project, it) }?.let(PhelNamespaceNames::normalizeNamespace)

        // An `:as` takes the place of the short name, so there is nothing to import.
        PhelNamespaceUtils.extractImports(file)
            .lastOrNull { it.alias != null && it.shortNamespace == qualifier && loads(it.fullNamespace, importable) }
            ?.let { return listOf(PhelValidationProblem("Namespace '${it.fullNamespace}' is required as '${it.alias}'")) }

        if (importable == null) return listOf(PhelValidationProblem("Namespace '$qualifier' does not exist"))

        return listOf(
            PhelValidationProblem(
                message = "Namespace '$qualifier' is not imported",
                quickFix = PhelImportNamespaceQuickFix(importable),
            )
        )
    }

    /** Whether requiring [namespace] loads [importable], or whatever there is when nothing can be imported. */
    private fun loads(namespace: String, importable: String?): Boolean =
        importable == null || PhelProjectNamespaceFinder.declaredNameOf(namespace) == importable

    private enum class ImportStatus { VALID, IMPORTED_BUT_NOT_EXISTS, NOT_IMPORTED }

    private fun importStatus(file: PhelFile, qualifier: String): ImportStatus {
        val imported = PhelNamespaceUtils.importedNamespaceFor(file, qualifier) ?: return ImportStatus.NOT_IMPORTED

        return if (PhelNamespaceFiles.namespaceExists(file.project, imported)) {
            ImportStatus.VALID
        } else {
            ImportStatus.IMPORTED_BUT_NOT_EXISTS
        }
    }

    private fun sameNamespace(namespace: String, qualifier: String): Boolean =
        PhelNamespaceNames.normalizeNamespace(namespace) == PhelNamespaceNames.normalizeNamespace(qualifier)

    /** `app.util/helper` with no require: the full name of a namespace that exists, so it can be required. */
    private fun isFullNamespace(project: Project, qualifier: String): Boolean =
        PhelNamespaceNames.looksLikeNamespace(qualifier) && PhelNamespaceFiles.namespaceExists(project, qualifier)
}
