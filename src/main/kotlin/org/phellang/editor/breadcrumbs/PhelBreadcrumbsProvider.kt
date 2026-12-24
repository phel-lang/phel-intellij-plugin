package org.phellang.editor.breadcrumbs

import com.intellij.lang.Language
import com.intellij.psi.PsiElement
import com.intellij.ui.breadcrumbs.BreadcrumbsProvider
import org.phellang.language.infrastructure.PhelLanguage
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.utils.PhelPsiUtils

/** The forms around the caret, shown at the editor's edge. Only forms that give context, not every list. */
class PhelBreadcrumbsProvider : BreadcrumbsProvider {

    override fun getLanguages(): Array<Language> = arrayOf(PhelLanguage)

    override fun acceptElement(element: PsiElement): Boolean = crumbFor(element) != null

    override fun getElementInfo(element: PsiElement): String = crumbFor(element).orEmpty()

    private fun crumbFor(element: PsiElement): String? {
        val list = element as? PhelList ?: return null
        val forms = PhelPsiUtils.activeForms(list)
        val head = PhelPsiUtils.asSymbol(forms.firstOrNull())?.text ?: return null

        if (head !in CONTEXT_FORMS) return null

        // `(defn greet [name] ...)` is shown as `defn greet`.
        val name = forms.getOrNull(1)?.let { PhelPsiUtils.asSymbol(it) }?.text
        return if (head in PhelSpecialForms.NAME_DECLARING && name != null) "$head $name" else head
    }

    private companion object {
        val CONTEXT_FORMS: Set<String> = PhelSpecialForms.NAME_DECLARING + setOf(
            "let", "loop", "fn", "binding", "for", "foreach", "dofor", "doseq",
            "when", "when-not", "when-let", "when-some", "if-let", "if-some",
            "try", "catch", "finally", "case", "cond", "condp", "testing",
        )
    }
}
