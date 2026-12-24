package org.phellang.language.psi.references

import com.intellij.openapi.util.Key
import com.intellij.openapi.util.text.StringUtil
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi

/**
 * Finds the usages of a definition. Those of a local are the symbols that [PhelLocalScopeResolver] leads to it.
 * Those of a top-level definition are the symbols with its name in the files that can reach it.
 */
internal object PhelUsageFinder {

    private val SYMBOLS_BY_NAME_KEY: Key<CachedValue<Map<String, List<PhelSymbol>>>> = Key.create("phel.usages.symbolsByName")

    fun findUsages(symbol: PhelSymbol, symbolName: String): List<PsiElement> =
        if (PhelSymbolAnalyzer.isLocalBinding(symbol)) usagesOfLocal(symbol, symbolName)
        else findInCurrentFile(symbol, symbolName) + findAcrossProject(symbol, symbolName)

    /** Another declaration of the name, such as a `let` that hides [symbol], is no usage. */
    private fun usagesOfLocal(symbol: PhelSymbol, symbolName: String): List<PsiElement> {
        // All uses are in the form that introduces the local: for a `letfn` function, the second one around its name.
        val scope = PhelFormWalker.enclosingCalls(symbol).take(2).lastOrNull() ?: return emptyList()

        return symbolsNamed(symbol.containingFile, symbolName)
            .filter { PsiTreeUtil.isAncestor(scope, it, true) && localNamedBy(it, symbolName) === symbol }
            .filterNot(PhelSymbolAnalyzer::isDefinition)
    }

    /** The local that [symbol] reads or declares, or null. A qualified name never reads one. */
    private fun localNamedBy(symbol: PhelSymbol, symbolName: String): PsiElement? =
        if (PhelPsiUtils.getQualifier(symbol) == null) PhelLocalScopeResolver.resolve(symbol, symbolName) else null

    /** Other definitions of the name are included, but neither [symbol] itself nor a local that hides it. */
    private fun findInCurrentFile(symbol: PhelSymbol, symbolName: String): List<PsiElement> {
        val containingFile = symbol.containingFile as? PhelFile ?: return emptyList()

        return symbolsNamed(containingFile, symbolName).filter { it !== symbol && localNamedBy(it, symbolName) == null }
    }

    /**
     * The symbols called [symbolName] in [file], qualified ones included, in document order.
     * Type tags are left out: `^map` names a type and never uses a `map`.
     */
    fun symbolsNamed(file: PsiFile, symbolName: String): List<PhelSymbol> =
        symbolsByName(file)[symbolName].orEmpty()

    private fun symbolsByName(file: PsiFile): Map<String, List<PhelSymbol>> =
        cachedPerPsi(file, SYMBOLS_BY_NAME_KEY) {
            PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java)
                .filterNot(PhelTypeTags::isTypeTag)
                .groupBy(PhelPsiUtils::getName)
        }

    /**
     * The uses in the other files of the namespace, and in the files that require it. No other file can reach the
     * definition. In these files every symbol with the name counts, even one that means something else.
     */
    private fun findAcrossProject(symbol: PhelSymbol, symbolName: String): List<PsiElement> {
        val file = symbol.containingFile as? PhelFile ?: return emptyList()
        val namespace = PhelNamespaceForm.declaredNamespace(file) ?: return emptyList()
        val project = symbol.project

        return (PhelNamespaceFiles.filesOf(project, namespace) + PhelNamespaceFiles.importersOf(project, namespace))
            .distinct()
            .filter { it != file }
            // Without copying the text: a file that never spells the name cannot use it.
            .filter { StringUtil.contains(it.viewProvider.contents, symbolName) }
            .flatMap { symbolsNamed(it, symbolName) }
    }
}
