package org.phellang.inspection.deprecated

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelHashFn
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelReaderConditional
import org.phellang.language.psi.PhelReaderConditionalSplice
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypes
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Respells `(php/-> obj (method arg) field)` as `(.-field (.method obj arg))`.
 *
 * The result is a set of edits around the object and the arguments, which stay as they were written.
 * So their comments survive, and a `php/->` nested in them can still be rewritten afterwards.
 */
internal object PhelPhpArrowRewrite {

    data class Edit(val range: TextRange, val text: String)

    private class Member(val form: PhelForm, val name: PhelSymbol) {
        val call: PhelList? = form as? PhelList
        val head: String = if (call != null) ".${name.text}" else ".-${name.text}"
    }

    private val PHP_NAME = Regex("[A-Za-z_][A-Za-z0-9_]*")

    /** Macros that put the threaded value where the shorthand expects its object. */
    private val THREADS_AS_OBJECT = setOf("->", "some->", "doto")

    /** The edits for the call [arrow] heads, in document order, or null when what it calls is not certain. */
    fun editsFor(arrow: PhelSymbol): List<Edit>? {
        val call = PsiTreeUtil.getParentOfType(arrow, PhelList::class.java, PhelHashFn::class.java) ?: return null
        val forms = PhelPsiUtils.activeForms(call)
        if (forms.firstOrNull()?.textRange != arrow.textRange || !isClosed(call) || isQuoted(call)) return null

        val members = memberForms(call, forms).map { memberAt(it) ?: return null }
        if (members.isEmpty()) return null

        val heads = members.asReversed().joinToString(" (") { it.head }
        val next = outermostIn(call, arrow).nextSibling
        val separator = if (next is PsiWhiteSpace || next === members.first().form) "" else " "
        return listOf(Edit(arrow.textRange, heads + separator)) +
                members.flatMap { editsFor(it, isLast = it === members.last()) }
    }

    /** What [arrow]'s call reads after [edits]. */
    fun preview(arrow: PhelSymbol, edits: List<Edit>): String {
        val call = PsiTreeUtil.getParentOfType(arrow, PhelList::class.java, PhelHashFn::class.java) ?: return ""
        val text = StringBuilder(call.text)
        for ((range, replacement) in edits.asReversed()) {
            val local = range.shiftLeft(call.textRange.startOffset)
            text.replace(local.startOffset, local.endOffset, replacement)
        }
        return text.toString()
    }

    /** The last member needs no `)` of its own: the one that closed `(php/-> ...)` closes it. */
    private fun editsFor(member: Member, isLast: Boolean): List<Edit> {
        val form = member.form.textRange
        val gap = (member.form.prevSibling as? PsiWhiteSpace)?.takeIf { it.prevSibling !is PsiComment }
        val start = gap?.textRange?.startOffset ?: form.startOffset

        val call = member.call ?: return listOf(Edit(TextRange(start, form.endOffset), if (isLast) "" else ")"))

        val closing = TextRange(form.endOffset - 1, form.endOffset)
        val firstArgument = PsiTreeUtil.skipWhitespacesForward(outermostIn(call, member.name))?.textRange?.startOffset
            ?: closing.startOffset
        if (firstArgument == closing.startOffset) {
            return listOf(Edit(TextRange(start, if (isLast) closing.endOffset else closing.startOffset), ""))
        }

        val separator = if (gap == null && member.form.prevSibling is PsiWhiteSpace) "" else " "
        val opening = Edit(TextRange(start, firstArgument), separator)
        return if (isLast) listOf(opening, Edit(closing, "")) else listOf(opening)
    }

    /** The forms after the object, or after `php/->` itself when a macro threads the object in. */
    private fun memberForms(call: PsiElement, forms: List<PhelForm>): List<PhelForm> {
        val macro = macroThreadingInto(call)
        if (macro != null) return forms.drop(1).takeIf { macro in THREADS_AS_OBJECT && it.size == 1 }.orEmpty()
        if (isThreadedFromFurtherOut(call) || forms.getOrNull(1)?.let(::isOneForm) != true) return emptyList()

        return forms.drop(2)
    }

    /**
     * The macro that inserts a value into [form], a step of its own. `as->` is none: it names the value
     * instead, and its steps read as written.
     */
    private fun macroThreadingInto(form: PsiElement): String? {
        val parent = containerOf(form) as? PhelList ?: return null
        val macro = threadingHead(parent)?.takeIf { it != "as->" } ?: return null

        return macro.takeIf { PhelPsiUtils.activeForms(parent).drop(2).any { PsiTreeUtil.isAncestor(it, form, false) } }
    }

    /** In `(-> o (-> (php/-> x (m))))` and `(-> o #?(:phel (php/-> x (m))))`, `o` lands in the inner call. */
    private fun isThreadedFromFurtherOut(call: PsiElement): Boolean =
        generateSequence(containerOf(call)) { containerOf(it) }
            .takeWhile { isReaderConditional(it) || it is PhelList && threadingHead(it) != null }
            .any { macroThreadingInto(it) != null }

    private fun threadingHead(list: PhelList): String? =
        PhelPsiUtils.activeForms(list).firstOrNull()?.let(PhelFormWalker::symbolTextOf)?.takeIf { it in PhelSpecialForms.THREADING }

    private fun containerOf(form: PsiElement): PsiElement? =
        generateSequence(form.parent) { it.parent }.firstOrNull { it.node?.elementType != PhelTypes.FORM }

    /** `~@forms` and a reader conditional may stand for several forms, or for none. */
    private fun isOneForm(form: PhelForm): Boolean =
        !isReaderConditional(form) && form.children.none(::isReaderConditional) && form.readerMacros.none { it.text == "~@" }

    private fun isReaderConditional(element: PsiElement): Boolean =
        element is PhelReaderConditional || element is PhelReaderConditionalSplice

    /** Null for a computed member (`(~name 1)`), an unfinished one, or anything PHP would not take as a name. */
    private fun memberAt(form: PhelForm): Member? {
        if (form is PhelList && (form.firstChild.node.elementType != PhelTypes.PAREN1 || !isClosed(form))) return null
        val nameForm = if (form is PhelList) PsiTreeUtil.skipWhitespacesForward(form.firstChild) else form
        val name = PhelPsiUtils.asSymbol(nameForm) ?: return null

        return Member(form, name).takeIf { nameForm?.text == name.text && PHP_NAME.matches(name.text) }
    }

    private fun isClosed(call: PsiElement): Boolean = call.lastChild?.node?.elementType == PhelTypes.PAREN2

    private fun outermostIn(call: PsiElement, element: PsiElement): PsiElement =
        generateSequence(element) { it.parent }.first { it.parent === call }

    /** `'(php/-> o x)` is data. A `` ` `` template is not: what it expands to is code. */
    private fun isQuoted(call: PsiElement): Boolean = generateSequence(call) { it.parent }.any { element ->
        element is PhelForm && element.readerMacros.any { it.text == "'" } ||
                element is PhelList && PhelFormWalker.headText(element) == "quote"
    }
}
