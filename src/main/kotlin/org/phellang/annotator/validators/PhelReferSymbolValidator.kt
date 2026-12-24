package org.phellang.annotator.validators

import org.phellang.registry.PhelFunctionRegistry
import org.phellang.indexing.PhelProjectSymbolIndex
import org.phellang.language.psi.PhelStandardLibraryNamespaces
import org.phellang.language.psi.PhelReferUtils
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

object PhelReferSymbolValidator {
    fun validateReferSymbol(symbol: PhelSymbol): List<PhelValidationProblem> {
        val symbolName = symbol.text

        // `phel\string` is a namespace, not a name to refer.
        if (symbolName.contains("\\")) {
            return emptyList()
        }

        val namespace = PhelReferUtils.getReferNamespace(symbol) ?: return emptyList()

        if (PhelReferUtils.isDuplicateInReferVector(symbol)) {
            return listOf(PhelValidationProblem("'$symbolName' is already referred"))
        }

        if (existsInStandardLibrary(namespace, symbolName)) {
            return emptyList()
        }

        val containingFile = symbol.containingFile as? PhelFile
        if (containingFile != null && existsInProject(containingFile, namespace, symbolName)) {
            return emptyList()
        }

        return listOf(PhelValidationProblem("Cannot resolve '$symbolName' in namespace '$namespace'"))
    }

    fun isInsideReferVector(symbol: PhelSymbol): Boolean {
        return PhelReferUtils.isInsideReferVector(symbol)
    }

    /** `app.string` of a project has no registry namespace: it refers its own names, not those of `phel.string`. */
    private fun existsInStandardLibrary(namespace: String, symbolName: String): Boolean {
        val registryNamespace = PhelStandardLibraryNamespaces.registryNamespaceOf(namespace) ?: return false

        return PhelFunctionRegistry.getFunctionsIn(registryNamespace).any { function ->
            val functionName = function.name.substringAfter("/")
            functionName == symbolName
        }
    }

    private fun existsInProject(file: PhelFile, namespace: String, symbolName: String): Boolean =
        PhelProjectSymbolIndex.getInstance(file.project).findInNamespace(namespace, symbolName) != null
}
