package org.phellang.inspection.deprecated

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelHashFn
import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelReaderConditional
import org.phellang.language.psi.PhelReaderConditionalSplice
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypes
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Respells the interop forms Phel 0.52 removed as source.
 *
 * | Written                             | Respelled                      |
 * |-------------------------------------|--------------------------------|
 * | `(php/new Foo arg)`                 | `(new Foo arg)`                |
 * | `(php/-> obj (method arg) field)`   | `(.-field (.method obj arg))`  |
 * | `(php/:: Foo (method arg) field)`   | `(.-field (Foo/method arg))`   |
 * | `(php/:: Foo CONST)`                | `Foo/CONST`                    |
 * | `php/Foo::CONST`                    | `Foo/CONST`                    |
 *
 * The result is a set of edits around the object and the arguments, which stay as they were written.
 * So their comments survive, and a form nested in them can still be rewritten afterwards.
 */
internal object PhelPhpInteropRewrite {

    data class Edit(val range: TextRange, val text: String)

    private class Member(val form: PhelForm, val name: PhelSymbol) {
        val call: PhelList? = form as? PhelList
        val head: String = if (call != null) ".${name.text}" else ".-${name.text}"
    }

    private const val CLASS_MEMBER = "::"
    private val RELATIVE_CLASSES = setOf("self", "static", "parent")
    private val PHP_NAME = Regex("[A-Za-z_][A-Za-z0-9_]*")
    private val STATIC_PROPERTY = Regex("\\$[A-Za-z_][A-Za-z0-9_]*")

    /** Phel reads `Foo/bar` as a class member only for a class with a leading `\\` or capital. */
    private val CLASS_NAME = Regex("""(\\[A-Za-z_]|[A-Z])\w*(\\\w+)*""")

    /** Macros that put the threaded value where the shorthand expects its object. */
    private val THREADS_AS_OBJECT = setOf("->", "some->", "doto")
    private val THREADS_CONDITIONALLY = setOf("cond->", "cond->>")

    /** The edits for the call [head] opens, in document order, or null when what it calls is not certain. */
    fun editsFor(head: PhelSymbol): List<Edit>? {
        val call = callOf(head) ?: return null
        val forms = PhelPsiUtils.activeForms(call)
        if (forms.firstOrNull()?.textRange != head.textRange || !isClosed(call) || PhelFormWalker.isQuotedData(call)) return null

        return when (head.text) {
            "php/new" -> listOf(Edit(head.textRange, "new"))
            "php/->" -> instanceEdits(head, call, forms)
            "php/::" -> staticEdits(head, call, forms)
            else -> null
        }
    }

    /** True for `php/Foo::BAR` in code. Phel 1.0 takes only a function, a constant or a class after `php/`. */
    fun isClassMember(symbol: PhelSymbol): Boolean =
        symbol.text.startsWith(PhelInteropShorthands.PHP_QUALIFIER) && symbol.text != "php/::" &&
                CLASS_MEMBER in symbol.text && !PhelFormWalker.isQuotedData(symbol)

    /** `Foo/BAR` for `php/Foo::BAR`, the way the compiler's own message spells it, or null when it has no spelling. */
    fun classMemberSpelling(symbol: PhelSymbol): String? {
        val (className, member) = symbol.text.removePrefix(PhelInteropShorthands.PHP_QUALIFIER).split(CLASS_MEMBER, limit = 2)
        val segments = className.removePrefix("\\").split('\\', '.', '/')
        if (!segments.all(PHP_NAME::matches) || !PHP_NAME.matches(member.removePrefix("$"))) return null
        if (segments.first().lowercase() in RELATIVE_CLASSES) return null

        // Without the `\`, a lower-case name reads as a namespace, and a class from `(:use ...)` takes the name over.
        val isAbsolute = segments.first().first() !in 'A'..'Z' || segments.first() in usedClasses(symbol)
        val spelledClass = if (isAbsolute) segments.joinToString("\\", prefix = "\\") else segments.joinToString(".")

        return "$spelledClass/$member"
    }

    private fun usedClasses(symbol: PhelSymbol): Set<String> =
        (symbol.containingFile as? PhelFile)?.let(PhelNamespaceUtils::extractUsedClasses).orEmpty()

    /** What [head]'s call reads after [edits]. */
    fun preview(head: PhelSymbol, edits: List<Edit>): String {
        val call = callOf(head) ?: return ""
        val text = StringBuilder(call.text)
        for ((range, replacement) in edits.asReversed()) {
            val local = range.shiftLeft(call.textRange.startOffset)
            text.replace(local.startOffset, local.endOffset, replacement)
        }
        return text.toString()
    }

    private fun callOf(head: PhelSymbol): PsiElement? =
        PsiTreeUtil.getParentOfType(head, PhelList::class.java, PhelHashFn::class.java)

    private fun instanceEdits(arrow: PhelSymbol, call: PsiElement, forms: List<PhelForm>): List<Edit>? {
        val members = memberForms(call, forms).map { memberAt(it) ?: return null }
        if (members.isEmpty()) return null

        return listOf(headEdit(arrow, call, headsOf(members), members.first().form)) + memberEdits(members)
    }

    private fun staticEdits(colons: PhelSymbol, call: PsiElement, forms: List<PhelForm>): List<Edit>? {
        if (forms.size < 3 || macroThreadingInto(call) != null || isThreadedFromFurtherOut(call)) return null

        val classForm = forms[1]
        val first = memberAt(forms[2]) ?: staticPropertyAt(forms[2]) ?: return null
        val others = forms.drop(3).map { memberAt(it) ?: return null }
        if (!CLASS_NAME.matches(classForm.text)) return null

        val member = "${classForm.text}/${first.name.text}"
        if (first.call != null) {
            val heads = (others.asReversed().map { it.head } + member).joinToString(" (")
            return listOf(headEdit(colons, call, heads, classForm), removalOf(classForm)) + memberEdits(listOf(first) + others)
        }
        if (others.isEmpty()) return symbolEdit(call, member)?.let(::listOf)

        return listOf(headEdit(colons, call, headsOf(others), null), Edit(classForm.textRange, member), removalOf(first.form)) +
                memberEdits(others)
    }

    /** The outermost call is the last member, so the heads read from the last to the first. */
    private fun headsOf(members: List<Member>): String = members.asReversed().joinToString(" (") { it.head }

    /** [dropped] is a form whose own edit starts right after the head, so nothing can run into it. */
    private fun headEdit(head: PhelSymbol, call: PsiElement, text: String, dropped: PhelForm?): Edit {
        val next = outermostIn(call, head).nextSibling
        return Edit(head.textRange, if (next is PsiWhiteSpace || next === dropped) text else "$text ")
    }

    private fun memberEdits(members: List<Member>): List<Edit> =
        members.flatMap { editsFor(it, isLast = it === members.last()) }

    /**
     * [call] as the bare symbol [text], or null where that is not the same: heading a list, as in
     * `((php/:: Foo BAR) 1)`, it would name a method to call. Nor may it lose a comment or join a neighbour.
     */
    private fun symbolEdit(call: PsiElement, text: String): Edit? {
        if (call !is PhelList || isHeadOfAList(call)) return null

        // A reader macro in front of the call is its first child: `` `(php/:: Foo BAR) ``.
        val opening = generateSequence(call.firstChild) { it.nextSibling }.first { it.node.elementType == PhelTypes.PAREN1 }
        val contents = generateSequence(opening.nextSibling) { it.nextSibling }.takeWhile { it !== call.lastChild }
        if (contents.any { it !is PhelForm && it !is PsiWhiteSpace }) return null

        val range = TextRange(opening.textRange.startOffset, call.textRange.endOffset)
        val file = call.containingFile.viewProvider.contents
        val before = file.getOrNull(range.startOffset - 1)
        val after = file.getOrNull(range.endOffset)
        if (before != null && !before.isWhitespace() && before !in ",([{~@`") return null
        if (after != null && !after.isWhitespace() && after !in ",)]};") return null

        return Edit(range, text)
    }

    private fun isHeadOfAList(call: PsiElement): Boolean {
        val container = generateSequence(containerOf(call), ::containerOf).firstOrNull { !isReaderConditional(it) }
        if (container !is PhelList && container !is PhelHashFn) return false

        return PhelPsiUtils.activeForms(container).firstOrNull()?.let { PsiTreeUtil.isAncestor(it, call, false) } == true
    }

    private fun removalOf(form: PhelForm): Edit = Edit(TextRange(startWithGap(form), form.textRange.endOffset), "")

    /** Where [form] starts, with the space before it. Not after a comment, which needs its line break. */
    private fun startWithGap(form: PhelForm): Int =
        (form.prevSibling as? PsiWhiteSpace)?.takeIf { it.prevSibling !is PsiComment }?.textRange?.startOffset
            ?: form.textRange.startOffset

    /** The last member needs no `)` of its own: the one that closed `(php/-> ...)` closes it. */
    private fun editsFor(member: Member, isLast: Boolean): List<Edit> {
        val form = member.form.textRange
        val start = startWithGap(member.form)

        val call = member.call ?: return listOf(Edit(TextRange(start, form.endOffset), if (isLast) "" else ")"))

        val closing = TextRange(form.endOffset - 1, form.endOffset)
        val firstArgument = PsiTreeUtil.skipWhitespacesForward(outermostIn(call, member.name))?.textRange?.startOffset
            ?: closing.startOffset
        if (firstArgument == closing.startOffset) {
            return listOf(Edit(TextRange(start, if (isLast) closing.endOffset else closing.startOffset), ""))
        }

        val keepsGap = start == form.startOffset && member.form.prevSibling is PsiWhiteSpace
        val separator = if (keepsGap) "" else " "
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
     * instead, and its steps read as written. So do the tests of `(cond-> x test step test step)`.
     */
    private fun macroThreadingInto(form: PsiElement): String? {
        val parent = containerOf(form) as? PhelList ?: return null
        val macro = threadingHead(parent)?.takeIf { it != "as->" } ?: return null

        val position = PhelPsiUtils.activeForms(parent).indexOfFirst { PsiTreeUtil.isAncestor(it, form, false) }
        val isTest = macro in THREADS_CONDITIONALLY && position % 2 == 0

        return macro.takeIf { position >= 2 && !isTest }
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

    private fun staticPropertyAt(form: PhelForm): Member? =
        PhelPsiUtils.asSymbol(form)?.takeIf { STATIC_PROPERTY.matches(form.text) }?.let { Member(form, it) }

    private fun isClosed(call: PsiElement): Boolean = call.lastChild?.node?.elementType == PhelTypes.PAREN2

    private fun outermostIn(call: PsiElement, element: PsiElement): PsiElement =
        generateSequence(element) { it.parent }.first { it.parent === call }
}
