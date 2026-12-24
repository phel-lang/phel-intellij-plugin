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
    fun getAlreadyReferredSymbols(element: PsiElement): Set<String> {
        val containingVec = PsiTreeUtil.getParentOfType(element, PhelVec::class.java) ?: return emptySet()

        val symbols = PsiTreeUtil.findChildrenOfType(containingVec, PhelSymbol::class.java)

        return symbols.mapNotNull { symbol ->
            val text = symbol.text
            // Skip the dummy completion identifier (IntelliJIdeaRulezzz)
            if (text != null && !text.contains("IntelliJIdeaRulezzz")) {
                text
            } else {
                null
            }
        }.toSet()
    }

    @JvmStatic
    fun isDuplicateInReferVector(symbol: PhelSymbol): Boolean {
        val symbolName = symbol.text ?: return false
        val containingVec = PsiTreeUtil.getParentOfType(symbol, PhelVec::class.java) ?: return false

        val allSymbols = PsiTreeUtil.findChildrenOfType(containingVec, PhelSymbol::class.java)

        for (otherSymbol in allSymbols) {
            if (otherSymbol === symbol) {
                return false
            }

            if (otherSymbol.text == symbolName) {
                return true
            }
        }

        return false
    }
}
