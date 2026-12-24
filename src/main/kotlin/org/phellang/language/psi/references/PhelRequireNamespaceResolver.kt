package org.phellang.language.psi.references

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelAccess
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Resolves the namespace of a `(:require ...)` spec to the `(ns ...)` forms that declare it.
 * Empty for any other symbol.
 */
internal object PhelRequireNamespaceResolver {
    fun resolve(symbol: PhelSymbol): List<PsiElement> {
        if (!isRequireNamespaceHead(symbol)) return emptyList()

        return PhelNamespaceFiles.filesOf(symbol.project, symbol.text)
            .mapNotNull(::ownDeclaration)
            .map(::navigationTarget)
    }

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

    private fun isRequireNamespaceHead(symbol: PhelSymbol): Boolean {
        // The PhelAccess around the symbol is what stands in the clause.
        val node: PsiElement = if (symbol.parent is PhelAccess) symbol.parent else symbol
        val parent = node.parent

        // (:require phel.string)
        if (parent is PhelList && isRequireClause(parent)) return true

        // (:require [phel.string :as str])
        if (parent is PhelVec) {
            val grandParent = parent.parent
            return grandParent is PhelList && isRequireClause(grandParent) && parent.forms.firstOrNull() === node
        }

        return false
    }

    private fun isRequireClause(list: PhelList): Boolean {
        return PhelPsiUtils.asKeyword(list.forms.firstOrNull())?.text == ":require"
    }
}
