package org.phellang.language.psi.references

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

/**
 * Resolves a qualified symbol, such as `string/join`, to its definition.
 *
 * Try [PhpClassResolver] first: the `Foo` of `Foo/method` must never be taken for a namespace.
 */
internal object PhelQualifiedSymbolResolver {
    fun resolve(symbol: PhelSymbol, qualifier: String, symbolName: String): List<PsiElement> {
        val containingFile = symbol.containingFile as? PhelFile ?: return emptyList()

        return filesNamedBy(containingFile, qualifier)
            .flatMap { PhelDefinitionFinder.collectDefinitionsIn(it, symbolName) }
    }

    /**
     * The files of the namespace that [qualifier] names in [file]'s requires. When none does, the compiler reads the
     * qualifier as the namespace itself (`SymbolResolver::resolveWithAlias`). The plugin is more lenient there: it also
     * takes `string` for `phel.string`, and the last part of a project namespace.
     */
    private fun filesNamedBy(file: PhelFile, qualifier: String): List<PhelFile> {
        val project = file.project
        PhelNamespaceUtils.importedNamespaceFor(file, qualifier)?.let { return PhelNamespaceFiles.filesOf(project, it) }

        return (PhelNamespaceFiles.filesOf(project, qualifier) +
                PhelNamespaceFiles.filesOf(project, PhelNamespaceNames.toPhelNamespace(qualifier)) +
                PhelNamespaceFiles.filesWithShortNamespace(project, qualifier)).distinct()
    }
}
