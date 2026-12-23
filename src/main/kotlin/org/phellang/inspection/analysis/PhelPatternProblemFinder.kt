package org.phellang.inspection.analysis

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelAccess
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer.PairOrder
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.analysis.PhelReadForms
import org.phellang.language.psi.utils.PhelPsiUtils

/** Finds what cannot be bound where a `let` or a function binds names (`PHEL008`). */
internal object PhelPatternProblemFinder {

    data class Problem(val element: PsiElement, val message: String)

    private const val REST_MARKER = "&"

    fun problemsIn(list: PhelList): List<Problem> = buildList {
        if (PhelFormWalker.headText(list) in PhelSpecialForms.LET_LIKE) {
            val bindings = PhelPsiUtils.activeForms(list).getOrNull(1) as? PhelVec ?: return@buildList
            if (PhelPsiUtils.activeForms(bindings).any(PhelReadForms::mayStandForSeveralForms)) return@buildList
            PhelDestructuringAnalyzer.letPatterns(bindings).forEach { check(it) }
        } else if (PhelParameterAnalyzer.declaresParameters(list)) {
            PhelParameterAnalyzer.parameterVectorsOf(list).forEach { checkVector(it) }
        }
    }

    private fun MutableList<Problem>.check(pattern: PhelForm) {
        if (pattern.readerMacros.isNotEmpty() || PhelReadForms.mayStandForSeveralForms(pattern)) return
        when (val node = PhelFormWalker.unwrapped(pattern)) {
            is PhelVec -> checkVector(node)
            is PhelMap -> PhelDestructuringAnalyzer.pairsOf(node).forEach { checkPair(it) }
            is PhelSymbol, is PhelAccess -> checkName(node)
            else -> add(Problem(node, "Cannot bind '${node.text}'. Expected: a name, a vector or a map"))
        }
    }

    private fun MutableList<Problem>.checkPair(pair: PhelDestructuringAnalyzer.MapPair) {
        when (pair.order) {
            PairOrder.BINDING_FIRST -> check(pair.left)
            PairOrder.KEY_FIRST, PairOrder.AMBIGUOUS -> check(pair.right)
            PairOrder.UNBINDABLE ->
                add(Problem(pair.left, "Neither side of the pair '${pair.left.text} ${pair.right.text}' binds a name"))
        }
    }

    private fun MutableList<Problem>.checkVector(vector: PhelVec) {
        val entries = PhelPsiUtils.activeForms(vector)
        if (entries.any(PhelReadForms::mayStandForSeveralForms)) return
        val rest = entries.indexOfFirst { it.text == REST_MARKER }
        val named = entries.takeWhile { it.text != ":as" }
        if (rest >= 0 && named.size > rest + 2) add(Problem(entries[rest + 2], "Only one name can follow '&'"))

        (if (isPattern(vector)) named else entries).filter { it.text != REST_MARKER }.forEach { check(it) }
    }

    private fun MutableList<Problem>.checkName(name: PsiElement) {
        val symbol = PhelPsiUtils.asSymbol(name as? PhelForm) ?: return
        if (PhelPsiUtils.getQualifier(symbol) != null) add(Problem(symbol, "Cannot bind the qualified name '${symbol.text}'"))
    }

    /** `:as` names the whole value in a pattern, and is no parameter in `(fn [a :as b] ...)`. */
    private fun isPattern(vector: PhelVec): Boolean = !PhelParameterAnalyzer.isParameterVector(vector)
}
