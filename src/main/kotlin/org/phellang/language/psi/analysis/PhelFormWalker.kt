package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelAccess
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelHashFn
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Walking the enclosing forms of a symbol, and reading a form's head.
 *
 * Both are fiddly because a head or a parameter may be a bare [PhelSymbol] or the same symbol
 * wrapped in a [PhelAccess] (the reader's interop-access form), and because `.children` on a list
 * mixes forms with wrappers. Every analyzer needs this, and each used to re-derive it.
 */
internal object PhelFormWalker {

    private const val CASE = "case"

    /** The [PhelList] ancestors of [element], innermost first. */
    fun enclosingLists(element: PsiElement): Sequence<PhelList> = generateSequence(element.parent) { it.parent }
        .filterIsInstance<PhelList>()

    /** Every form around [element] that calls its first one, innermost first: `(let ...)`, and `#(let ...)` as well. */
    fun enclosingCalls(element: PsiElement): Sequence<PsiElement> = generateSequence(element.parent) { it.parent }
        .filter { it is PhelList || it is PhelHashFn }

    /**
     * The text of the first form in [call], `defn` for `(defn foo [])`, or null when that is no symbol.
     * A prefix such as the `` ` `` of `` `(let ...) `` is a child of the list too, and is skipped.
     */
    fun headText(call: PsiElement): String? = call.children.firstOrNull { it is PhelForm }?.let(::symbolTextOf)

    /** The symbol text of [element], whether it is a symbol, an access wrapper, or a form around one. */
    fun symbolTextOf(element: PsiElement): String? = PhelPsiUtils.asSymbol(element)?.text

    /**
     * True when [list] is data the compiler never evaluates: under a `'` or `` ` `` reader macro,
     * inside a `(quote ...)` or `(var ...)` form, or a constant of a `case`. Not a call there, and not a definition either: a
     * `` `(defn ~name [] ...) `` template defines nothing until the macro is expanded.
     */
    fun isInQuoteContext(list: PhelList): Boolean = isQuoted(list) || isInsideQuote(list)

    /** [isInQuoteContext], by a form around [element]: `'(a b)` as a whole is an expression, and the `(a)` of `'((a) b)` is none. */
    fun isInsideQuote(element: PsiElement): Boolean {
        for (form in generateSequence(element.parent) { it.parent }.takeWhile { it !is PsiFile }) {
            if (form is PhelForm && isQuoted(form)) return true
            if (form !is PhelList) continue

            val head = headText(form)
            if (head == "quote" || head == "var" || head == CASE && isCaseConstant(element, form)) return true
        }

        return false
    }

    private fun isQuoted(form: PhelForm): Boolean = form.readerMacros.any { it.text == "'" || it.text == "`" }

    /**
     * True when [element] is data that names nothing: under a `'`, in a `(quote ...)`, or a constant of a `case`. A `` ` `` template is
     * code to be, whose names have to exist, and a `~` puts code back into either.
     */
    fun isQuotedData(element: PsiElement): Boolean {
        for (form in generateSequence(element) { it.parent }) {
            if (form is PhelList && form !== element) {
                val head = headText(form)
                if (head == "quote" || head == CASE && isCaseConstant(element, form)) return true
            }
            if (form !is PhelForm) continue

            for (prefix in form.readerMacros.asReversed()) {
                when (prefix.text) {
                    "'" -> return true
                    "~", "~@" -> return false
                }
            }
        }

        return false
    }

    /** True in the `(a b)` of `(case x (a b) 1 :default)`: a constant, or a list of them, that [case] compares with. */
    private fun isCaseConstant(element: PsiElement, case: PhelList): Boolean {
        val forms = PhelPsiUtils.activeForms(case)
        val index = forms.indexOfFirst { PsiTreeUtil.isAncestor(it, element, false) }

        return index >= 2 && index % 2 == 0 && index < forms.lastIndex
    }

    /** True when [candidate] either IS [target] or is the form wrapper around it. */
    fun isSameOrWrapperOf(candidate: PsiElement?, target: PhelVec): Boolean =
        candidate != null && PhelPsiUtils.unwrapped(candidate) === target
}
