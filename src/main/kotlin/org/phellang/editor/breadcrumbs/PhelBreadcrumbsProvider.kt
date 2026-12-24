package org.phellang.editor.breadcrumbs

import com.intellij.lang.Language
import com.intellij.psi.PsiElement
import com.intellij.ui.breadcrumbs.BreadcrumbsProvider
import org.phellang.language.infrastructure.PhelLanguage
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.utils.PhelPsiUtils

/** The forms around the caret, shown at the editor's edge. Only forms that give context, not every list. */
class PhelBreadcrumbsProvider : BreadcrumbsProvider {

    override fun getLanguages(): Array<Language> = LANGUAGES

    /** For the lines that stick to the top of the editor, the IDE asks this about every form around every line. */
    override fun acceptElement(element: PsiElement): Boolean =
        element is PhelList && PhelFormWalker.headText(element) in CONTEXT_FORMS

    /** `(defn greet [name] ...)` is shown as `defn greet`. */
    override fun getElementInfo(element: PsiElement): String {
        val forms = PhelPsiUtils.activeForms(element)
        val head = PhelPsiUtils.asSymbol(forms.firstOrNull())?.text.orEmpty()
        val name = PhelPsiUtils.asSymbol(forms.getOrNull(1))?.text

        return if (head in PhelSpecialForms.NAME_DECLARING && name != null) "$head $name" else head
    }

    private companion object {
        val LANGUAGES: Array<Language> = arrayOf(PhelLanguage)

        val CONTEXT_FORMS: Set<String> = PhelSpecialForms.NAME_DECLARING + setOf(
            "let", "loop", "fn", "binding", "for", "foreach", "dofor", "doseq",
            "when", "when-not", "when-let", "when-some", "if-let", "if-some",
            "try", "catch", "finally", "case", "cond", "condp", "testing",
        )
    }
}
