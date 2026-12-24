package org.phellang.inspection

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelLocalBindingScope
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.registry.PhelArity

/** Decides whether the arguments of a list can be counted: many lists are no call, or a macro changes their number. */
internal object PhelArityCallSite {
    private val REMOVED_METHOD_CALLS = setOf("php/->", "php/::")

    /**
     * The special forms that take a fixed number of arguments, which Phel 1.0 checks (`PHEL002`). The registry
     * documents `(if test then else?)`, where the last one reads as required.
     */
    private val SPECIAL_FORM_ARITIES: Map<String, List<PhelArity>> = buildMap {
        for (form in listOf("if", "if-not", "if-let", "if-some")) {
            put(form, PhelArity.parseAll("($form test then)\n($form test then else)"))
        }
        for (form in listOf("def", "def-", "defonce")) {
            put(form, PhelArity.parseAll("($form name)\n($form name value)\n($form name meta value)"))
        }
        for (form in listOf("quote", "var", "throw")) {
            put(form, PhelArity.parseAll("($form form)"))
        }
        for (form in listOf("when", "when-not", "when-let", "when-some", "when-first", "new")) {
            put(form, PhelArity.parseAll("($form first & body)"))
        }
        put("set!", PhelArity.parseAll("(set! target value)"))
    }

    /** Null when the registry's own signature will do. */
    fun specialFormArities(name: String): List<PhelArity>? = SPECIAL_FORM_ARITIES[name]

    fun shouldSkip(list: PhelList, head: PhelSymbol, name: String): Boolean {
        if (name in PhelSpecialForms.VARIADIC_HEADS && name !in SPECIAL_FORM_ARITIES) return true
        if (PhelInteropShorthands.isInteropCall(name)) return true

        if (PhelFormWalker.isInQuoteContext(list)) return true
        if (isMethodOfARemovedForm(list)) return true
        if (isThreadedArgList(list) || PhelParameterAnalyzer.isNamedFunction(list)) return true
        if (PhelLocalBindingScope.resolvesToLocalBinding(head, name)) return true

        return false
    }

    /**
     * The `(put :k v)` of `(php/-> m (put :k v))` names a PHP method, not core's `put`. Phel removed the form, and
     * [PhelSupersededFormInspection][org.phellang.inspection.deprecated.PhelSupersededFormInspection] reports that.
     */
    private fun isMethodOfARemovedForm(list: PhelList): Boolean {
        val parent = PhelFormWalker.enclosingLists(list).firstOrNull() ?: return false
        if (PhelFormWalker.headText(parent) !in REMOVED_METHOD_CALLS) return false

        return PhelPsiUtils.activeForms(parent).drop(2).any { PsiTreeUtil.isAncestor(it, list, false) }
    }

    /** Whether [list] is a step of a threading macro. `(-> x (f 1))` calls `f` with two arguments. */
    private fun isThreadedArgList(list: PhelList): Boolean {
        val macro = PhelFormWalker.enclosingCalls(list).firstOrNull() ?: return false
        if (PhelFormWalker.headText(macro) !in PhelSpecialForms.THREADING) return false

        return !PhelPsiUtils.activeForms(macro).first().textRange.contains(list.textRange.startOffset)
    }
}
