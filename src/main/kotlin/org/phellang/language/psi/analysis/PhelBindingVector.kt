package org.phellang.language.psi.analysis

import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelKeyword
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * What each entry of a let-like form's binding vector is: a pattern to bind, or something that is evaluated.
 *
 * | Form                     | Vector                                                                |
 * |--------------------------|-----------------------------------------------------------------------|
 * | `for`, `dofor`, `doseq`  | `[pattern :in coll]`, with `:when x`, `:let [...]`, `:reduce [acc x]` |
 * | `doseq`                  | `[pattern coll]` as well                                              |
 * | `foreach`                | `[value coll]` or `[key value coll]`                                  |
 * | `binding`, `with-redefs` | `[*var* value]`: they bind no local, the names are vars that exist    |
 * | every other              | `[pattern value ...]`                                                 |
 */
internal object PhelBindingVector {

    /** One entry, with the entries of a loop's `:let` and `:reduce` vectors listed like the loop's own. */
    data class Entry(val form: PhelForm, val isPattern: Boolean)

    private val REBINDING = setOf("binding", "with-redefs")
    private const val FOREACH = "foreach"
    private val LOOPS = setOf("for", "dofor", "doseq")
    private val LOOP_VERBS = setOf(":in", ":range", ":keys", ":pairs")
    private val BINDING_MODIFIERS = setOf(":let", ":reduce")

    /**
     * The entries of [vector] in the order they are evaluated, `#_`-discarded ones left out. In a macro's
     * template a `~name` is a value, whatever it stands for, and after a `~@names` nothing can be told apart.
     */
    fun entriesOf(vector: PhelVec): List<Entry> {
        val forms = PhelPsiUtils.activeForms(vector)
        val certain = forms.takeWhile { !hasPrefix(it, "~@") }

        return entriesOf(vector, certain).map { if (hasPrefix(it.form, "~")) it.copy(isPattern = false) else it } +
                forms.drop(certain.size).map { Entry(it, isPattern = false) }
    }

    private fun hasPrefix(form: PhelForm, prefix: String): Boolean = form.readerMacros.any { it.text == prefix }

    private fun entriesOf(vector: PhelVec, forms: List<PhelForm>): List<Entry> {
        return when (PhelFormWalker.enclosingCalls(vector).firstOrNull()?.let(PhelFormWalker::headText)) {
            in REBINDING -> forms.map { Entry(it, isPattern = false) }
            // A lone entry is a name whose collection is not written yet.
            FOREACH -> forms.mapIndexed { index, form -> Entry(form, isPattern = index == 0 || index < forms.lastIndex) }
            in LOOPS -> loopEntries(forms)
            else -> pairs(forms)
        }
    }

    private fun pairs(forms: List<PhelForm>): List<Entry> =
        forms.mapIndexed { index, form -> Entry(form, isPattern = index % 2 == 0) }

    private fun loopEntries(forms: List<PhelForm>): List<Entry> {
        val entries = ArrayList<Entry>()
        var i = 0

        while (i < forms.size) {
            val modifier = keywordOf(forms[i])
            val size = if (modifier == null && keywordOf(forms.getOrNull(i + 1)) in LOOP_VERBS) 3 else 2
            entries += Entry(forms[i], isPattern = modifier == null)

            for (argument in forms.drop(i + 1).take(size - 1)) {
                val nested = PhelFormWalker.unwrapped(argument) as? PhelVec
                if (modifier in BINDING_MODIFIERS && nested != null) entries += pairs(PhelPsiUtils.activeForms(nested))
                else entries += Entry(argument, isPattern = false)
            }
            i += size
        }

        return entries
    }

    private fun keywordOf(form: PhelForm?): String? = (form?.let(PhelFormWalker::unwrapped) as? PhelKeyword)?.text
}
