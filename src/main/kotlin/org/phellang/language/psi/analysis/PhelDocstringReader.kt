package org.phellang.language.psi.analysis

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.utils.PhelFormReader

internal object PhelDocstringReader {

    private const val DOC_KEY = ":doc"

    /** Phel also knows control characters and codes such as `\u00e9`. Of any other letter, it keeps the backslash. */
    private val ESCAPE = Regex("""\\(["\\${'$'}nt])""")

    /**
     * What Phel answers to `(:doc (meta (var limit)))`: the `:doc` on the name, `(def ^{:doc "..."} limit 10)`, else the
     * one in the map behind it, `(def limit {:doc "..."} 10)`, else the string, `(def limit "..." 10)`.
     */
    fun docstringOf(forms: List<PhelForm>): String? {
        val name = forms.getOrNull(1) ?: return null
        // The last form is the value.
        val behindName = forms.drop(2).dropLast(1)
        val string = behindName.firstOrNull()?.let(PhelFormReader::stringLiteralOf)
        val map = behindName.getOrNull(if (string == null) 0 else 1)

        val doc = name.metas.firstNotNullOfOrNull { docIn(PsiTreeUtil.getChildOfType(it, PhelMap::class.java)) } ?: docIn(map)
        return (if (doc == null) string else PhelFormReader.stringLiteralOf(doc))?.let(::unescape)
    }

    private fun docIn(form: PhelForm?): PhelForm? =
        (form as? PhelMap)?.let { PhelFormReader.mapValueFor(it, DOC_KEY) }

    private fun unescape(text: String): String = ESCAPE.replace(text) { match ->
        when (val escaped = match.groupValues[1]) {
            "n" -> "\n"
            "t" -> "\t"
            else -> escaped
        }
    }
}
