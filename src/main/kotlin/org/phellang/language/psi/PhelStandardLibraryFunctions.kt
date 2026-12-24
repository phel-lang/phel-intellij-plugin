package org.phellang.language.psi

import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.registry.PhelFunction
import org.phellang.registry.PhelFunctionRegistry

internal object PhelStandardLibraryFunctions {

    /**
     * The standard library or `php/` function [symbol] names, or null.
     *
     * It is read through the file's requires: `app.util :as u` has no `u/map`, and `app.util :refer [map]` is
     * no `map` of core's. Whether a local or a definition of the file shadows a bare name is the caller's
     * question.
     */
    fun namedBy(symbol: PhelSymbol): PhelFunction? {
        val text = symbol.text
        if (PhelInteropShorthands.isPhpQualified(text)) return PhelFunctionRegistry.getFunction(text)

        val file = symbol.containingFile as? PhelFile
        val qualifier = PhelPsiUtils.getQualifier(symbol) ?: return unqualified(file, text)

        // Highlighting asks this for every symbol, so the requires are read only for a name the registry has.
        val name = text.substring(qualifier.length + 1)
        if (!PhelFunctionRegistry.hasFunctionCalled(name)) return null

        val imported = file?.let { PhelNamespaceUtils.importedNamespaceFor(it, qualifier) }
        if (imported != null && !PhelStandardLibraryNamespaces.isStandardLibrary(imported)) return null

        return functionOf(imported ?: qualifier, name)
    }

    /** Core's, unless a `:refer` takes [name] from a namespace that has it, as the compiler reads it. */
    private fun unqualified(file: PhelFile?, name: String): PhelFunction? {
        val ofCore = PhelFunctionRegistry.getFunction(name)
        val referredFrom = file?.let { PhelNamespaceUtils.findReferSource(it, name) } ?: return ofCore
        if (!PhelStandardLibraryNamespaces.isStandardLibrary(referredFrom)) return null

        return functionOf(referredFrom, name) ?: ofCore
    }

    private fun functionOf(namespace: String, name: String): PhelFunction? =
        PhelFunctionRegistry.getFunction(PhelStandardLibraryNamespaces.registryNameOf(namespace, name))
}
