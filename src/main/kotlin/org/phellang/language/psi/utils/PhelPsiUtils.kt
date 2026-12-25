package org.phellang.language.psi.utils

import com.intellij.openapi.util.Key
import com.intellij.openapi.util.text.StringUtil
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.impl.source.tree.LeafElement
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.*

object PhelPsiUtils {

    private val TOP_LEVEL_FORMS_KEY: Key<CachedValue<List<PhelForm>>> = Key.create("phel.topLevelForms")

    /** The symbol that [element] is or stands in. */
    fun symbolAround(element: PsiElement?): PhelSymbol? =
        PsiTreeUtil.getParentOfType(element, PhelSymbol::class.java, /* strict = */ false)

    /**
     * The symbol that [form] is, or null. Never cast a form to [PhelSymbol]: with a prefix, as in `'x` and `^int x`, the
     * symbol `x` is inside a [PhelAccess].
     */
    fun asSymbol(form: PsiElement?): PhelSymbol? = when (form) {
        is PhelSymbol -> form
        is PhelAccess -> form.symbol
        else -> null
    }

    /** The form that [symbol] makes with the prefixes before it: the whole `^int x` for its `x`. */
    fun formOf(symbol: PhelSymbol): PhelForm = symbol.parent as? PhelAccess ?: symbol

    /**
     * The forms of [container] without the ones `#_` discards. Use it to count arguments: `(push #_skip coll x)` has
     * two.
     */
    fun activeForms(container: PsiElement): List<PhelForm> = when (container) {
        is PhelFormContainer -> container.activeForms
        is PsiFile -> cachedPerPsi(container, TOP_LEVEL_FORMS_KEY) { readActiveForms(container) }
        else -> readActiveForms(container)
    }

    /** True when [element] is a form that `#_` discards, or is anywhere inside one. */
    fun isDiscardedByFormComment(element: PsiElement): Boolean = discardedFormAround(element) != null

    /** The form that `#_` discards and that [element] is or stands in, or null. */
    fun discardedFormAround(element: PsiElement): PhelForm? {
        var current: PsiElement? = element
        while (current != null && current !is PsiFile) {
            if (current is PhelForm && isDiscardedInParent(current)) return current
            current = current.parent
        }
        return null
    }

    private fun isDiscardedInParent(form: PhelForm): Boolean = activeForms(form.parent).none { it === form }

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

    /** The one token of [form], a symbol or a keyword. The quote of a `':key` stands before it in the keyword. */
    fun tokenOf(form: PhelForm): PsiElement = form.lastChild

    /**
     * Changes the text of the [tokenOf] a [form]. With `replace` the platform also formats the space around the form, and
     * `[a, b]` loses its comma.
     */
    fun changeToken(form: PhelForm, text: String) {
        (tokenOf(form).node as LeafElement).replaceWithText(text)
    }

    /** The head of the list around [symbol]: `defn` for the `foo` of `(defn foo [])`. */
    fun getDefiningKeyword(symbol: PhelSymbol): String? =
        PsiTreeUtil.getParentOfType(symbol, PhelList::class.java)?.let { asSymbol(activeForms(it).firstOrNull())?.text }

    /** As in `(file.phel:42)`. */
    fun getLocationString(element: PsiElement): String {
        val file = element.containingFile
        val line = StringUtil.offsetToLineNumber(file.viewProvider.contents, element.textOffset) + 1

        return "(${file.name}:$line)"
    }
}
