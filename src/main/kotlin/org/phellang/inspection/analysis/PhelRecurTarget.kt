package org.phellang.inspection.analysis

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelHashFn
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.PhelReaderConditional
import org.phellang.language.psi.PhelReaderConditionalSplice
import org.phellang.language.psi.PhelSet
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelBindingVector
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.analysis.PhelReadForms
import org.phellang.language.psi.utils.PhelPsiUtils

/** Where a `recur` jumps back to, as far as the enclosing forms tell without expanding a macro. */
internal sealed interface PhelRecurTarget {

    /** A `loop` or a function that takes [argumentCount] values, or null when that is not known. */
    data class Frame(val argumentCount: Int?) : PhelRecurTarget

    /** Nothing: [reason] says what is in the way. */
    data class None(val reason: String) : PhelRecurTarget

    /** An unknown macro is around it, or a syntax error, which may be what separates it from its loop. */
    data object Unknown : PhelRecurTarget

    companion object {
        private const val LOOP = "loop"
        private const val LETFN = "letfn"
        private const val REST_MARKER = "&"
        private const val NOT_LAST = "it is not the last thing its loop or function does"

        /** Each runs its body in a PHP loop or a `try` block of its own, which a `recur` cannot leave. */
        private val BARRIERS = setOf("foreach", "doseq", "dotimes", "dofor", "for", "try", "catch", "finally")
        private val BRANCHES = setOf("if", "if-not", "if-let", "if-some")
        private val BODIES = setOf("do", "let", "when", "when-not", "when-let", "when-some", "when-first")
        private val LAST_ONLY = setOf("and", "or")
        private val CLAUSES = setOf("cond", "case", "condp")

        /** The compiler passes a method's `this` on by itself, except in `extend-type` and `extend-protocol`. */
        private val METHODS_WITH_IMPLICIT_THIS = PhelSpecialForms.TYPE_DECLARING + "reify"
        private val METHODS_WITH_EXPLICIT_THIS = setOf("extend-type", "extend-protocol")

        fun of(recur: PhelList): PhelRecurTarget {
            var child: PsiElement = recur

            for (parent in generateSequence(recur.parent) { it.parent }) {
                val target = when (parent) {
                    is PhelHashFn -> Frame(argumentCount = null)
                    is PhelVec -> when {
                        parent.parent is PhelReaderConditionalSplice -> Unknown
                        isBindingVector(parent) -> null
                        else -> None(NOT_LAST)
                    }

                    is PhelMap, is PhelSet -> None(NOT_LAST)
                    is PhelList -> targetIn(parent, child)
                    is PhelForm, is PhelReaderConditional, is PhelReaderConditionalSplice -> null
                    else -> None("no loop or function is around it")
                }
                if (target != null) return if (PsiTreeUtil.hasErrorElements(parent)) Unknown else target
                if (parent is PhelForm) child = parent
            }

            return Unknown
        }

        private fun isBindingVector(vector: PhelVec): Boolean =
            PhelFormWalker.enclosingLists(vector).firstOrNull()?.let { list ->
                PhelFormWalker.headText(list) in PhelSpecialForms.LET_LIKE + LETFN && PhelPsiUtils.activeForms(list).getOrNull(1) === vector
            } == true

        /** What [list] makes of a `recur` in its form [child], or null when it only passes it on. */
        private fun targetIn(list: PhelList, child: PsiElement): PhelRecurTarget? {
            val forms = PhelPsiUtils.activeForms(list)
            val head = PhelFormWalker.headText(list)
            val position = forms.indexOfFirst { it === child }
            val isLast = position == forms.lastIndex

            functionTarget(list, head, forms)?.let { return if (isLast) it else None(NOT_LAST) }

            return when (head) {
                in BARRIERS -> None("'$head' runs its body in a block of its own")
                LOOP -> if (isLast && position > 1) Frame(loopBindings(forms)) else None(NOT_LAST)
                in BODIES, in LAST_ONLY -> if (isLast && position > if (head in PhelSpecialForms.LET_LIKE) 1 else 0) null else None(NOT_LAST)
                in BRANCHES -> if (position == 1) None(NOT_LAST) else null
                in CLAUSES -> if (head != "cond" && position == 1) None(NOT_LAST) else null
                LETFN -> if (isLast) null else Unknown
                else -> Unknown
            }
        }

        private fun loopBindings(forms: List<PhelForm>): Int? =
            (forms.getOrNull(1) as? PhelVec)?.takeIf(PhelReadForms::canBeCounted)
                ?.let { vector -> PhelBindingVector.entriesOf(vector).count { it.isPattern } }

        /** The function whose body [list] is: a `fn` or `defn`, one of its arities, a method, or a `letfn` function. */
        private fun functionTarget(list: PhelList, head: String?, forms: List<PhelForm>): Frame? {
            if (head in PhelSpecialForms.FUNCTION_DEFINING) {
                return PhelParameterAnalyzer.findParameterVector(list)?.let { Frame(parameterCount(it)) }
            }
            val first = forms.firstOrNull()
            if (first is PhelVec && PhelParameterAnalyzer.isParameterVector(first)) return Frame(parameterCount(first))

            val parameters = forms.getOrNull(1) as? PhelVec ?: return null
            val holder = PhelFormWalker.enclosingLists(list).firstOrNull() ?: return null
            val holderHead = PhelFormWalker.headText(holder)

            return when {
                holderHead == LETFN && list.parent === PhelPsiUtils.activeForms(holder).getOrNull(1) -> Frame(parameterCount(parameters))
                list.parent !== holder -> null
                holderHead in METHODS_WITH_IMPLICIT_THIS -> Frame(parameterCount(parameters)?.minus(1))
                holderHead in METHODS_WITH_EXPLICIT_THIS -> Frame(parameterCount(parameters))
                else -> null
            }
        }

        private fun parameterCount(parameters: PhelVec): Int? =
            if (PhelReadForms.canBeCounted(parameters)) PhelPsiUtils.activeForms(parameters).count { it.text != REST_MARKER } else null
    }
}
