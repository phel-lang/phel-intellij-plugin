package org.phellang.editor.paredit

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.utils.PhelPsiUtils

object PhelParedit {
    fun slurpForward(file: PsiFile, offset: Int): List<PhelTextEdit>? {
        val (container, nextForm) = containerWithNeighbour(file, offset) { siblings, range ->
            siblings.firstOrNull { it.textRange.startOffset >= range.endOffset }
        } ?: return null
        val close = container.lastChild ?: return null

        return listOf(
            PhelTextEdit.insert(nextForm.textRange.endOffset, close.text),
            PhelTextEdit.delete(close.textRange),
        )
    }

    fun barfForward(file: PsiFile, offset: Int): List<PhelTextEdit>? {
        val container = PhelPareditContainers.findEnclosingContainer(file, offset) ?: return null
        val close = container.lastChild ?: return null
        val children = PhelPsiUtils.activeForms(container)
        if (children.size < 2) return null

        val newCloseOffset = children[children.size - 2].textRange.endOffset
        return listOf(
            PhelTextEdit.delete(close.textRange),
            PhelTextEdit.insert(newCloseOffset, close.text),
        )
    }

    fun slurpBackward(file: PsiFile, offset: Int): List<PhelTextEdit>? {
        val (container, prevForm) = containerWithNeighbour(file, offset) { siblings, range ->
            siblings.lastOrNull { it.textRange.endOffset <= range.startOffset }
        } ?: return null
        val open = PhelPareditContainers.prefixedOpenerOf(container) ?: return null

        return listOf(
            PhelTextEdit.delete(open),
            PhelTextEdit.insert(prevForm.textRange.startOffset, open.substring(file.text)),
        )
    }

    fun barfBackward(file: PsiFile, offset: Int): List<PhelTextEdit>? {
        val container = PhelPareditContainers.findEnclosingContainer(file, offset) ?: return null
        val open = PhelPareditContainers.prefixedOpenerOf(container) ?: return null
        val children = PhelPsiUtils.activeForms(container)
        if (children.size < 2) return null

        val newOpenOffset = children[1].textRange.startOffset
        return listOf(
            PhelTextEdit.insert(newOpenOffset, open.substring(file.text)),
            PhelTextEdit.delete(open),
        )
    }

    fun wrap(file: PsiFile, offset: Int, open: Char, close: Char): List<PhelTextEdit>? {
        val form = PhelPareditContainers.findFormAtCaret(file, offset) ?: return null
        return listOf(
            PhelTextEdit.insert(form.textRange.endOffset, close.toString()),
            PhelTextEdit.insert(form.textRange.startOffset, open.toString()),
        )
    }

    fun splice(file: PsiFile, offset: Int): List<PhelTextEdit>? {
        val container = PhelPareditContainers.findEnclosingContainer(file, offset) ?: return null
        val open = PhelPareditContainers.openerOf(container) ?: return null
        val close = container.lastChild ?: return null
        if (close.textRange.startOffset < open.endOffset) return null

        return listOf(
            PhelTextEdit.delete(close.textRange),
            PhelTextEdit.delete(open),
        )
    }

    fun raise(file: PsiFile, offset: Int): List<PhelTextEdit>? {
        val form = PhelPareditContainers.findFormAtCaret(file, offset)?.let(PhelPareditContainers::withPrefix) ?: return null
        val container = PhelPareditContainers.enclosingContainerOf(form.parent) ?: return null
        // Without its `#_` the form would count again.
        if (form !in PhelPsiUtils.activeForms(form.parent)) return null

        return listOf(PhelTextEdit(PhelPareditContainers.formOf(container).textRange, form.text))
    }

    /**
     * The innermost container around the caret that has a [neighbour] among its siblings, with that form. A form
     * discarded by `#_` is passed over like a comment: a bracket next to it would change what the `#_` discards.
     */
    private fun containerWithNeighbour(
        file: PsiFile,
        offset: Int,
        neighbour: (siblings: List<PhelForm>, container: TextRange) -> PhelForm?,
    ): Pair<PsiElement, PhelForm>? {
        val containers = generateSequence(PhelPareditContainers.findEnclosingContainer(file, offset)) {
            PhelPareditContainers.enclosingContainerOf(it.parent)
        }

        return containers.firstNotNullOfOrNull { container ->
            val form = PhelPareditContainers.formOf(container)
            neighbour(PhelPsiUtils.activeForms(form.parent), form.textRange)?.let { container to it }
        }
    }
}
