package org.phellang.completion.infrastructure

import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelProjectNamespaceFinder
import org.phellang.language.psi.files.PhelFile

/**
 * How a stdlib namespace's functions are written in a file where their registry spelling would name
 * something else.
 *
 * The registry spells `phel.string/upper-case` as `string/upper-case`, which relies on the default
 * alias `string`. Once another require claims that name, `string/` is that namespace's, and requiring
 * `phel.string` plainly would take the name back and re-point the file's existing calls: the compiler
 * keeps the last alias of a name.
 *
 * The default alias is the last part of the name: `phel.schema.coercer` is `coercer`, and the registry's
 * `schema.coercer/coerce` never compiles.
 */
object PhelStandardLibraryQualifiers {

    /** [qualifier] to write in front of the name, or null to leave the namespace out of completion. */
    data class Override(val qualifier: String?, val fullNamespace: String)

    /**
     * Null when the registry spelling works, or when the namespace is required under an alias, which the
     * alias map already renders. Otherwise its default alias while no other require claims it, its full
     * name when it is required, else an alias of its own (`phel-string`) for the accepted completion to
     * require it under, else nothing when even that alias is taken.
     */
    fun overrideFor(file: PhelFile, registryNamespace: String, standardLibraryAliases: Map<String, String>): Override? {
        val fullNamespace = "phel.$registryNamespace"
        val imports = PhelNamespaceUtils.extractImports(file)
            .filter { PhelProjectNamespaceFinder.standardLibraryNamespaceOf(it.fullNamespace) == fullNamespace }
        if (imports.any { it.alias != null && standardLibraryAliases[it.alias] != null }) return null

        val defaultAlias = PhelNamespaceNames.extractShortNamespace(fullNamespace)
        val claimedBy = namedBy(file, defaultAlias)
        if (claimedBy == null || claimedBy == fullNamespace) {
            return if (defaultAlias == registryNamespace) null else Override(defaultAlias, fullNamespace)
        }
        if (imports.isNotEmpty()) return Override(fullNamespace, fullNamespace)

        val alias = fullNamespace.replace('.', '-')
        return Override(alias.takeIf { namedBy(file, it) == null }, fullNamespace)
    }

    /** The namespace [qualifier] stands for in [file]: `phel.string` for the `string` of `(:require clojure.string)`. */
    private fun namedBy(file: PhelFile, qualifier: String): String? =
        PhelNamespaceUtils.importedNamespaceFor(file, qualifier)
            ?.let { PhelProjectNamespaceFinder.standardLibraryNamespaceOf(it) ?: PhelNamespaceNames.normalizeNamespace(it) }
}
