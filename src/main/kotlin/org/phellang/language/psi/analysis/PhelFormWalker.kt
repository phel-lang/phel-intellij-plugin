package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelHashFn
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

internal object PhelFormWalker {

    const val QUOTE = "quote"
    const val CASE = "case"
    private const val COMMENT = "comment"
    val UNQUOTES = setOf("~", "~@")

    /** Everything [element] is in, innermost first, without the file and its folders. */
    fun ancestorsOf(element: PsiElement): Sequence<PsiElement> =
        generateSequence(element.parent) { it.parent }.takeWhile { it !is PsiFile }

    /** The [PhelList] ancestors of [element], innermost first. */
    fun enclosingLists(element: PsiElement): Sequence<PhelList> = ancestorsOf(element).filterIsInstance<PhelList>()

    /** True for what stands in a `(comment ...)`, which the compiler passes over. */
    fun isInComment(element: PsiElement): Boolean = enclosingLists(element).any { headText(it) == COMMENT }

    /** The calls around [element], innermost first: `(let ...)`, and `#(let ...)` as well. */
    fun enclosingCalls(element: PsiElement): Sequence<PsiElement> =
        ancestorsOf(element).filter { it is PhelList || it is PhelHashFn }

    /** The first form in [call], the `defn` of `(defn foo [])`, or null when that is no symbol. */
    fun headSymbol(call: PsiElement): PhelSymbol? = PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(call).firstOrNull())

    fun headText(call: PsiElement): String? = headSymbol(call)?.text

    /** The head without its namespace: `are` for `(t/are ...)`. */
    fun headName(call: PsiElement): String? = headSymbol(call)?.let(PhelPsiUtils::getName)

    fun symbolTextOf(element: PsiElement): String? = PhelPsiUtils.asSymbol(element)?.text

    /** The calls at the top of [file]: no list after a `#_`, and none under a quote. */
    fun topLevelCalls(file: PhelFile): List<PhelList> =
        PhelPsiUtils.activeForms(file).filterIsInstance<PhelList>().filterNot(::isInQuoteContext)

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
        for (form in ancestorsOf(element)) {
            if (form is PhelForm && isQuoted(form)) return true
            if (form !is PhelList) continue

            val head = headText(form)
            if (head == QUOTE || head == "var" || head == CASE && isCaseConstant(element, form)) return true
        }

        return false
    }

    private fun isQuoted(form: PhelForm): Boolean = form.readerMacros.any { it.text == "'" || it.text == "`" }

    /**
     * True when [element] is data that names nothing: under a `'`, in a `(quote ...)`, or a constant of a `case`.
     * A `` ` `` template is not: the names in it have to exist. A `~` turns either back into code.
     */
    fun isQuotedData(element: PsiElement): Boolean {
        for (form in sequenceOf(element) + ancestorsOf(element)) {
            if (form is PhelList && form !== element) {
                val head = headText(form)
                if (head == QUOTE || head == CASE && isCaseConstant(element, form)) return true
            }
            if (form !is PhelForm) continue

            for (prefix in form.readerMacros.asReversed()) {
                when (prefix.text) {
                    "'" -> return true
                    in UNQUOTES -> return false
                }
            }
        }

        return false
    }

    /**
     * The constants that [case] compares with: the `(a b)` of `(case x (a b) 1 :default)`. A threading macro adds the
     * `x` or the default itself.
     */
    fun caseConstantsIn(case: PsiElement): List<PhelForm> {
        val forms = PhelPsiUtils.activeForms(case)
        val positions = when {
            PhelThreadedSteps.isCompletedInFront(case) -> 1 until forms.lastIndex
            PhelThreadedSteps.isCompleted(case) -> 2..forms.lastIndex
            else -> 2 until forms.lastIndex
        }

        return positions.step(2).map(forms::get)
    }

    private fun isCaseConstant(element: PsiElement, case: PhelList): Boolean {
        val form = (sequenceOf(element) + ancestorsOf(element)).first { it.parent === case }

        return caseConstantsIn(case).any { it === form }
    }

    /** True for the `f` of `(defn f ...)`. The `~f` in the template of a macro reads a local instead. */
    fun isDefinedName(symbol: PhelSymbol): Boolean {
        val list = enclosingLists(symbol).firstOrNull() ?: return false

        return headName(list) in PhelSpecialForms.DEFINITION_FORMS &&
                nameIntroducedBy(PhelPsiUtils.activeForms(list).getOrNull(1)) === symbol
    }

    /** The symbol that [form] is, where the code introduces a name. Null for a `~name`, which reads one instead. */
    fun nameIntroducedBy(form: PhelForm?): PhelSymbol? =
        if (form == null || isUnquoted(form)) null else PhelPsiUtils.asSymbol(form)

    /** True for the `~name` and `~@names` of a template: what they stand for is known only when the macro runs. */
    fun isUnquoted(form: PhelForm): Boolean = form.readerMacros.any { it.text in UNQUOTES }
}
