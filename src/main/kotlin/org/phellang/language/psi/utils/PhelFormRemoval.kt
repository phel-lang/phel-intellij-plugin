package org.phellang.language.psi.utils

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.util.elementType
import org.phellang.language.psi.PhelTypes
import org.phellang.language.psi.elements.PhelTokenSets

/**
 * Deletes forms from a list or a vector, with the whitespace on one side of them: no blank line stays behind, no two
 * forms run together, and no bracket ends up behind a line comment.
 */
internal object PhelFormRemoval {

    /** Deletes [first] to [last], two siblings, and everything between them. */
    fun remove(first: PsiElement, last: PsiElement) {
        val before = first.prevSibling as? PsiWhiteSpace
        val after = last.nextSibling as? PsiWhiteSpace
        val previous = PsiTreeUtil.skipWhitespacesBackward(first)
        val next = PsiTreeUtil.skipWhitespacesForward(last)

        val isLast = next == null || next.elementType in PhelTokenSets.CLOSING_BRACKETS
        val followsComment = previous.elementType == PhelTypes.LINE_COMMENT
        val commentIsBelow = next.elementType == PhelTypes.LINE_COMMENT && after.hasLineBreak()

        val takesAfter = !isLast && (followsComment ||
                opensContainer(previous) && !commentIsBelow ||
                before.hasLineBreak() && !after.hasLineBreak())
        val takesBefore = when {
            takesAfter -> false
            isLast -> !followsComment || after.hasLineBreak()
            else -> after != null
        }

        val from = before?.takeIf { takesBefore } ?: first
        val to = after?.takeIf { takesAfter } ?: last
        first.parent.node.removeRange(from.node, to.node.treeNext)
    }

    /** True for the `[` of a vector and for the head of a list: what follows it starts on the same line. */
    private fun opensContainer(previous: PsiElement?): Boolean =
        previous.elementType == PhelTypes.BRACKET1 ||
                previous != null && PsiTreeUtil.skipWhitespacesBackward(previous).elementType == PhelTypes.PAREN1

    private fun PsiWhiteSpace?.hasLineBreak(): Boolean = this != null && textContains('\n')
}
