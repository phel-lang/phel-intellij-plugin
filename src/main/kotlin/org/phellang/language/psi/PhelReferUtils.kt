package org.phellang.language.psi

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.utils.PhelPsiUtils

object PhelReferUtils {
    @JvmStatic
    fun isInsideReferVector(element: PsiElement): Boolean {
        return getReferNamespace(element) != null
    }

    @JvmStatic
    fun getReferNamespace(element: PsiElement): String? {
        val containingVec = PsiTreeUtil.getParentOfType(element, PhelVec::class.java) ?: return null

        val requireForm = PsiTreeUtil.getParentOfType(containingVec, PhelList::class.java) ?: return null

        val forms = requireForm.forms
        if (forms.isEmpty()) return null

        if (PhelPsiUtils.asKeyword(forms[0])?.text != ":require") return null

        // One clause can require several namespaces, so the one that owns this vector is asked for.
        // The clause's first namespace symbol is what this used to take: in
        // `(:require app.util :as u lib.util :refer [count])` it checked `count` against `app.util`.
        return PhelRequireClauseAnalyzer.namespaceReferringWith(requireForm, containingVec)
    }

    @JvmStatic
    fun getAlreadyReferredSymbols(element: PsiElement): Set<String> =
        symbolsBeside(element).map { it.text }
            // The name the caret is in, with IntelliJ's placeholder at the end.
            .filterNot { "IntelliJIdeaRulezzz" in it }
            .toSet()

    /** True when [symbol] is in the `:refer` list before. One that `#_` discards is no name of the list. */
    @JvmStatic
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
