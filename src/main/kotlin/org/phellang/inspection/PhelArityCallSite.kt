package org.phellang.inspection

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelLocalBindingScope
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.registry.PhelArity

/**
 * Decides whether a list is a real function call whose argument count can be checked, or one of the
 * many shapes where the textual count is untrustworthy or the head isn't a registry function.
 *
 * Every rule here exists to prevent a *false* arity warning; the arity check itself is in
 * [PhelArityMismatchInspection]. Kept separate because "is this even a call site" is a distinct
 * question from "does this call have the right number of arguments".
 */
internal object PhelArityCallSite {
    private val REMOVED_METHOD_CALLS = setOf("php/->", "php/::")

    /**
     * The arguments of the special forms that take a fixed number, which Phel 1.0 checks (`PHEL002`). The
     * registry documents `(if test then else?)`, where the last one reads as required.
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

    /** The arities of the special form [name], or null when the registry's own signature will do. */
    fun specialFormArities(name: String): List<PhelArity>? = SPECIAL_FORM_ARITIES[name]

    /** True when the arity check must not run for [list] with head [name]. */
    fun shouldSkip(list: PhelList, head: PhelSymbol, name: String, forms: List<PhelForm>): Boolean {
        if (name in PhelSpecialForms.VARIADIC_HEADS && name !in SPECIAL_FORM_ARITIES) return true
        if (PhelInteropShorthands.isInteropCall(name)) return true
        // The dummy identifier the platform injects at the caret mid-completion.
        if (name.contains("IntelliJIdeaRulezzz")) return true

        if (PhelFormWalker.isInQuoteContext(list)) return true
        if (isMethodOfARemovedForm(list)) return true
        if (isThreadedArgList(list) || PhelParameterAnalyzer.isNamedFunction(list)) return true
        if (PhelLocalBindingScope.resolvesToLocalBinding(head, name)) return true

        return false
    }

    /**
     * The `(put :k v)` of `(php/-> m (put :k v))` names a PHP method, not core's `put`. Phel removed the form,
     * which is reported as that; a second report about its arguments would be wrong.
     */
    private fun isMethodOfARemovedForm(list: PhelList): Boolean {
        val parent = PhelFormWalker.enclosingLists(list).firstOrNull() ?: return false
        if (PhelFormWalker.headText(parent) !in REMOVED_METHOD_CALLS) return false

        return PhelPsiUtils.activeForms(parent).drop(2).any { PsiTreeUtil.isAncestor(it, list, false) }
    }

    /**
     * True when [list] is an *argument* of a threading macro (`->`, `->>`, `as->`, `some->`, …). The
     * macro shifts the runtime argument count, so the textual count can't be trusted.
     */
    private fun isThreadedArgList(list: PhelList): Boolean {
        val macro = PhelFormWalker.enclosingCalls(list).firstOrNull() ?: return false
        if (PhelFormWalker.headText(macro) !in PhelSpecialForms.THREADING) return false

        // [list] is an argument (not the head form) of the threading macro.
        return !PhelPsiUtils.activeForms(macro).first().textRange.contains(list.textRange.startOffset)
    }
}
