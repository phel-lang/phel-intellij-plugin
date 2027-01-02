package org.phellang.inspection.analysis

import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelKeyword
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelBindingVector
import org.phellang.language.psi.utils.PhelPsiUtils

/** Finds what is wrong in the vector of a `for`, `dofor` or `doseq` (`PHEL005`). */
internal object PhelLoopHeadFinder {

    data class Problem(val element: PhelForm, val message: String)

    private const val ALWAYS_STRICT = "doseq"
    private val MODIFIERS = setOf(":while", ":let", ":when", ":reduce")

    /** The first problem in [head], the vector of a [loop]: what follows it cannot be told apart. */
    fun problemIn(loop: String, head: PhelVec): Problem? {
        val forms = PhelPsiUtils.activeForms(head)
        var i = 0
        var strict = loop == ALWAYS_STRICT

        while (i < forms.size) {
            val form = forms[i]
            val keyword = (form as? PhelKeyword)?.text
            val next = (forms.getOrNull(i + 1) as? PhelKeyword)?.text
            val takesVerb = keyword == null && next in PhelBindingVector.LOOP_VERBS
            val left = forms.size - i

            when {
                keyword != null && keyword !in MODIFIERS ->
                    return Problem(form, "'$loop' has no modifier $keyword. Expected: ${MODIFIERS.joinToString()}")

                keyword == null && (left == 1 || next in MODIFIERS) ->
                    return Problem(form, "Nothing to loop over for '${form.text}', write [${form.text} coll]")

                keyword == null && next != null && !takesVerb && left > 2 ->
                    return Problem(
                        form,
                        "'$loop' has no verb $next. Write [${form.text} coll], or use one of: ${PhelBindingVector.LOOP_VERBS.joinToString()}",
                    )

                // `for` and `dofor` take an unfinished head as long as every binding has a verb.
                strict && left < (if (takesVerb) 3 else 2) -> return Problem(form, "Nothing follows ${keyword ?: next}")
            }
            if (keyword == null && !takesVerb) strict = true
            i += if (takesVerb) 3 else 2
        }

        return null
    }
}
