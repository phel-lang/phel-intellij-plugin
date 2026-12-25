package org.phellang.language.psi.references

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementResolveResult
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.ResolveResult
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelKeyword
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelRequireClauseAnalyzer
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * The reference of what stands before the `/`: the `str` of `str/join` and of `::str/key`. It leads to the alias in the
 * `(:require ...)`, or without one to the name in the `(ns ...)` of the namespace.
 */
internal class PhelQualifierReference private constructor(element: PhelForm, range: TextRange) :
    PsiReferenceBase<PhelForm>(element, range, /* soft = */ true), PsiPolyVariantReference {

    private enum class Kind { ALIAS, LAST_PART, FULL_NAME, NONE }

    /** Read once: a rename may change the `(:require ...)`, which tells the kind, before this name. */
    private val kind: Kind by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val name = myElement
        val spec = findSpec()
        when {
            // `{:keys [app/id]}` takes `:app/id` out of a map, whatever has the alias `app`.
            name is PhelSymbol && PhelSymbolAnalyzer.isLocalBinding(name) -> Kind.NONE
            spec != null && spec.alias == value -> Kind.ALIAS
            spec != null && spec.alias == null && spec.defaultAlias == value -> Kind.LAST_PART
            // A keyword needs an alias: the reader rejects `::app.main/key`.
            name is PhelKeyword -> Kind.NONE
            else -> Kind.FULL_NAME
        }
    }

    override fun multiResolve(incompleteCode: Boolean): Array<ResolveResult> =
        PsiElementResolveResult.createResults(findTargets())

    override fun resolve(): PsiElement? = findTargets().firstOrNull()

    override fun isReferenceTo(element: PsiElement): Boolean = element is PhelSymbol && element in findTargets()

    private fun findTargets(): List<PsiElement> = when (kind) {
        Kind.NONE -> emptyList()
        Kind.ALIAS -> listOfNotNull(findSpec()?.aliasSymbol)
        Kind.LAST_PART, Kind.FULL_NAME ->
            PhelNamespaceResolver.declarationsOf(myElement.project, findSpec()?.namespace ?: value)
    }

    private fun findSpec(): PhelRequireClauseAnalyzer.Spec? =
        (myElement.containingFile as? PhelFile)?.let { PhelNamespaceUtils.findRequireSpec(it, value) }

    override fun handleElementRename(newElementName: String): PsiElement {
        val newQualifier =
            if (kind == Kind.LAST_PART) PhelNamespaceNames.extractShortNamespace(newElementName) else newElementName
        val token = PhelPsiUtils.tokenOf(myElement)
        val range = rangeInElement.shiftLeft(token.startOffsetInParent)
        PhelPsiUtils.changeToken(myElement, range.replace(token.text, newQualifier))

        return myElement
    }

    companion object {
        private const val AUTO_RESOLVED = "::"

        /** Null for `join` and for `php/strlen`. */
        fun of(symbol: PhelSymbol): PhelQualifierReference? =
            if (PhelInteropShorthands.isPhpQualified(symbol.text)) null else of(symbol, start = 0)

        /** Null for `::key`, and for `:str/key`, where `str` is no more than a part of the key. */
        fun of(keyword: PhelKeyword): PhelQualifierReference? =
            if (PhelPsiUtils.tokenOf(keyword).text.startsWith(AUTO_RESOLVED)) of(keyword, AUTO_RESOLVED.length) else null

        private fun of(element: PhelForm, start: Int): PhelQualifierReference? {
            val token = PhelPsiUtils.tokenOf(element)
            // As the compiler does: the name of `core//` is `/`.
            val slash = token.text.indexOf('/')
            if (slash <= start) return null

            return PhelQualifierReference(element, TextRange(start, slash).shiftRight(token.startOffsetInParent))
        }
    }
}
