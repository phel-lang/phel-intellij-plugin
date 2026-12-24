package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelHashFn
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelReaderConditional
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.utils.PhelPsiUtils

/** Finds the calls a threading macro completes: `(-> x (f 1))` runs `(f x 1)`, one argument more than is written. */
internal object PhelThreadedSteps {

    private val ADDS_IN_FRONT = setOf("->", "some->", "doto", "cond->")
    private val ADDS_AT_THE_END = setOf("->>", "some->>", "cond->>")

    /** True for what the macro passes its value to: `(f 1)`, and also `@(f 1)`, which runs `(deref x (f 1))`. */
    fun isStep(form: PsiElement): Boolean = macroPassingTo(form) != null

    /** True when [call] itself gets the value. With `@(f 1)` it goes to the `deref`. */
    fun isCompleted(call: PsiElement): Boolean = macroCompleting(call) != null

    /** True when the added argument moves the written ones, as that of `->` does and that of `->>` does not. */
    fun isCompletedInFront(call: PsiElement): Boolean = macroCompleting(call) in ADDS_IN_FRONT

    private fun macroCompleting(call: PsiElement): String? {
        val macro = macroPassingTo(call) ?: return null

        return if (withConditionals(call).any { it is PhelForm && it.readerMacros.isNotEmpty() }) null else macro
    }

    private fun macroPassingTo(form: PsiElement): String? {
        val macro = PsiTreeUtil.getParentOfType(form, PhelList::class.java, PhelHashFn::class.java) ?: return null
        val forms = PhelPsiUtils.activeForms(macro)
        val name = PhelPsiUtils.asSymbol(forms.firstOrNull())?.text
        if (name !in ADDS_IN_FRONT && name !in ADDS_AT_THE_END) return null

        val step = withConditionals(form).last()
        val written = forms.indexOfFirst { it === step }
        if (written < 1) return null
        val position = if (isCompletedInFront(macro)) written + 1 else written
        val isStep = if (name in PhelSpecialForms.CONDITIONAL_THREADING) position >= 3 && position % 2 == 1 else position >= 2

        return name.takeIf { isStep }
    }

    /** [form] and the `#?(...)` around it: the reader puts the branch it takes in the place of the conditional. */
    private fun withConditionals(form: PsiElement): Sequence<PsiElement> =
        generateSequence(form) { if (it.parent is PhelReaderConditional) it.parent.parent else null }
}
