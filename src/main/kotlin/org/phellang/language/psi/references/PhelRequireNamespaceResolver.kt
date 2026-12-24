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
 * Resolves the namespace at the head of a `(:require ...)` spec to the `(ns ...)` form of the module
 * it imports, so go-to-definition on an import jumps to that module — as it does in other languages.
 *
 * Returns an empty list when the symbol isn't a require head, letting the caller fall through to
 * ordinary symbol resolution.
 */
internal object PhelRequireNamespaceResolver {
    fun resolve(symbol: PhelSymbol): List<PsiElement> {
        if (!isRequireNamespaceHead(symbol)) return emptyList()

        val written = symbol.text?.takeIf { it.isNotEmpty() } ?: return emptyList()

        return PhelNamespaceFiles.filesOf(symbol.project, written)
            .mapNotNull(::ownDeclaration)
            .map(::navigationTarget)
    }

    /** The `(ns ...)` form of [file], which one that only joins its namespace with `in-ns` does not have. */
    private fun ownDeclaration(file: PhelFile): PhelList? =
        PhelNamespaceForm.findNamespaceDeclaration(file)?.takeIf { declaration ->
            PhelNamespaceForm.extractNamespaceFromDeclaration(declaration)
                ?.let(PhelNamespaceNames::normalizeNamespace) == PhelNamespaceForm.declaredNamespace(file)
        }

    /** The `(ns <name> ...)` name symbol to navigate to, falling back to the whole form. */
    private fun navigationTarget(nsDeclaration: PhelList): PsiElement {
        val nameForm = nsDeclaration.forms.getOrNull(1)
        return PhelPsiUtils.asSymbol(nameForm) ?: nsDeclaration
    }

    private fun isRequireNamespaceHead(symbol: PhelSymbol): Boolean {
        // A dot-separated namespace like `phel.string` parses as a PhelAccess form (the `.` is
        // interop-access syntax), so the node under the clause may be that wrapper, not the symbol.
        val node: PsiElement = if (symbol.parent is PhelAccess) symbol.parent else symbol
        val parent = node.parent

        // (:require foo\bar) / (:require phel.string) — namespace directly under the clause
        if (parent is PhelList && isRequireClause(parent)) return true

        // (:require [foo\bar :as fb]) — namespace is the vector spec's head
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
