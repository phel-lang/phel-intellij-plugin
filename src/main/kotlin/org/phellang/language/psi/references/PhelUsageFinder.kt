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
 * Finds the usages of a definition — the reverse direction of [PhelReference], taken when the
 * clicked symbol *is* the definition.
 *
 * The usages of a local binding (a parameter or `let` name) are the symbols that [PhelLocalScopeResolver]
 * leads to it. A top-level definition is searched for in the files that can reach it.
 *
 * Usages are matched by name, so every walk drops type tags: `^map` spells `map` but names a type, and is
 * never a usage of a definition or binding called `map`.
 */
internal object PhelUsageFinder {

    private val SYMBOLS_BY_NAME_KEY: Key<CachedValue<Map<String, List<PhelSymbol>>>> = Key.create("phel.usages.symbolsByName")

    fun findUsages(symbol: PhelSymbol, symbolName: String): List<PsiElement> =
        if (PhelSymbolAnalyzer.isLocalBinding(symbol)) usagesOfLocal(symbol, symbolName)
        else findInCurrentFile(symbol, symbolName) + findAcrossProject(symbol, symbolName)

    /** Usages only: another declaration of the name, such as a `let` that hides [symbol], is not one. */
    private fun usagesOfLocal(symbol: PhelSymbol, symbolName: String): List<PsiElement> {
        // The form that introduces a local holds all its uses: for the name of a `letfn` function the second one around it.
        val scope = PhelFormWalker.enclosingCalls(symbol).take(2).lastOrNull() ?: return emptyList()

        return symbolsNamed(symbol.containingFile, symbolName)
            .filter { PsiTreeUtil.isAncestor(scope, it, true) && localNamedBy(it, symbolName) === symbol }
            .filterNot(PhelSymbolAnalyzer::isDefinition)
    }

    /** The local that [symbol] reads or declares, or null. A qualified name never reads one. */
    private fun localNamedBy(symbol: PhelSymbol, symbolName: String): PsiElement? =
        if (PhelPsiUtils.getQualifier(symbol) == null) PhelLocalScopeResolver.resolve(symbol, symbolName) else null

    /** Both usages *and* other definitions in this file, but neither the symbol that was clicked nor a local that hides it. */
    private fun findInCurrentFile(symbol: PhelSymbol, symbolName: String): List<PsiElement> {
        val containingFile = symbol.containingFile as? PhelFile ?: return emptyList()

        return symbolsNamed(containingFile, symbolName).filter { it !== symbol && localNamedBy(it, symbolName) == null }
    }

    /**
     * The symbols in [file] that spell [symbolName], a qualified one by its name part, type tags
     * left out, in document order: the candidates every usage search here filters.
     *
     * Answered from one map built per file version. The search used to walk every symbol of the
     * file once per definition resolved, which was most of what resolving a file's definitions cost.
     */
    fun symbolsNamed(file: PsiFile, symbolName: String): List<PhelSymbol> =
        symbolsByName(file)[symbolName].orEmpty()

    private fun symbolsByName(file: PsiFile): Map<String, List<PhelSymbol>> =
        cachedPerPsi(file, SYMBOLS_BY_NAME_KEY) {
            PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java)
                .filterNot(PhelTypeTags::isTypeTag)
                .mapNotNull { symbol -> PhelPsiUtils.getName(symbol)?.let { it to symbol } }
                .groupBy({ it.first }, { it.second })
        }

    /**
     * The uses in other files: those of the definition's own namespace, and those that require it,
     * whether qualified, through an alias or `:refer`'d. No other file can reach the definition, so
     * a namespace that merely has a same-named symbol of its own is never searched; Rename used to
     * rewrite those too. A definition in a file with no namespace has no uses elsewhere.
     *
     * The narrowing is per file: within a file that does require the namespace, every symbol of the
     * name still counts, as before.
     */
    private fun findAcrossProject(symbol: PhelSymbol, symbolName: String): List<PsiElement> {
        val file = symbol.containingFile as? PhelFile ?: return emptyList()
        val namespace = PhelNamespaceForm.declaredNamespace(file) ?: return emptyList()
        val project = symbol.project

        return (PhelNamespaceFiles.filesOf(project, namespace) + PhelNamespaceFiles.importersOf(project, namespace))
            .distinct()
            .filter { it != file }
            // Fast reject without copying the text: a file that never spells the name cannot use it.
            .filter { StringUtil.contains(it.viewProvider.contents, symbolName) }
            .flatMap { symbolsNamed(it, symbolName) }
    }
}
