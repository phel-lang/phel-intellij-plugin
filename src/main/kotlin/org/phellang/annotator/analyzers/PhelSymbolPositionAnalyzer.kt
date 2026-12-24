package org.phellang.annotator.analyzers

import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.utils.PhelPsiUtils

object PhelSymbolPositionAnalyzer {

    /** Whether [symbol] is what its list calls: `f` in `(f x)`. */
    fun isInFunctionCallPosition(symbol: PhelSymbol): Boolean = formsBeside(symbol).firstOrNull() === symbol

    /** Whether [symbol] is the class in `(new ClassName ...)`. */
    fun isConstructorClassArgument(symbol: PhelSymbol): Boolean {
        val form = PhelPsiUtils.formOf(symbol)
        val forms = formsBeside(form)

        return forms.getOrNull(1) === form && forms.first().textMatches("new")
    }

    fun hasNamespacePrefix(text: String): Boolean {
        return text.contains("\\") && !text.startsWith("\\") && !text.endsWith("\\")
    }

    private fun formsBeside(form: PhelForm): List<PhelForm> =
        (form.parent as? PhelList)?.let(PhelPsiUtils::activeForms).orEmpty()
}
