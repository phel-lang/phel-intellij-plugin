package org.phellang.language.psi.utils

/** Splits a name such as `string/join` at its first `/`, as Phel does (`Symbol::create`). Text only, no PSI. */
object PhelQualifiedNames {

    /** `string` for `string/join`, null for a name without a qualifier. */
    fun qualifierOf(text: String): String? = text.substringBefore('/', "").ifEmpty { null }

    /** Where the name starts, so that `c//` is the `/` of `c`. A `/` in front or at the end splits nothing. */
    fun nameStart(text: String): Int {
        val slash = text.indexOf('/')

        return if (slash > 0 && slash < text.length - 1) slash + 1 else 0
    }
}
