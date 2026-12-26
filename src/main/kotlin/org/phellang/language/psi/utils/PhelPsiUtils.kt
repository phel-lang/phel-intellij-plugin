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

    private val BEFORE_CONSTRUCTOR_DOT = ('a'..'z') + ('A'..'Z') + ('0'..'9') + '_' + '\\'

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

    /**
     * The text of [symbol] without the dot of a constructor call: `(t/Person. "a")` calls `t/Person`. The compiler
     * takes the dot off at the head of a call, and behind these characters only (`isConstructorShorthandName`).
     */
    fun textWithoutDot(symbol: PhelSymbol): String {
        val text = symbol.text
        if (text.length < 2 || !text.endsWith('.') || text[text.length - 2] !in BEFORE_CONSTRUCTOR_DOT) return text

        return if (isCalled(symbol)) text.dropLast(1) else text
    }

    /**
     * Also behind the value in a macro with an arrow: `(-> "a" Person.)` and `(some->> "a" Person.)` call `Person`.
     * With a prefix, as in `(@Person. 1)`, the head is a value.
     */
    private fun isCalled(symbol: PhelSymbol): Boolean {
        val form = formOf(symbol)
        val call = form.parent
        if (call !is PhelList && call !is PhelHashFn || form.readerMacros.isNotEmpty()) return false

        val forms = activeForms(call)
        val head = asSymbol(forms.firstOrNull())?.text.orEmpty()
        val position = forms.indexOf(form)

        return position == 0 || position > 1 && (head.endsWith("->") || head.endsWith("->>"))
    }

    /** The name without a qualifier and without the dot of a constructor call: `Person` for `t/Person.`. */
    fun getName(symbol: PhelSymbol): String = textWithoutDot(symbol).let { it.substring(nameStart(it)) }

    /** Where the name starts in the text of [symbol]: behind the `/` of a qualifier. */
    fun nameStart(symbol: PhelSymbol): Int = nameStart(symbol.text)

    private fun nameStart(text: String): Int {
        val slashIndex = text.lastIndexOf('/')

        return if (slashIndex > 0 && slashIndex < text.length - 1) slashIndex + 1 else 0
    }

    fun getQualifier(symbol: PhelSymbol): String? {
        val text = symbol.text

        val slashIndex = text.lastIndexOf('/')
        return if (slashIndex > 0) text.take(slashIndex) else null
    }

    fun getNameTextOffset(symbol: PhelSymbol): Int = symbol.textRange.startOffset + nameStart(symbol)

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
