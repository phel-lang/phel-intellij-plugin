package org.phellang.indexing.scanner

import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelTypeFunctions
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.registry.SymbolType

/** Renders the signature shown for an indexed definition: `(my-fn x & rest)`. */
internal object PhelSignatureBuilder {

    /** One line for each parameter list. A `def` is no call, so only its name. */
    fun signatureFor(type: SymbolType, name: String, parameterLists: List<List<String>>): String = when {
        type == SymbolType.VALUE -> name
        type == SymbolType.INTERFACE -> "($name ...)"
        parameterLists.isEmpty() -> nameOnly(name)
        else -> parameterLists.joinToString("\n") { format(name, it) }
    }

    /**
     * The parameters of each arity, from a vector or from `([params] body)` clauses. Empty when the definition writes
     * none, and for a kind whose calls are never checked, such as a `def`.
     *
     * The vector is looked for first: the body of `(defn idx [i] ([10 20 30] i))` looks like a clause.
     */
    fun parameterListsOf(type: SymbolType, forms: List<PhelForm>): List<List<String>> = when (type) {
        SymbolType.FUNCTION, SymbolType.MACRO ->
            findDirectParameterVector(forms)?.let { listOf(parameterNames(it)) }
                ?: arityClauseVectors(forms).map(::parameterNames)

        SymbolType.STRUCT -> listOfNotNull(findDirectParameterVector(forms)?.let(::parameterNames))
        else -> emptyList()
    }

    /** A method written without a vector takes no arguments. */
    fun parameterListsOf(function: PhelTypeFunctions.TypeFunction): List<List<String>> =
        function.parameters.ifEmpty { listOf(emptyList()) }

    private fun arityClauseVectors(forms: List<PhelForm>): List<PhelVec> =
        forms.drop(2)
            .filterIsInstance<PhelList>()
            .mapNotNull { PhelPsiUtils.activeForms(it).firstOrNull() as? PhelVec }

    private fun findDirectParameterVector(forms: List<PhelForm>): PhelVec? =
        forms.drop(2).filterIsInstance<PhelVec>().firstOrNull()

    /** The parameters a call fills: a macro may name `&form` and `&env` first, which the compiler passes itself. */
    private fun parameterNames(paramVec: PhelVec): List<String> =
        PhelPsiUtils.activeForms(paramVec).map { it.text }
            .dropWhile { it in IMPLICIT_MACRO_PARAMETERS }

    private val IMPLICIT_MACRO_PARAMETERS = setOf("&form", "&env")

    private fun format(name: String, params: List<String>): String =
        if (params.isEmpty()) nameOnly(name) else "($name ${params.joinToString(" ")})"

    private fun nameOnly(name: String): String = "($name)"
}
