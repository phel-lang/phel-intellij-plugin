package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement
import org.phellang.language.psi.utils.PhelPsiUtils

/** Finds the calls a threading macro completes: `(-> x (f 1))` runs `(f x 1)`, one argument more than is written. */
internal object PhelThreadedSteps {

    private val EVERY_FORM = setOf("->", "->>", "some->", "some->>", "doto")
    private val FORM_AFTER_A_TEST = setOf("cond->", "cond->>")

    fun isStep(call: PsiElement): Boolean {
        val macro = PhelFormWalker.enclosingCalls(call).firstOrNull() ?: return false
        val head = PhelFormWalker.headText(macro)
        if (head !in EVERY_FORM && head !in FORM_AFTER_A_TEST) return false

        val written = PhelPsiUtils.activeForms(macro).indexOfFirst { PhelFormWalker.unwrapped(it) === call }
        if (written < 1) return false
        val position = if (isStep(macro)) written + 1 else written

        return if (head in EVERY_FORM) position >= 2 else position >= 3 && position % 2 == 1
    }
}
