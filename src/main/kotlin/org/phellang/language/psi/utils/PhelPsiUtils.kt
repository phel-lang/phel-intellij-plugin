package org.phellang.language.psi.utils

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.*

object PhelPsiUtils {
    fun findTopmostSymbol(element: PsiElement?): PhelSymbol? {
        if (element == null) return null

        var symbol: PhelSymbol? = when (element) {
            is PhelSymbol -> element
            else -> PsiTreeUtil.getParentOfType(element, PhelSymbol::class.java)
        }

        while (symbol != null) {
            val parentSymbol = PsiTreeUtil.getParentOfType(symbol, PhelSymbol::class.java) ?: break
            symbol = parentSymbol
        }

        return symbol
    }

    /**
     * The symbol that [form] is, or null. Never cast a form to [PhelSymbol]: the grammar puts every symbol inside a
     * [PhelAccess], except the tag of a `^tag`.
     *
     * Prefixes are skipped: the result is `x` for `'x` and for `^int x`. A container is not looked into:
     * `((get spec :x) y)` has no head symbol.
     */
    fun asSymbol(form: PsiElement?): PhelSymbol? {
        return when (form) {
            null -> null
            is PhelSymbol -> form
            is PhelAccess -> form.symbol
            is PhelList, is PhelVec, is PhelMap -> null
            else -> form.children.firstNotNullOfOrNull { it as? PhelSymbol ?: (it as? PhelAccess)?.symbol }
        }
    }

    /**
     * The node that says what [form] is.
     *
     * A prefix, as in `^int x` or `'sym`, is a child of that node and does not wrap it. The generic `form` node stands
     * only around a set, a `#(...)` and a reader conditional. A container is not looked into: `[{:id id}]` is a vector.
     */
    fun unwrapped(form: PsiElement): PsiElement {
        if (form.node?.elementType == PhelTypes.FORM) {
            form.children.firstOrNull { it is PhelForm }?.let { return unwrapped(it) }
        }

        return form
    }

    fun asKeyword(form: PsiElement?): PhelKeyword? {
        return when (form) {
            null -> null
            is PhelKeyword -> form
            is PhelList, is PhelVec, is PhelMap -> null
            else -> form.children.firstNotNullOfOrNull { it as? PhelKeyword }
        }
    }

    /**
     * The forms of [container] without the ones `#_` discards. Use it to count arguments: `(push #_skip coll x)` has
     * two.
     *
     * A `#_` is a leaf in front of the form it discards, and the form stays in the tree. They stack: `#_#_` discards
     * two.
     */
    fun activeForms(container: PsiElement): List<PhelForm> {
        val result = mutableListOf<PhelForm>()
        forEachChildForm(container) { form, discarded -> if (!discarded) result.add(form) }
        return result
    }

    /** True when [element] is a form that `#_` discards, or is anywhere inside one. */
    fun isDiscardedByFormComment(element: PsiElement): Boolean {
        var current: PsiElement? = element
        while (current != null && current !is PsiFile) {
            if (current is PhelForm && isDiscardedInParent(current)) return true
            current = current.parent
        }
        return false
    }

    private fun isDiscardedInParent(form: PhelForm): Boolean {
        val parent = form.parent ?: return false
        var result = false
        forEachChildForm(parent) { child, discarded -> if (child === form) result = discarded }
        return result
    }

    private inline fun forEachChildForm(container: PsiElement, action: (PhelForm, Boolean) -> Unit) {
        var pendingDiscards = 0
        var child = container.firstChild
        while (child != null) {
            when {
                child.node?.elementType == PhelTypes.FORM_COMMENT -> pendingDiscards++
                child is PhelForm -> {
                    val discarded = pendingDiscards > 0
                    if (discarded) pendingDiscards--
                    action(child, discarded)
                }
            }
            child = child.nextSibling
        }
    }

    fun getName(symbol: PhelSymbol): String {
        val text = symbol.text

        val slashIndex = text.lastIndexOf('/')
        return if (slashIndex > 0 && slashIndex < text.length - 1) {
            text.substring(slashIndex + 1)
        } else {
            text
        }
    }

    fun getQualifier(symbol: PhelSymbol): String? {
        val text = symbol.text

        val slashIndex = text.lastIndexOf('/')
        return if (slashIndex > 0) text.take(slashIndex) else null
    }

    fun getNameTextOffset(symbol: PhelSymbol): Int {
        val text = symbol.text

        val slashIndex = text.lastIndexOf('/')
        return if (slashIndex > 0 && slashIndex < text.length - 1) {
            symbol.textRange.startOffset + slashIndex + 1
        } else {
            symbol.textRange.startOffset
        }
    }

    /** The head of the list around [symbol]: `defn` for the `foo` of `(defn foo [])`. */
    fun getDefiningKeyword(symbol: PhelSymbol): String? {
        val containingList = PsiTreeUtil.getParentOfType(symbol, PhelList::class.java) ?: return null
        val firstForm = PsiTreeUtil.findChildOfType(containingList, PhelForm::class.java) ?: return null
        return PsiTreeUtil.findChildOfType(firstForm, PhelSymbol::class.java)?.text
    }

    /** Counted from 1. */
    fun getLineNumber(element: PsiElement): Int {
        val fileText = element.containingFile.text
        val offset = element.textOffset
        var lineNumber = 1
        var i = 0
        while (i < offset && i < fileText.length) {
            if (fileText[i] == '\n') lineNumber++
            i++
        }
        return lineNumber
    }

    /** As in `(file.phel:42)`. */
    fun getLocationString(element: PsiElement): String =
        "(${element.containingFile.name}:${getLineNumber(element)})"
}
