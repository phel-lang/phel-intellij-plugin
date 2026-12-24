package org.phellang.language.psi.references

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile

/**
 * Resolves a namespace-qualified symbol — `utils/greet`, `m/square`, `string/join` — to its
 * definition, covering direct imports, `:as` aliases, namespaces that were never imported (matched
 * by short name), and the standard library.
 *
 * PHP interop (`ClassName/method`) is *not* handled here: the caller tries [PhpClassResolver] first,
 * since a PHP class qualifier must never be matched against a Phel namespace.
 */
internal object PhelQualifiedSymbolResolver {
    fun resolve(symbol: PhelSymbol, qualifier: String, symbolName: String): List<PsiElement> {
        val containingFile = symbol.containingFile as? PhelFile ?: return emptyList()

        return filesNamedBy(containingFile, qualifier)
            .flatMap { PhelDefinitionFinder.collectDefinitionsIn(it, symbolName) }
    }

    /**
     * The files of the qualifier's namespace: the imported namespace when [file] requires it. With no
     * require to go by, the compiler reads the qualifier as the namespace itself
     * (`SymbolResolver::resolveWithAlias`); the standard library's namespace of that name (`string` for
     * `phel.string`) and a project namespace whose short name it is are also accepted, a leniency the
     * plugin keeps.
     */
    private fun filesNamedBy(file: PhelFile, qualifier: String): List<PhelFile> {
        val project = file.project
        PhelNamespaceUtils.importedNamespaceFor(file, qualifier)?.let { return PhelNamespaceFiles.filesOf(project, it) }

        return (PhelNamespaceFiles.filesOf(project, qualifier) +
                PhelNamespaceFiles.filesOf(project, PhelNamespaceNames.toPhelNamespace(qualifier)) +
                PhelNamespaceFiles.filesWithShortNamespace(project, qualifier)).distinct()
    }
}
