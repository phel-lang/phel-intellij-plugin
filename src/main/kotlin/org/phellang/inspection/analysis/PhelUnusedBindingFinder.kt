package org.phellang.inspection.analysis

import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelBindingVector
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.utils.PhelPsiUtils

/** Finds the names a let-like form binds and then never reads. */
internal object PhelUnusedBindingFinder {

    /** In source order. Empty for a form without a body, which reads nothing. */
    fun unusedBindings(list: PhelList): List<PhelSymbol> {
        val forms = PhelPsiUtils.activeForms(list)
        if (forms.size < 2) return emptyList()

        val head = PhelPsiUtils.asSymbol(forms[0]) ?: return emptyList()
        if (head.text !in PhelSpecialForms.LET_LIKE || PhelFormWalker.isQuotedData(list)) return emptyList()

        val bindingVector = forms[1] as? PhelVec ?: return emptyList()
        val body = forms.drop(2)
        if (body.isEmpty()) return emptyList()

        return findUnused(PhelBindingVector.entriesOf(bindingVector), PhelSymbolTexts.of(body))
    }

    /**
     * Phel binds in order, so a value can only read names bound before it. Going back to front, [laterValues] holds
     * every name read after the current entry, by an `:or` in a pattern too.
     */
    fun findUnused(entries: List<PhelBindingVector.Entry>, bodySymbols: Set<String>): List<PhelSymbol> {
        val laterValues = HashSet<String>()
        val unused = ArrayList<PhelSymbol>()

        for (entry in entries.asReversed()) {
            if (!entry.isPattern) {
                laterValues += PhelSymbolTexts.of(listOf(entry.form))
                continue
            }

            // A pattern may destructure, so one entry can introduce several names.
            val targets = PhelDestructuringAnalyzer.boundSymbols(entry.form)
            for (target in targets.asReversed()) {
                val name = PhelDestructuringAnalyzer.localNameOf(target)
                if (isIntentionallyUnused(name)) continue

                if (name !in bodySymbols && name !in laterValues) unused.add(target)
            }
            laterValues += PhelSymbolTexts.of(listOf(entry.form), except = targets)
        }

        return unused.asReversed()
    }

    /** A leading `_` marks a name as unused on purpose, and `&` introduces a rest parameter. */
    private fun isIntentionallyUnused(name: String): Boolean =
        name.startsWith("_") || name.startsWith("&")
}
