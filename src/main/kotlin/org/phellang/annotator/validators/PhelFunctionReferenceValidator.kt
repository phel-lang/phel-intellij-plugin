package org.phellang.annotator.validators

import org.phellang.indexing.PhelProjectSymbolIndex
import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelProjectNamespaceFinder
import org.phellang.language.psi.PhelStandardLibraryFunctions
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelReadForms
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

object PhelFunctionReferenceValidator {
    fun validateFunctionReference(symbol: PhelSymbol): List<PhelValidationProblem> {
        val text = symbol.text ?: return emptyList()
        if (!text.contains("/")) return emptyList()

        // php/ interop resolves to PHP, whose functions this validator cannot check.
        val qualifier = PhelPsiUtils.getQualifier(symbol)?.takeIf { it != PhelNamespaceNames.PHP_INTEROP_QUALIFIER } ?: return emptyList()
        val functionName = PhelPsiUtils.getName(symbol) ?: return emptyList()

        val file = symbol.containingFile as? PhelFile ?: return emptyList()
        if (isPhpClassInterop(text, file) || PhelFormWalker.isQuotedData(symbol)) return emptyList()

        if (PhelStandardLibraryFunctions.namedBy(symbol) != null) return emptyList()
        if (existsInProjectSymbols(file, qualifier, functionName)) return emptyList()

        if (!knowsFunctionsOf(file, qualifier) || !PhelReadForms.isRead(symbol)) return emptyList()

        // The namespace is real, so the function name itself is wrong — and only the user can say
        // what they meant, which is why no fix is offered.
        return listOf(PhelValidationProblem("Cannot resolve function '$functionName' in namespace '$qualifier'"))
    }

    /**
     * `DateTime/createFromFormat` and `\Foo\Bar/CONST` look namespaced, but the qualifier is a PHP
     * class rather than a Phel namespace, so the regular function lookup cannot validate them.
     */
    private fun isPhpClassInterop(text: String, file: PhelFile): Boolean =
        PhelInteropShorthands.isInteropShorthand(text, PhelNamespaceUtils.extractUsedClasses(file))

    private fun existsInProjectSymbols(file: PhelFile, qualifier: String, functionName: String): Boolean =
        PhelProjectSymbolIndex.getInstance(file.project).findQualified(file, qualifier, functionName) != null

    /**
     * Whether the plugin knows every function of the namespace [qualifier] names, so that a missing one is a
     * mistake. It does not for a namespace that does not exist, which the namespace validator reports, nor for a
     * `phel.*` one under `vendor/` that it does not list.
     */
    private fun knowsFunctionsOf(file: PhelFile, qualifier: String): Boolean {
        val imported = PhelNamespaceUtils.importedNamespaceFor(file, qualifier)
        if (imported != null) {
            return PhelProjectNamespaceFinder.isStandardLibrary(imported) ||
                    PhelNamespaceFiles.isDeclaredInProject(file.project, imported)
        }

        return PhelProjectNamespaceFinder.isStandardLibrary(qualifier) ||
                PhelProjectNamespaceFinder.getStandardLibraryFullNamespace(qualifier) != null ||
                PhelNamespaceFiles.findByShortName(file.project, qualifier) != null
    }
}
