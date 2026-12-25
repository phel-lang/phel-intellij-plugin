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
import org.phellang.language.psi.elements.PhelTokenSets

internal object PhelPareditContainers {

    fun findEnclosingContainer(file: PsiFile, offset: Int): PsiElement? =
        candidatesAt(file, offset).firstNotNullOfOrNull { enclosingContainerOf(it) }

    /** The nearest bracketed container at or above [element], or null when there is none in the file. */
    fun enclosingContainerOf(element: PsiElement): PsiElement? {
        var current: PsiElement? = element
        while (current != null && current !is PsiFile) {
            if (isContainer(current)) return current
            current = current.parent
        }
        return null
    }

    private val OPENERS = setOf(
        PhelTypes.PAREN1, PhelTypes.BRACKET1, PhelTypes.BRACE1, PhelTypes.HASH_BRACE, PhelTypes.HASH_PAREN,
        PhelTypes.READER_COND, PhelTypes.READER_COND_SPLICE,
    )

    /**
     * What opens [container]: its bracket, with the namespace of `#:app{...}`. The quote of `'(a b)` and the
     * metadata of `^:m [a b]` are children of the container too, and stand before it.
     */
    fun openerOf(container: PsiElement): TextRange? {
        val bracket = generateSequence(container.firstChild) { it.nextSibling }.firstOrNull { it.node.elementType in OPENERS } ?: return null
        val start = bracket.prevSibling?.takeIf { it.node.elementType == PhelTypes.NS_MAP_PREFIX } ?: bracket

        return TextRange(start.textRange.startOffset, bracket.textRange.endOffset)
    }

    /** The bracket that closes [container], or null when it has none. */
    fun closerOf(container: PsiElement): PsiElement? =
        container.lastChild?.takeIf { it.node.elementType in PhelTokenSets.CLOSING_BRACKETS }

    /** [openerOf] with the quote or metadata before it, which belong to the container and move with its bracket. */
    fun prefixedOpenerOf(container: PsiElement): TextRange? =
        openerOf(container)?.let { TextRange(formOf(container).textRange.startOffset, it.endOffset) }

    /** The node of [container] among its siblings: `#{...}`, `#(...)` and `#?(...)` have a form around it. */
    fun formOf(container: PsiElement): PsiElement = if (container is PhelForm) container else container.parent

    fun findFormAtCaret(file: PsiFile, offset: Int): PhelForm? {
        for (candidate in candidatesAt(file, offset)) {
            val form = PsiTreeUtil.getParentOfType(candidate, PhelForm::class.java)
            if (form != null) return form
        }
        return null
    }

    /** The form that [form] and what is written before it make together: `@counter` for its `counter`. */
    fun withPrefix(form: PhelForm): PhelForm =
        generateSequence(form) { it.parent as? PhelForm }
            .takeWhile { it === form || !isContainer(it) && it.textRange.endOffset == form.textRange.endOffset }
            .last()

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
