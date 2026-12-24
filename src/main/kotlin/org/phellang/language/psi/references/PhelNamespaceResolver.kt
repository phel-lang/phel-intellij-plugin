package org.phellang.language.psi.references

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelAccess
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelRequireClauseAnalyzer
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

/** Resolves the name of a namespace to the `(ns ...)` forms that declare it. Empty for any other symbol. */
internal object PhelNamespaceResolver {
    fun resolve(symbol: PhelSymbol): List<PsiElement> {
        val list = listNamingWith(symbol) ?: return emptyList()
        val declarations = declarationsOf(symbol)

        // Itself first: another file may declare the same namespace.
        return if (PhelFormWalker.headText(list) == PhelNamespaceForm.NS) (listOf(symbol) + declarations).distinct()
        else declarations
    }

    /** Whether [symbol] is the name of a namespace, which never means a definition that is called the same. */
    fun isNamespaceName(symbol: PhelSymbol): Boolean = listNamingWith(symbol) != null

    /** The `(ns app.main ...)`, `(in-ns app.main)` or `(:require app.main)` in which [symbol] names a namespace. */
    private fun listNamingWith(symbol: PhelSymbol): PhelList? =
        PhelFormWalker.enclosingLists(symbol).firstOrNull()?.takeIf { list ->
            when (PhelFormWalker.headText(list)) {
                PhelNamespaceForm.NS, PhelNamespaceForm.IN_NS ->
                    PhelFormWalker.nameIntroducedBy(PhelPsiUtils.activeForms(list).getOrNull(1)) === symbol
                else -> isRequireClause(list) && isRequired(symbol, list)
            }
        }

    /** True for the `a.b` and the `c.d` of `(:require a.b :as b [c.d :refer [x]])`, also behind a `#_`. */
    private fun isRequired(symbol: PhelSymbol, clause: PhelList): Boolean {
        // The PhelAccess around the symbol is what stands in the clause.
        val form = if (symbol.parent is PhelAccess) symbol.parent else symbol
        val parent = form.parent
        if (parent is PhelVec) {
            return parent.parent === clause && PhelPsiUtils.activeForms(parent).firstOrNull() === form &&
                    PhelRequireClauseAnalyzer.namespaceReferringWith(clause, parent) == null
        }

        return parent === clause && PhelRequireClauseAnalyzer.specsIn(clause).none { it.aliasSymbol === symbol }
    }

    private fun declarationsOf(symbol: PhelSymbol): List<PsiElement> =
        PhelNamespaceFiles.filesOf(symbol.project, symbol.text)
            .mapNotNull(::ownDeclaration)
            .map(::navigationTarget)

    /** The `(ns ...)` form of [file], or null when it joins its namespace with `in-ns`. */
    private fun ownDeclaration(file: PhelFile): PhelList? =
        PhelNamespaceForm.findNamespaceDeclaration(file)?.takeIf { declaration ->
            PhelNamespaceForm.extractNamespaceFromDeclaration(declaration)
                ?.let(PhelNamespaceNames::normalizeNamespace) == PhelNamespaceForm.declaredNamespace(file)
        }

    private fun navigationTarget(nsDeclaration: PhelList): PsiElement {
        val nameForm = nsDeclaration.forms.getOrNull(1)
        return PhelPsiUtils.asSymbol(nameForm) ?: nsDeclaration
    }

    /** `(:require x)` in other code looks up a key. */
    private fun isRequireClause(list: PhelList): Boolean =
        PhelPsiUtils.asKeyword(PhelPsiUtils.activeForms(list).firstOrNull())?.text == ":require" &&
                PhelFormWalker.enclosingLists(list).firstOrNull()?.let(PhelFormWalker::headText) == PhelNamespaceForm.NS
}
