package org.phellang.refactoring.safedelete

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.search.GlobalSearchScope
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.language.psi.files.filesSpelling
import org.phellang.language.psi.files.phelFiles
import org.phellang.language.psi.references.PhelUsageFinder
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Same-named symbols that resolve to nothing: possible uses of a definition that the plugin cannot link to it.
 * One that resolves to another definition means something else, and is left out.
 */
internal object PhelUnseenUseFinder {

    fun find(definition: PhelSymbol, isInsideDeleted: (PsiElement) -> Boolean): List<PhelSymbol> {
        val name = PhelPsiUtils.getName(definition)
        val project = definition.project

        return filesSpelling(project, phelFiles(project, GlobalSearchScope.projectScope(project)), name)
            .flatMap { PhelUsageFinder.symbolsNamed(it, name).asSequence() }
            .filter { it !== definition }
            .filterNot { PhelSymbolAnalyzer.isDefinition(it) || isInsideDeleted(it) }
            .filterNot(::namesPhp)
            .filter(::resolvesToNothing)
            .toList()
    }

    /** `php/name` always does, and `(Person. "a")` when nothing in Phel has the name. */
    private fun namesPhp(symbol: PhelSymbol): Boolean = when (PhelPsiUtils.getQualifier(symbol)) {
        PhelNamespaceNames.PHP_INTEROP_QUALIFIER -> true
        null -> PhelPsiUtils.textWithoutDot(symbol) != symbol.text
        else -> false
    }

    private fun resolvesToNothing(symbol: PhelSymbol): Boolean =
        (symbol.reference as? PsiPolyVariantReference)?.multiResolve(false)?.isEmpty() == true
}
