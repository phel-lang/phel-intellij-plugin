package org.phellang.editor.paredit

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelHashFn
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.PhelReaderConditional
import org.phellang.language.psi.PhelReaderConditionalSplice
import org.phellang.language.psi.PhelSet
import org.phellang.language.psi.PhelTypes
import org.phellang.language.psi.PhelVec

internal object PhelPareditContainers {

    fun findEnclosingContainer(file: PsiFile, offset: Int): PsiElement? =
        candidatesAt(file, offset).firstNotNullOfOrNull { enclosingContainerOf(it) }

    /**
     * The nearest bracketed container at or above [element], or null if there is none below the
     * file. [element] itself counts, so a container passed in is returned unchanged.
     */
    fun enclosingContainerOf(element: PsiElement): PsiElement? {
        var current: PsiElement? = element
        while (current != null && current !is PsiFile) {
            if (isContainer(current)) return current
            current = current.parent
        }
        return null
    }

    /** What opens [container]: its first token, or both the namespace and the brace of `#:app{...}`. */
    fun openerOf(container: PsiElement): TextRange {
        val first = container.firstChild
        if (first.node.elementType != PhelTypes.NS_MAP_PREFIX) return first.textRange

        return TextRange(first.textRange.startOffset, first.nextSibling.textRange.endOffset)
    }

    fun findFormAtCaret(file: PsiFile, offset: Int): PhelForm? {
        for (candidate in candidatesAt(file, offset)) {
            val form = PsiTreeUtil.getParentOfType(candidate, PhelForm::class.java)
            if (form != null) return form
        }
        return null
    }

    fun isContainer(element: PsiElement): Boolean = when (element) {
        is PhelList, is PhelVec, is PhelMap, is PhelSet,
        is PhelHashFn, is PhelReaderConditional, is PhelReaderConditionalSplice -> true
        else -> false
    }

    private fun candidatesAt(file: PsiFile, offset: Int): List<PsiElement> = listOfNotNull(
        file.findElementAt(offset),
        if (offset > 0) file.findElementAt(offset - 1) else null,
    )
}
