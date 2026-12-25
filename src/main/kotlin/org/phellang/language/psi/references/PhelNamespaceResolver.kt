package org.phellang.language.psi.references

import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelKeyword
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

/** Tells the name of a namespace, and an alias of one, from the name of a definition, and finds the `(ns ...)` of it. */
internal object PhelNamespaceResolver {

    private enum class Role { DECLARATION, NAME, ALIAS }

    /** The [declarationsOf] the namespace that [symbol] names. None for an alias, and null for any other symbol. */
    fun resolve(symbol: PhelSymbol): List<PsiElement>? = when (roleOf(symbol)) {
        // Itself first: another file may declare the same namespace.
        Role.DECLARATION -> (listOf(symbol) + declarationsOf(symbol.project, symbol.text)).distinct()
        Role.NAME -> declarationsOf(symbol.project, symbol.text)
        // It is declared where it stands.
        Role.ALIAS -> emptyList()
        null -> null
    }

    /** Whether [symbol] is the name of a namespace or an alias, which never means a definition that is called the same. */
    fun namesNamespace(symbol: PhelSymbol): Boolean = roleOf(symbol) != null

    /** Whether [symbol] is the `app.main` of an `(ns app.main ...)`. */
    fun isDeclaration(symbol: PhelSymbol): Boolean = roleOf(symbol) == Role.DECLARATION

    /** The names in the `(ns ...)` forms that declare [namespace], in either spelling. */
    fun declarationsOf(project: Project, namespace: String): List<PsiElement> =
        PhelNamespaceFiles.filesOf(project, namespace)
            .mapNotNull(::ownDeclaration)
            .map(::navigationTarget)

    /** What [symbol] is in the `(ns app.main ...)`, `(in-ns app.main)` or `(:require app.main :as main)` around it. */
    private fun roleOf(symbol: PhelSymbol): Role? {
        val list = PhelFormWalker.enclosingLists(symbol).firstOrNull() ?: return null

        return when (PhelFormWalker.headText(list)) {
            PhelNamespaceForm.NS -> Role.DECLARATION.takeIf { isNameIn(list, symbol) }
            PhelNamespaceForm.IN_NS -> Role.NAME.takeIf { isNameIn(list, symbol) }
            else -> if (isRequireClause(list)) roleInRequire(list, symbol) else null
        }
    }

    private fun isNameIn(list: PhelList, symbol: PhelSymbol): Boolean =
        PhelFormWalker.nameIntroducedBy(PhelPsiUtils.activeForms(list).getOrNull(1)) === symbol

    /** In `(:require a.b :as b [c.d :refer [x]])` the `a.b` and the `c.d` are names, also behind a `#_`. */
    private fun roleInRequire(clause: PhelList, symbol: PhelSymbol): Role? {
        val parent = PhelPsiUtils.formOf(symbol).parent
        if (parent === clause) {
            val isAlias = PhelRequireClauseAnalyzer.specsIn(clause).any { it.aliasSymbol === symbol }
            return if (isAlias) Role.ALIAS else Role.NAME
        }

        if (parent !is PhelVec || parent.parent !== clause) return null
        if (PhelRequireClauseAnalyzer.namespaceReferringWith(clause, parent) != null) return null
        val spec = PhelRequireClauseAnalyzer.specIn(parent) ?: return null

        return when (symbol) {
            spec.namespaceSymbol -> Role.NAME
            spec.aliasSymbol -> Role.ALIAS
            else -> null
        }
    }

    /** The `(ns ...)` form of [file], or null when it joins its namespace with `in-ns`. */
    private fun ownDeclaration(file: PhelFile): PhelList? =
        PhelNamespaceForm.findNamespaceDeclaration(file)?.takeIf { declaration ->
            PhelNamespaceForm.extractNamespaceFromDeclaration(declaration)
                ?.let(PhelNamespaceNames::normalizeNamespace) == PhelNamespaceForm.declaredNamespace(file)
        }

    private fun navigationTarget(nsDeclaration: PhelList): PsiElement =
        PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(nsDeclaration).getOrNull(1)) ?: nsDeclaration

    /** `(:require x)` in other code looks up a key. */
    private fun isRequireClause(list: PhelList): Boolean =
        (PhelPsiUtils.activeForms(list).firstOrNull() as? PhelKeyword)?.text == ":require" &&
                PhelFormWalker.enclosingLists(list).firstOrNull()?.let(PhelFormWalker::headText) == PhelNamespaceForm.NS
}
