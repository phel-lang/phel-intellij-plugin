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

    /**
     * The unused binding targets of [list] in source order, or empty when [list] is not a let-like
     * form, has no binding vector, or has no body to read the bindings from.
     */
    fun unusedBindings(list: PhelList): List<PhelSymbol> {
        // activeForms, not forms: a `#_`-discarded form must not shift the head/binding-vector reads
        // or the name/value pairing inside the binding vector.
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
     * Walks the entries back to front so that, by the time a name is reached, [laterValues] already
     * holds every symbol used in the values after it, those of an `:or` in a pattern included. Phel
     * binds sequentially, so a value can only reference names introduced before it.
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

        // Collected back to front; reported top to bottom for a natural reading order.
        return unused.asReversed()
    }

    /** A leading `_` marks a deliberate throwaway, and `&` introduces a rest parameter. */
    private fun isIntentionallyUnused(name: String): Boolean =
        name.startsWith("_") || name.startsWith("&")
}
