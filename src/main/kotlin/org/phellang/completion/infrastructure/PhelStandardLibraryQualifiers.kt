package org.phellang.completion.infrastructure

import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelStandardLibraryNamespaces
import org.phellang.language.psi.files.PhelFile

/**
 * How the functions of a stdlib namespace are written in a file where the registry's spelling does not work.
 *
 * The registry's `string/upper-case` relies on `string`, the default alias of `phel.string`. Another require can
 * claim that name, and requiring `phel.string` plainly would then re-point the file's existing calls: the compiler
 * keeps the last alias of a name.
 *
 * The default alias is the last part of the name: `phel.schema.coercer` is `coercer`, and the registry's
 * `schema.coercer/coerce` never compiles.
 */
object PhelStandardLibraryQualifiers {

    /** [qualifier] goes in front of the name. Null leaves the namespace out of completion. */
    data class Override(val qualifier: String?, val fullNamespace: String)

    /**
     * Null when the registry's spelling works, or when the namespace is required under an alias, which the alias map
     * already covers. Otherwise the qualifier is, in this order: its default alias while no other require claims it,
     * its full name when it is required, an alias of its own (`phel-string`) to require it under, or none.
     */
    fun overrideFor(file: PhelFile, registryNamespace: String, standardLibraryAliases: Map<String, String>): Override? {
        val fullNamespace = "phel.$registryNamespace"
        val imports = PhelNamespaceUtils.extractImports(file)
            .filter { PhelStandardLibraryNamespaces.declaredNameOf(it.fullNamespace) == fullNamespace }
        if (imports.any { it.alias != null && standardLibraryAliases[it.alias] != null }) return null

        val defaultAlias = PhelNamespaceNames.extractShortNamespace(fullNamespace)
        val claimedBy = namedBy(file, defaultAlias)
        if (claimedBy == null || claimedBy == fullNamespace) {
            return if (defaultAlias == registryNamespace) null else Override(defaultAlias, fullNamespace)
        }
        if (imports.isNotEmpty()) return Override(fullNamespace, fullNamespace)

        val alias = fullNamespace.replace('.', '-')
        return Override(alias.takeIf { PhelNamespaceUtils.importedNamespaceFor(file, it) == null }, fullNamespace)
    }

    /** What [qualifier] stands for in [file]: `phel.string` for the `string` of `(:require clojure.string)`. */
    private fun namedBy(file: PhelFile, qualifier: String): String? =
        PhelNamespaceUtils.importedNamespaceFor(file, qualifier)?.let(PhelStandardLibraryNamespaces::declaredNameOf)
}
