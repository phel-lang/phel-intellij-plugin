package org.phellang.refactoring.extract

import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelHashFn
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.analysis.PhelThreadedSteps
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

/** What Extract Variable and Extract Function share: the call to extract, whether it can move, and a name for it. */
internal object PhelExtraction {

    private const val LOOP = "loop"
    private const val RECUR = "recur"
    private const val NS = "ns"
    private val TRY_CLAUSES = setOf("catch", "finally")

    /**
     * The call the selection covers, or the one at the caret when nothing is selected. Null for anything
     * else: a bare name is a name already.
     *
     * `findCommonParent` over the selection ends on whatever node spans it, which for a partial
     * selection is the enclosing form: the nearest thing to what the user meant that is still a
     * valid expression.
     */
    fun callAt(editor: Editor, file: PhelFile): PhelList? {
        val selection = editor.selectionModel
        val spanned = if (selection.hasSelection()) {
            val start = file.findElementAt(selection.selectionStart) ?: return null
            val end = file.findElementAt(selection.selectionEnd - 1) ?: return null
            PsiTreeUtil.findCommonParent(start, end)
        } else {
            file.findElementAt(editor.caretModel.offset)
        }

        return PsiTreeUtil.getParentOfType(spanned, PhelForm::class.java, false) as? PhelList
    }

    /** Why [call] would not mean the same anywhere else, or null when it would. */
    fun obstacleTo(call: PhelList): String? = when {
        PhelFormWalker.isInsideQuote(call) -> "Code in a quote or a template cannot be extracted."
        isPartOfAForm(call) -> "This is a part of the form around it, not an expression."
        PhelThreadedSteps.isStep(call) -> "The threading macro around this call adds an argument to it."
        jumpsOut(call) -> "The 'recur' in this expression belongs to a loop or a function around it."
        else -> null
    }

    /** True when [call] reads the `%` of a `#(...)` around it. Without one, `%` is the function of `phel.core`. */
    fun usesArgumentFromOutside(call: PhelList): Boolean {
        if (PhelFormWalker.enclosingCalls(call).none { it is PhelHashFn }) return false

        return PsiTreeUtil.findChildrenOfType(call, PhelSymbol::class.java)
            .any { it.text.startsWith("%") && callsWithin(call, it).none { inner -> inner is PhelHashFn } }
    }

    /**
     * [base], or the first of `base2`, `base3` and so on that [text] does not mention.
     *
     * Deliberately blunt: any whole-word occurrence disqualifies a candidate, not just a binding.
     * The name is a placeholder the user types over, so over-avoiding costs nothing, while shadowing
     * a binding the extracted expression itself depends on would silently change what it means.
     */
    fun unusedName(base: String, text: String): String =
        generateSequence(1) { it + 1 }
            .map { if (it == 1) base else "$base$it" }
            .first { candidate -> !Regex("(?<![\\w-])${Regex.escape(candidate)}(?![\\w-])").containsMatchIn(text) }

    /** True for a list that is no call: a `catch`, an arity such as `([x] x)`, a method, or anything of an `ns` form. */
    private fun isPartOfAForm(call: PhelList): Boolean {
        if (PhelFormWalker.headText(call) in TRY_CLAUSES || PhelParameterAnalyzer.isNamedFunction(call)) return true
        val first = PhelPsiUtils.activeForms(call).firstOrNull()?.let(PhelFormWalker::unwrapped)
        if (first is PhelVec && PhelParameterAnalyzer.isParameterVector(first)) return true

        return PhelFormWalker.headText(call) == NS || PhelFormWalker.enclosingLists(call).any { PhelFormWalker.headText(it) == NS }
    }

    /** A `recur` goes back to the nearest loop or function around it. */
    private fun jumpsOut(call: PhelList): Boolean =
        PsiTreeUtil.findChildrenOfAnyType(call, false, PhelList::class.java)
            .filter { PhelFormWalker.headText(it) == RECUR }
            .any { recur -> callsWithin(call, recur).none(::isRecurTarget) }

    private fun isRecurTarget(call: PsiElement): Boolean =
        call !is PhelList || PhelFormWalker.headText(call) == LOOP || PhelParameterAnalyzer.declaresParameters(call)

    /** The calls around [element] up to [call], itself included. */
    private fun callsWithin(call: PhelList, element: PsiElement): Sequence<PsiElement> =
        PhelFormWalker.enclosingCalls(element).takeWhile { PsiTreeUtil.isAncestor(call, it, false) }
}
