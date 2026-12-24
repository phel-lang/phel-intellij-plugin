package org.phellang.language.psi

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.utils.PhelPsiUtils

object PhelReferUtils {
    fun isInsideReferVector(element: PsiElement): Boolean {
        return getReferNamespace(element) != null
    }

    fun getReferNamespace(element: PsiElement): String? {
        val containingVec = PsiTreeUtil.getParentOfType(element, PhelVec::class.java) ?: return null

        val requireForm = PsiTreeUtil.getParentOfType(containingVec, PhelList::class.java) ?: return null

        val forms = requireForm.forms
        if (forms.isEmpty()) return null

        if (PhelPsiUtils.asKeyword(forms[0])?.text != ":require") return null

        // One clause can require several namespaces, so ask for the one that owns this vector.
        return PhelRequireClauseAnalyzer.namespaceReferringWith(requireForm, containingVec)
    }

    fun getAlreadyReferredSymbols(element: PsiElement): Set<String> =
        symbolsBeside(element).map { it.text }.toSet()

    /** True when an earlier entry of the `:refer` vector has the same name. What `#_` discards is no entry. */
    fun isDuplicateInReferVector(symbol: PhelSymbol): Boolean {
        val symbols = symbolsBeside(symbol)

        return symbols.take(symbols.indexOf(symbol).coerceAtLeast(0)).any { it.text == symbol.text }
    }

    /** The symbols of the vector around [element]. */
    private fun symbolsBeside(element: PsiElement): List<PhelSymbol> {
        val vector = PsiTreeUtil.getParentOfType(element, PhelVec::class.java) ?: return emptyList()

        return PhelPsiUtils.activeForms(vector).mapNotNull(PhelPsiUtils::asSymbol)
    }
}
