package org.phellang.editor.paredit

import com.intellij.lang.surroundWith.SurroundDescriptor
import com.intellij.lang.surroundWith.Surrounder
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.editor.paredit.surround.PhelBracketSurrounder
import org.phellang.language.psi.PhelForm

/** Surround With (Ctrl+Alt+T) over a selection of Phel forms. */
class PhelSurroundDescriptor : SurroundDescriptor {

    override fun getSurrounders(): Array<Surrounder> = arrayOf(
        PhelBracketSurrounder("(", ")", "( ) list"),
        PhelBracketSurrounder("[", "]", "[ ] vector"),
        PhelBracketSurrounder("{", "}", "{ } map"),
    )

    /** The whole forms in the selection: brackets that cut through a form would not balance. */
    override fun getElementsToSurround(file: PsiFile, startOffset: Int, endOffset: Int): Array<PsiElement> {
        if (startOffset >= endOffset) return PsiElement.EMPTY_ARRAY

        val start = file.findElementAt(startOffset) ?: return PsiElement.EMPTY_ARRAY
        val end = file.findElementAt(endOffset - 1) ?: return PsiElement.EMPTY_ARRAY

        val common = PsiTreeUtil.findCommonParent(start, end) ?: return PsiElement.EMPTY_ARRAY
        val selection = TextRange(startOffset, endOffset)
        // Brackets that are selected too belong to one of the forms. The file itself holds the top-level forms.
        val container = generateSequence(PhelPareditContainers.enclosingContainerOf(common)) {
            PhelPareditContainers.enclosingContainerOf(it.parent)
        }.firstOrNull { !hasBracketsIn(selection, it) } ?: file

        val covered = PsiTreeUtil.getChildrenOfType(container, PhelForm::class.java)?.filter { it.textRange in selection }
            ?: return PsiElement.EMPTY_ARRAY

        return covered.toTypedArray()
    }

    /** The quote or metadata in front of the brackets belongs to [container] too, and may be left out of [selection]. */
    private fun hasBracketsIn(selection: TextRange, container: PsiElement): Boolean {
        val opener = PhelPareditContainers.openerOf(container) ?: return false

        return TextRange(opener.endOffset - 1, container.textRange.endOffset) in selection
    }

    /** Other descriptors (live templates) stay available alongside these. */
    override fun isExclusive(): Boolean = false
}
