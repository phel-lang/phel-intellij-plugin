package org.phellang.language.psi.references

import com.intellij.openapi.util.TextRange
import com.intellij.psi.AbstractElementManipulator
import org.phellang.language.psi.PhelLiteral
import org.phellang.language.psi.utils.PhelPsiUtils

/** Writes the new path into a string when the file it names is renamed or moved. */
class PhelLiteralManipulator : AbstractElementManipulator<PhelLiteral>() {

    override fun handleContentChange(element: PhelLiteral, range: TextRange, newContent: String): PhelLiteral {
        PhelPsiUtils.changeToken(element, range.replace(element.text, newContent))

        return element
    }
}
