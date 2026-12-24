package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.utils.PhelPsiUtils

/** Finds the calls a threading macro completes: `(-> x (f 1))` runs `(f x 1)`, one argument more than is written. */
internal object PhelThreadedSteps {

    private val ADDS_IN_FRONT = setOf("->", "some->", "doto", "cond->")
    private val ADDS_AT_THE_END = setOf("->>", "some->>", "cond->>")

    fun isStep(call: PsiElement): Boolean = macroCompleting(call) != null

    /** True when the added argument moves the written ones, as that of `->` does and that of `->>` does not. */
    fun isCompletedInFront(call: PsiElement): Boolean = macroCompleting(call) in ADDS_IN_FRONT

    /** The name of the macro that [call] is a step of, or null. */
    private fun macroCompleting(call: PsiElement): String? {
        val macro = PhelFormWalker.enclosingCalls(call).firstOrNull() ?: return null
        val name = PhelFormWalker.headText(macro)
        if (name !in ADDS_IN_FRONT && name !in ADDS_AT_THE_END) return null

        val written = PhelPsiUtils.activeForms(macro).indexOfFirst { PhelFormWalker.unwrapped(it) === call }
        if (written < 1) return null
        val position = if (isCompletedInFront(macro)) written + 1 else written
        val isStep = if (name in PhelSpecialForms.CONDITIONAL_THREADING) position >= 3 && position % 2 == 1 else position >= 2

        return name.takeIf { isStep }
    }
}
