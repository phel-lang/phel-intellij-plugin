package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.PsiFile
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelReaderConditional
import org.phellang.language.psi.PhelReaderConditionalSplice
import org.phellang.language.psi.PhelReaderMacro
import org.phellang.language.psi.elements.PhelTokenSets
import org.phellang.language.psi.utils.PhelPsiUtils

/** What Phel's reader sees of a file: which forms it reads at all, and which prefixes apply to them. */
internal object PhelReadForms {

    private const val QUASIQUOTE = "`"

    /** False for what the reader drops: a form after `#_`, and the branches a reader conditional does not take. */
    fun isRead(element: PsiElement): Boolean =
        !PhelPsiUtils.isDiscardedByFormComment(element) && pathToFile(element).all { (parent, child) ->
            !isReaderConditional(parent) || child === selectedBranch(parent)
        }

    fun isReaderConditional(element: PsiElement): Boolean =
        element is PhelReaderConditional || element is PhelReaderConditionalSplice

    /** False when one of the forms in [container] may stand for several or none, or a bracket is wrong or missing. */
    fun canBeCounted(container: PsiElement): Boolean =
        hasMatchingBrackets(container) && PhelPsiUtils.activeForms(container).none(::mayStandForSeveralForms)

    /**
     * False when a bracket of [container] is wrong or missing, or that of a form in it, which then holds what stands
     * behind it too.
     */
    fun hasMatchingBrackets(container: PsiElement): Boolean =
        container.lastChild?.node?.elementType in PhelTokenSets.CLOSING_BRACKETS && container.children.none(::endsInAMistake)

    /** The message for a missing bracket is the last thing in the form that lost it. */
    private fun endsInAMistake(element: PsiElement): Boolean =
        generateSequence(element) { it.lastChild }.any { it is PsiErrorElement }

    /** True when [form] may stand for several forms or none, so what surrounds it cannot be counted. */
    fun mayStandForSeveralForms(form: PhelForm): Boolean =
        holdsReaderConditional(form) || form.readerMacros.any { it.text == "~@" }

    /** True when the reader itself puts several forms, or none, in the place of [form]. */
    fun holdsReaderConditional(form: PhelForm): Boolean = isReaderConditional(form) || form.children.any(::isReaderConditional)

    /** How many quasiquotes [marker] is under, less one for each `~` and `~@` around it. */
    fun quasiquoteDepth(marker: PhelReaderMacro): Int = pathToFile(marker)
        .flatMap { (parent, child) -> (parent as? PhelForm)?.readerMacros.orEmpty().takeWhile { it.textOffset < child.textOffset } }
        .sumOf(::depthAddedBy)

    private fun depthAddedBy(prefix: PhelReaderMacro): Int = when (prefix.text) {
        QUASIQUOTE -> 1
        in PhelFormWalker.UNQUOTES -> -1
        else -> 0
    }

    /** The branch Phel takes: `:phel`, or `:default` without one. Null when neither is there. */
    private fun selectedBranch(conditional: PsiElement): PhelForm? {
        val branches = PhelPsiUtils.activeForms(conditional).chunked(2).filter { it.size == 2 }
        fun branchFor(platform: String) = branches.lastOrNull { it.first().text == platform }?.last()

        return branchFor(":phel") ?: branchFor(":default")
    }

    private fun pathToFile(element: PsiElement): List<Pair<PsiElement, PsiElement>> =
        generateSequence(element) { it.parent }.takeWhile { it !is PsiFile }.zipWithNext { child, parent -> parent to child }.toList()
}
