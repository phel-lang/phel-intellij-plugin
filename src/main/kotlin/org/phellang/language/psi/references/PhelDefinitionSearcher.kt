package org.phellang.language.psi.references

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelDefinitionKind
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelReferUtils
import org.phellang.language.psi.PhelStandardLibraryFunctions
import org.phellang.language.psi.PhelStandardLibraryNamespaces.CORE_NAMESPACE
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelDefinitionPrivacy
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Finds the definitions of an unqualified name. As in the compiler, that is never a search of the whole project: only
 * the file's own namespace, or the one the name is `:refer`'d from, can have it.
 */
internal object PhelDefinitionSearcher {

    /** Each becomes a PHP class, which a protocol does not. */
    private val CLASSES = setOf(
        PhelDefinitionKind.STRUCT, PhelDefinitionKind.INTERFACE, PhelDefinitionKind.EXCEPTION, PhelDefinitionKind.ENUM,
        PhelDefinitionKind.RECORD, PhelDefinitionKind.TYPE,
    )

    fun findInCurrentFile(symbol: PhelSymbol, symbolName: String): List<PsiElement> =
        PhelDefinitionFinder.collectDefinitionsIn(symbol.containingFile, symbolName)

    /** What the namespace of [symbol]'s file defines, in this file and in the others, private definitions included. */
    fun findInOwnNamespace(symbol: PhelSymbol, symbolName: String): List<PsiElement> {
        val inFile = findInCurrentFile(symbol, symbolName)
        val file = symbol.containingFile as? PhelFile
        val namespace = file?.let(PhelNamespaceForm::declaredNamespace) ?: return inFile

        return inFile + findInNamespace(symbol, namespace, symbolName, publicOnly = false)
    }

    /**
     * The definitions of its own namespace that [symbol], a bare name, can mean. Phel reads a file from top to bottom,
     * so one further down does not hide a referred name or one of `phel.core`.
     */
    fun findOwnDefinitions(symbol: PhelSymbol): List<PsiElement> {
        val live = findInOwnNamespace(symbol, PhelPsiUtils.textWithoutDot(symbol)).filter(PhelDefinitionFinder::isLive)
        // In the `:refer [...]` itself the name is that of the other namespace.
        if (live.isEmpty() || PhelReferUtils.isInsideReferVector(symbol)) return emptyList()

        return if (isDefinedElsewhere(symbol) && live.none { isReadBefore(it, symbol) }) emptyList() else live
    }

    /**
     * The types of its own namespace that [name], in the type tag [tag], means. Those further down count too: `phel run`
     * looks for a class of PHP then, but an app of `phel build` finds the type.
     */
    fun findOwnTypes(tag: PhelSymbol, name: String): List<PhelSymbol> =
        findInOwnNamespace(tag, name).filterIsInstance<PhelSymbol>()
            // `Person?` and `->Person` lead to the `Person` that defines them.
            .filter { it.text == name && definesClass(it) && PhelDefinitionFinder.isLive(it) }

    fun definesClass(definition: PhelSymbol): Boolean =
        PhelDefinitionKind.fromKeyword(PhelPsiUtils.getDefiningKeyword(definition)) in CLASSES

    /** One is enough, such as a `(declare f)`. The metadata of a definition's own name knows the name too. */
    fun isReadBefore(definition: PsiElement, symbol: PhelSymbol): Boolean {
        if (definition.containingFile != symbol.containingFile) return true
        val list = PhelDefinitionFinder.definitionAround(definition) ?: return false

        return list.textOffset <= symbol.textOffset
    }

    /**
     * True when [symbol] means a definition of its own namespace, which hides a referred one and one of `phel.core`.
     * False in `phel.core` itself, as in Phel's own repository, where nothing is hidden.
     */
    fun isOwnName(symbol: PhelSymbol): Boolean = !isInCore(symbol) && findOwnDefinitions(symbol).isNotEmpty()

    /** True when the name of [symbol] can mean something else further up or down in its file. */
    fun dependsOnPosition(symbol: PhelSymbol): Boolean =
        findInCurrentFile(symbol, PhelPsiUtils.textWithoutDot(symbol)).isNotEmpty() && isDefinedElsewhere(symbol)

    /** True when a `:refer` takes the bare name [symbol] from another namespace, or `phel.core` has it. */
    fun isDefinedElsewhere(symbol: PhelSymbol): Boolean {
        val file = symbol.containingFile as? PhelFile ?: return false
        if (isInCore(symbol)) return false

        return PhelNamespaceUtils.findReferSource(file, PhelPsiUtils.textWithoutDot(symbol)) != null ||
                PhelStandardLibraryFunctions.namedBy(symbol) != null
    }

    private fun isInCore(symbol: PhelSymbol): Boolean =
        (symbol.containingFile as? PhelFile)?.let(PhelNamespaceForm::declaredNamespace) == CORE_NAMESPACE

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
