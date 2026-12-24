package org.phellang.inspection.analysis

import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelBindingVector
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelReadForms
import org.phellang.language.psi.utils.PhelPsiUtils

/** Finds the name and value that can be deleted together, leaving a valid form. */
internal object PhelRemovableBinding {

    /** The others need the entry: `if-let` and `dotimes` take exactly one, and a `recur` counts those of a `loop`. */
    private const val LET = "let"

    /**
     * The name and the value of the binding [name] declares, or null when they cannot go: a destructured
     * name, a form other than `let`, a macro's template, or a vector whose pairs cannot be counted.
     */
    fun pairOf(name: PhelSymbol): Pair<PhelForm, PhelForm>? {
        val vector = PhelDestructuringAnalyzer.enclosingBindingVector(name)?.takeIf { it.isLetLike }?.vector ?: return null
        val let = PhelFormWalker.enclosingCalls(vector).firstOrNull() as? PhelList ?: return null
        if (PhelFormWalker.headText(let) != LET || PhelFormWalker.isInQuoteContext(let)) return null

        val entries = PhelBindingVector.entriesOf(vector)
        if (entries.any { PhelReadForms.mayStandForSeveralForms(it.form) }) return null

        return entries.zipWithNext()
            .firstOrNull { (target, value) -> target.isPattern && !value.isPattern && isPlainName(target.form, name) }
            ?.let { (target, value) -> target.form to value.form }
    }

    private fun isPlainName(form: PhelForm, name: PhelSymbol): Boolean =
        PhelPsiUtils.asSymbol(PhelFormWalker.unwrapped(form)) === name
}
