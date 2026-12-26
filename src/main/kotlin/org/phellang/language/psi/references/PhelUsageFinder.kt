package org.phellang.language.psi.references

import com.intellij.openapi.util.Key
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.CachedValue
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.analysis.PhelLocals
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.language.psi.analysis.PhelTopLevelForm
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.files.filesSpelling
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi

/**
 * Finds the usages of a definition. Those of a local are the symbols that [PhelLocals] leads to it.
 * Those of a top-level definition are the symbols with its name in the files that can reach it.
 */
internal object PhelUsageFinder {

    private val SYMBOLS_BY_NAME_KEY: Key<CachedValue<Map<String, List<PhelSymbol>>>> = Key.create("phel.usages.symbolsByName")

    fun findUsages(symbol: PhelSymbol, symbolName: String): List<PsiElement> =
        if (PhelSymbolAnalyzer.isLocalBinding(symbol)) usagesOfLocal(symbol, symbolName)
        else usagesOfDefinition(symbol, symbolName)

    private fun usagesOfDefinition(symbol: PhelSymbol, symbolName: String): List<PsiElement> =
        (findInCurrentFile(symbol, symbolName) + findAcrossProject(symbol, symbolName) + findTags(symbol, symbolName))
            // A namespace or an alias `config` is no use of a definition `config`.
            .filterNot(PhelNamespaceResolver::namesNamespace)

    /** Another declaration of the name, such as a `let` that hides [symbol], is no usage. */
    private fun usagesOfLocal(symbol: PhelSymbol, symbolName: String): List<PsiElement> =
        symbolsNamed(symbol.containingFile, symbolName).filter { it !== symbol && PhelLocals.of(it)?.binder === symbol }

    /** Other definitions of the name are included, but neither [symbol] itself nor a local that hides it. */
    private fun findInCurrentFile(symbol: PhelSymbol, symbolName: String): List<PhelSymbol> {
        val containingFile = symbol.containingFile as? PhelFile ?: return emptyList()

        return symbolsNamed(containingFile, symbolName).filter { it !== symbol && PhelLocals.of(it) == null }
    }

    /** The type tags that mean the class that Phel makes of [definition]. */
    private fun findTags(definition: PhelSymbol, name: String): List<PhelSymbol> {
        val file = definition.containingFile as? PhelFile
        if (file == null || !PhelDefinitionSearcher.definesClass(definition)) return emptyList()
        val otherFiles = PhelNamespaceFiles.filesSharingNamespaceOf(file).asSequence().filter { it != file }

        return (sequenceOf(file) + filesSpelling(definition.project, otherFiles, name))
            .flatMap(PhelTopLevelForm::allIn)
            .flatMap(PhelTopLevelForm::symbols)
            .filter { name in it.text && PhelTypeTags.isTypeTag(it) }
            .filter { tag -> tag.references.any { it.isReferenceTo(definition) } }
            .toList()
    }

    /**
     * The symbols called [symbolName] in [file], qualified ones included, in document order.
     * Type tags are left out: `^map` names a type and never uses a `map`.
     */
    fun symbolsNamed(file: PsiFile, symbolName: String): List<PhelSymbol> =
        symbolsByName(file)[symbolName].orEmpty()

    private fun symbolsByName(file: PsiFile): Map<String, List<PhelSymbol>> =
        cachedPerPsi(file, SYMBOLS_BY_NAME_KEY) {
            PhelTopLevelForm.allIn(file)
                .flatMap(PhelTopLevelForm::symbols)
                .filterNot(PhelTypeTags::isTypeTag)
                .groupBy(PhelPsiUtils::getName)
        }

    /**
     * The uses in the other files of the namespace, and in the files that require it. No other file can reach the
     * definition. In these files every symbol with the name counts, even one that means something else.
     */
    private fun findAcrossProject(symbol: PhelSymbol, symbolName: String): List<PhelSymbol> {
        val file = symbol.containingFile as? PhelFile ?: return emptyList()
        val namespace = PhelNamespaceForm.declaredNamespace(file) ?: return emptyList()
        val project = symbol.project

        val reaching = (PhelNamespaceFiles.filesOf(project, namespace) + PhelNamespaceFiles.importersOf(project, namespace))
            .distinct()
            .filter { it != file }

        return filesSpelling(project, reaching.asSequence(), symbolName)
            .flatMap { symbolsNamed(it, symbolName) }
            .toList()
    }
}
