package org.phellang.inspection.analysis

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelLocal
import org.phellang.language.psi.analysis.PhelLocals
import org.phellang.language.psi.analysis.PhelReadForms
import org.phellang.language.psi.utils.PhelPsiUtils

/** Finds bindings that reuse a name already bound by an enclosing form. */
internal object PhelShadowedBindingFinder {

    private val COUNTED = setOf(PhelLocal.Kind.LET_BINDING, PhelLocal.Kind.PARAMETER)

    /** In source order. */
    fun shadowedBindings(list: PhelList): List<PhelSymbol> {
        if (PhelFormWalker.headText(list) !in PhelSpecialForms.LET_LIKE) return emptyList()
        val bindingVector = PhelPsiUtils.activeForms(list).getOrNull(1) as? PhelVec ?: return emptyList()

        return PhelDestructuringAnalyzer.letBoundSymbols(bindingVector)
            .filter { isReportable(it.text) && hidesOneFromOutside(it, bindingVector) }
    }

    /** `_` discards a value, and `&` introduces a rest parameter. */
    private fun isReportable(name: String): Boolean = name != "_" && !name.startsWith("&")

    /**
     * `[x 1 x (inc x)]` binds a name again step by step, on purpose. The code that a macro's template writes does not
     * know the locals of the macro.
     */
    private fun hidesOneFromOutside(binding: PhelSymbol, bindingVector: PhelVec): Boolean =
        generateSequence(PhelLocals.of(binding)?.hidden) { it.hidden }.any {
            it.kind in COUNTED && !PsiTreeUtil.isAncestor(bindingVector, it.binder, true) &&
                PhelReadForms.quasiquoteDepth(it.binder) == PhelReadForms.quasiquoteDepth(binding)
        }
}
