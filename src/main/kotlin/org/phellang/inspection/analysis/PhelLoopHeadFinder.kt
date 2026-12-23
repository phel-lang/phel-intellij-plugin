package org.phellang.inspection.analysis

import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelKeyword
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.utils.PhelPsiUtils

/** Finds what is wrong in the vector of a `for`, `dofor` or `doseq` (`PHEL005`). */
internal object PhelLoopHeadFinder {

    data class Problem(val element: PhelForm, val message: String)

    val LOOPS = setOf("for", "dofor", "doseq")
    private const val TAKES_PAIRS = "doseq"
    private val VERBS = setOf(":in", ":range", ":keys", ":pairs")
    private val MODIFIERS = setOf(":while", ":let", ":when", ":reduce")

    /** The first problem in [head], the vector of a [loop]: what follows it cannot be told apart. */
    fun problemIn(loop: String, head: PhelVec): Problem? {
        val forms = PhelPsiUtils.activeForms(head)
        var i = 0

        while (i < forms.size) {
            val form = forms[i]
            val keyword = keywordOf(form)
            val next = keywordOf(forms.getOrNull(i + 1))
            val takesVerb = keyword == null && next in VERBS

            when {
                keyword != null && keyword !in MODIFIERS ->
                    return Problem(form, "'$loop' has no modifier $keyword. Expected: ${MODIFIERS.joinToString()}")

                keyword == null && !takesVerb && loop != TAKES_PAIRS ->
                    return Problem(
                        form,
                        "'$loop' needs a verb after '${form.text}', as in [${form.text} :in coll]. Expected: ${VERBS.joinToString()}",
                    )

                loop == TAKES_PAIRS && forms.size < i + (if (takesVerb) 3 else 2) ->
                    return Problem(form, if (keyword == null) "Nothing to loop over for '${form.text}'" else "Nothing follows $keyword")
            }
            i += if (takesVerb) 3 else 2
        }

        return null
    }

    private fun keywordOf(form: PhelForm?): String? = (form?.let(PhelFormWalker::unwrapped) as? PhelKeyword)?.text
}
