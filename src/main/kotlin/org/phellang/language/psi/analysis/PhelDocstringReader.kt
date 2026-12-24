package org.phellang.language.psi.analysis

import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.utils.PhelFormReader

/** Finds the documentation string of a top-level definition. */
internal object PhelDocstringReader {

    private const val DOC_KEY = ":doc"

    /**
     * What stands right behind the name: a string, or the `:doc` of a map, as in `(def limit "..." 10)` and
     * `(def limit {:doc "..."} 10)`. As the last form it is the value, and a string further on is part of the body.
     */
    fun docstringOf(forms: List<PhelForm>): String? {
        if (forms.size < 4) return null

        return PhelFormReader.stringLiteralOf(forms[2]) ?: docFromMap(forms[2])
    }

    private fun docFromMap(form: PhelForm): String? {
        val map = form as? PhelMap ?: return null
        val doc = PhelFormReader.mapValueFor(map, DOC_KEY) ?: return null

        return PhelFormReader.stringLiteralOf(doc)
    }
}
