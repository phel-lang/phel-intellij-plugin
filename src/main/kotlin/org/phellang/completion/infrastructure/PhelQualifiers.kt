package org.phellang.completion.infrastructure

import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelNamespaceNames.PHP_INTEROP_QUALIFIER
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelStandardLibraryNamespaces
import org.phellang.language.psi.files.PhelFile

/** What goes in front of a name from another namespace, such as the `s` of `s/join`. */
internal object PhelQualifiers {

    /**
     * For a [namespace] that [file] requires: its alias, or its full name when a later require has taken the alias.
     *
     * For any other: the alias that a new require will give it. That is the last part of its name, or, when this names
     * another namespace already, the whole of it, as in `app-util` for `app.util`. Null when that is taken too: Phel
     * 1.0 rejects a second namespace under one alias, and in older versions it takes over the calls of the first.
     */
    fun qualifierOf(namespace: String, file: PhelFile): String? {
        val name = PhelStandardLibraryNamespaces.declaredNameOf(namespace)
        val defaultAlias = PhelNamespaceNames.extractShortNamespace(namespace)
        val aliases = PhelNamespaceUtils.extractImports(file)
            .filter { PhelStandardLibraryNamespaces.declaredNameOf(it.fullNamespace) == name }
            .map { it.alias ?: defaultAlias }

        if (aliases.isNotEmpty()) return aliases.firstOrNull { namedBy(it, file) == name } ?: namespace

        return listOf(defaultAlias, namespace.replace('.', '-')).firstOrNull { namedBy(it, file) == null }
    }

    /** The namespace that [qualifier] stands for in [file], or null. */
    private fun namedBy(qualifier: String, file: PhelFile): String? {
        // `php/` leads to PHP, whatever a require says.
        if (qualifier == PHP_INTEROP_QUALIFIER) return PHP_INTEROP_QUALIFIER

        return PhelNamespaceUtils.importedNamespaceFor(file, qualifier)
            ?.let(PhelStandardLibraryNamespaces::declaredNameOf)
    }
}
