package org.phellang.language.psi.utils

import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelKeyword
import org.phellang.language.psi.PhelLiteral
import org.phellang.language.psi.PhelMap

internal object PhelFormReader {

    /** The text between the quotes of a string literal, with its escapes as written, or null for any other form. */
    fun stringLiteralOf(form: PhelForm): String? {
        val text = (form as? PhelLiteral)?.text ?: return null
        if (!text.startsWith("\"") || !text.endsWith("\"") || text.length < 2) return null

        return text.substring(1, text.length - 1)
    }

    fun mapValueFor(map: PhelMap, key: String): PhelForm? {
        val forms = PhelPsiUtils.activeForms(map)
        for (i in 0 until forms.size - 1 step 2) {
            if ((forms[i] as? PhelKeyword)?.text == key) return forms[i + 1]
        }

        return null
    }
}
