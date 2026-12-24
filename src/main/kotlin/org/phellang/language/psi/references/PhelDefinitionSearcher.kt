package org.phellang.language.psi.references

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelDefinitionPrivacy

/**
 * Finds the definitions of an unqualified name. As in the compiler, that is never a search of the whole project: only
 * the file's own namespace, or the one the name is `:refer`'d from, can have it.
 */
internal object PhelDefinitionSearcher {

    fun findInCurrentFile(symbol: PhelSymbol, symbolName: String): List<PsiElement> =
        PhelDefinitionFinder.collectDefinitionsIn(symbol.containingFile, symbolName)

    /**
     * The definitions in the files of [namespace] other than [symbol]'s own. [publicOnly] is for a name from another
     * namespace: the compiler rejects a private one there (`SymbolResolver::isPrivateDefinitionAllowed`).
     */
    fun findInNamespace(symbol: PhelSymbol, namespace: String, symbolName: String, publicOnly: Boolean): List<PsiElement> {
        val currentFile = symbol.containingFile

        return PhelNamespaceFiles.filesOf(symbol.project, namespace)
            .filter { it != currentFile }
            .flatMap { PhelDefinitionFinder.collectDefinitionsIn(it, symbolName) }
            .filterNot { publicOnly && PhelDefinitionPrivacy.isPrivateDefinition(it) }
    }
}
