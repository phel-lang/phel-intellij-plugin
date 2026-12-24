package org.phellang.refactoring

import com.intellij.lang.refactoring.NamesValidator
import com.intellij.openapi.project.Project
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbolChars

class PhelNamesValidator : NamesValidator {

    override fun isKeyword(name: String, project: Project?): Boolean =
        name in PhelSpecialForms.VARIADIC_HEADS ||
                name in PhelSpecialForms.NAME_DECLARING ||
                name in LITERALS

    /** [PhelSymbolChars] allows a leading digit or colon, but the lexer reads `1foo` and `:foo` as something else. */
    override fun isIdentifier(name: String, project: Project?): Boolean {
        val first = name.firstOrNull() ?: return false
        if (first.isDigit() || first == KEYWORD_SIGIL) return false
        if (!PhelSymbolChars.isSymbolStart(first)) return false

        return name.all(PhelSymbolChars::isSymbolPart)
    }
}

private const val KEYWORD_SIGIL = ':'

private val LITERALS = setOf("true", "false", "nil")
