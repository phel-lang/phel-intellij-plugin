package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelHashFn
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.utils.PhelPsiUtils

internal object PhelFormWalker {

    private const val CASE = "case"

    /** The [PhelList] ancestors of [element], innermost first. */
    fun enclosingLists(element: PsiElement): Sequence<PhelList> = generateSequence(element.parent) { it.parent }
        .filterIsInstance<PhelList>()

    /** The calls around [element], innermost first: `(let ...)`, and `#(let ...)` as well. */
    fun enclosingCalls(element: PsiElement): Sequence<PsiElement> = generateSequence(element.parent) { it.parent }
        .filter { it is PhelList || it is PhelHashFn }

    /** The first form in [call], the `defn` of `(defn foo [])`, or null when that is no symbol. */
    fun headSymbol(call: PsiElement): PhelSymbol? = PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(call).firstOrNull())

    fun headText(call: PsiElement): String? = headSymbol(call)?.text

    fun symbolTextOf(element: PsiElement): String? = PhelPsiUtils.asSymbol(element)?.text

    /**
     * True when the compiler does not evaluate [list]: it is under a `'` or `` ` ``, in a `(quote ...)` or `(var ...)`,
     * or a constant of a `case`. It is no call then, and no definition: `` `(defn ~name [] ...) `` defines nothing.
     */
    fun isInQuoteContext(list: PhelList): Boolean = isQuoted(list) || isInsideQuote(list)

    /**
     * Like [isInQuoteContext], but only for the forms around [element]: true for the `(a)` of `'((a) b)`, false for the
     * whole.
     */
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
     * True when [element] is data that names nothing: under a `'`, in a `(quote ...)`, or a constant of a `case`.
     * A `` ` `` template is not: the names in it have to exist. A `~` turns either back into code.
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

    fun isSameOrWrapperOf(candidate: PsiElement?, target: PhelVec): Boolean =
        candidate != null && PhelPsiUtils.unwrapped(candidate) === target
}
