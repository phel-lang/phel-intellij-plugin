package org.phellang.inspection.analysis

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelReaderMacro
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelBindingVector
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelReadForms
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

        return findUnused(PhelBindingVector.entriesOf(bindingVector), body)
    }

    /**
     * Phel binds in order, so a value can only read names bound before it. Going back to front, [laterForms] holds
     * everything that can read the current entry, and [laterNames] every name in it, by an `:or` in a pattern too.
     */
    fun findUnused(entries: List<PhelBindingVector.Entry>, body: List<PhelForm>): List<PhelSymbol> {
        val laterForms = body.toMutableList()
        val laterNames = HashSet(PhelSymbolTexts.of(body))
        val unused = ArrayList<PhelSymbol>()

        for (entry in entries.asReversed()) {
            if (!entry.isPattern) {
                laterForms += entry.form
                laterNames += PhelSymbolTexts.of(listOf(entry.form))
                continue
            }

            // A pattern may destructure, so one entry can introduce several names.
            val targets = PhelDestructuringAnalyzer.boundSymbols(entry.form)
            for (target in targets.asReversed()) {
                val name = PhelDestructuringAnalyzer.localNameOf(target)
                if (isIntentionallyUnused(name)) continue

                if (name !in laterNames && !isKnownToInsertedCode(target, laterForms)) unused.add(target)
            }
            laterForms += entry.form
            laterNames += PhelSymbolTexts.of(listOf(entry.form), except = targets)
        }

        return unused.asReversed()
    }

    /**
     * In a macro's template a `~form` puts in code that is not here, and that can read every name but an `x#`, which
     * Phel renames.
     */
    private fun isKnownToInsertedCode(target: PhelSymbol, laterForms: List<PhelForm>): Boolean {
        if (target.text.endsWith("#")) return false
        val depth = PhelReadForms.quasiquoteDepth(target)
        if (depth == 0) return false

        return laterForms.asSequence().flatMap { PsiTreeUtil.findChildrenOfType(it, PhelReaderMacro::class.java) }
            .any { it.text in PhelFormWalker.UNQUOTES && PhelReadForms.quasiquoteDepth(it) <= depth }
    }

    /** A leading `_` marks a name as unused on purpose, and `&` introduces a rest parameter. */
    private fun isIntentionallyUnused(name: String): Boolean =
        name.startsWith("_") || name.startsWith("&")
}
