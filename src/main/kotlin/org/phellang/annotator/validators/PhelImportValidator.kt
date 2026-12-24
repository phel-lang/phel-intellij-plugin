package org.phellang.annotator.validators

import com.intellij.openapi.project.Project
import org.phellang.annotator.quickfixes.PhelFixImportQuickFix
import org.phellang.annotator.quickfixes.PhelRemoveImportQuickFix
import org.phellang.language.psi.PhelImportAnalysis
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

object PhelImportValidator {

    fun validateImport(namespaceSymbol: PhelSymbol): List<PhelValidationProblem> {
        val fullNamespace = namespaceSymbol.text

        if (!looksLikeNamespace(fullNamespace)) {
            return emptyList()
        }

        val project = namespaceSymbol.project
        val containingFile = namespaceSymbol.containingFile as? PhelFile

        // Reported alone: a duplicate of a missing namespace would get two warnings on one symbol.
        if (containingFile != null && PhelImportAnalysis.isDuplicateImport(containingFile, namespaceSymbol, fullNamespace)) {
            return listOf(
                PhelValidationProblem(
                    message = "Duplicate import: '$fullNamespace' is already imported",
                    quickFix = PhelRemoveImportQuickFix(namespaceSymbol, "Remove duplicate import"),
                )
            )
        }

        // PhelUnusedImportInspection reports unused imports.
        return listOfNotNull(missingNamespaceProblem(project, namespaceSymbol, fullNamespace))
    }

    /** Null when the namespace exists. */
    private fun missingNamespaceProblem(
        project: Project, namespaceSymbol: PhelSymbol, fullNamespace: String
    ): PhelValidationProblem? {
        if (PhelNamespaceFiles.namespaceExists(project, fullNamespace)) return null

        val shortNamespace = PhelNamespaceNames.extractShortNamespace(fullNamespace)
        val suggestion = PhelNamespaceFiles.findByShortName(project, shortNamespace)

        return if (suggestion != null && suggestion != fullNamespace) {
            PhelValidationProblem(
                message = "Namespace '$fullNamespace' does not exist. Did you mean '$suggestion'?",
                quickFix = PhelFixImportQuickFix(namespaceSymbol, suggestion),
            )
        } else {
            PhelValidationProblem("Namespace '$fullNamespace' does not exist")
        }
    }

    private fun looksLikeNamespace(text: String): Boolean = PhelNamespaceNames.looksLikeNamespace(text)
}
