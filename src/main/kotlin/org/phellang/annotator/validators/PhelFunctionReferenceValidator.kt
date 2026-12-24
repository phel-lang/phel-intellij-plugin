package org.phellang.annotator.validators

import org.phellang.indexing.PhelProjectSymbolIndex
import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelStandardLibraryFunctions
import org.phellang.language.psi.PhelStandardLibraryNamespaces
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelReadForms
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

object PhelFunctionReferenceValidator {
    fun validateFunctionReference(symbol: PhelSymbol): List<PhelValidationProblem> {
        val text = symbol.text
        if (!text.contains("/")) return emptyList()

        // The functions of PHP are not checked here.
        val qualifier = PhelPsiUtils.getQualifier(symbol)?.takeIf { it != PhelNamespaceNames.PHP_INTEROP_QUALIFIER } ?: return emptyList()
        val functionName = PhelPsiUtils.getName(symbol)

        val file = symbol.containingFile as? PhelFile ?: return emptyList()
        if (PhelInteropShorthands.isInteropShorthand(symbol) || PhelFormWalker.isQuotedData(symbol)) return emptyList()

        if (PhelStandardLibraryFunctions.namedBy(symbol) != null) return emptyList()
        if (existsInProjectSymbols(file, qualifier, functionName)) return emptyList()

        if (!knowsFunctionsOf(file, qualifier) || !PhelReadForms.isRead(symbol)) return emptyList()

        return listOf(PhelValidationProblem("Cannot resolve function '$functionName' in namespace '$qualifier'"))
    }

    private fun existsInProjectSymbols(file: PhelFile, qualifier: String, functionName: String): Boolean =
        PhelProjectSymbolIndex.getInstance(file.project).findQualified(file, qualifier, functionName) != null

    /**
     * Whether the plugin knows every function of the namespace [qualifier] names, so that a missing one is a
     * mistake. False for a namespace that does not exist, which [PhelNamespaceValidator] reports, and for a
     * `phel.*` one under `vendor/` that the registry does not list.
     */
    private fun knowsFunctionsOf(file: PhelFile, qualifier: String): Boolean {
        val imported = PhelNamespaceUtils.importedNamespaceFor(file, qualifier)
        if (imported != null) {
            return PhelStandardLibraryNamespaces.isStandardLibrary(imported) ||
                    PhelNamespaceFiles.isDeclaredInProject(file.project, imported)
        }

        return PhelStandardLibraryNamespaces.isStandardLibrary(qualifier) ||
                PhelStandardLibraryNamespaces.fullNameOf(qualifier) != null ||
                PhelNamespaceFiles.findByShortName(file.project, qualifier) != null
    }
}
