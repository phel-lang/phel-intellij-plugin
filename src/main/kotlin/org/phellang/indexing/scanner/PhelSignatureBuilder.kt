package org.phellang.indexing.scanner

import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.registry.SymbolType

/** Renders the signature shown for an indexed definition: `(my-fn x & rest)`. */
internal object PhelSignatureBuilder {

    /** Calling one makes an object and passes a value for each field. */
    private val WITH_FIELDS = setOf(SymbolType.STRUCT, SymbolType.RECORD, SymbolType.TYPE)

    private val WITH_PARAMETERS = WITH_FIELDS + SymbolType.FUNCTION + SymbolType.MACRO

    /** One line for each parameter list, or dots when these are not known. A `def` is no call, so only its name. */
    fun signatureFor(type: SymbolType, name: String, parameterLists: List<List<String>>): String = when {
        type == SymbolType.VALUE -> name
        parameterLists.isNotEmpty() -> parameterLists.joinToString("\n") { format(name, it) }
        type == SymbolType.INTERFACE || type in WITH_PARAMETERS -> "($name ...)"
        else -> nameOnly(name)
    }

    /**
     * The parameters of each arity, from a vector or from `([params] body)` clauses. Empty when the definition writes
     * none, when a mistake hides them, and for a kind whose calls are never checked, such as a `def`.
     *
     * The vector is looked for first: the body of `(defn idx [i] ([10 20 30] i))` looks like a clause.
     */
    fun parameterListsOf(type: SymbolType, forms: List<PhelForm>): List<List<String>> {
        val direct = listOfNotNull(findDirectParameterVector(forms))
        val vectors = when (type) {
            SymbolType.FUNCTION, SymbolType.MACRO -> direct.ifEmpty { arityClauseVectors(forms) }
            in WITH_FIELDS -> direct
            else -> emptyList()
        }

        return PhelParameterAnalyzer.parameterListsOf(vectors).map { it.dropWhile(IMPLICIT_MACRO_PARAMETERS::contains) }
    }

    private fun arityClauseVectors(forms: List<PhelForm>): List<PhelVec> =
        forms.drop(2)
            .filterIsInstance<PhelList>()
            .mapNotNull { PhelPsiUtils.activeForms(it).firstOrNull() as? PhelVec }

    private fun findDirectParameterVector(forms: List<PhelForm>): PhelVec? =
        forms.drop(2).filterIsInstance<PhelVec>().firstOrNull()

    /** A macro may name them first. The compiler passes them itself, so a call does not. */
    private val IMPLICIT_MACRO_PARAMETERS = setOf("&form", "&env")

    private fun format(name: String, params: List<String>): String =
        if (params.isEmpty()) nameOnly(name) else "($name ${params.joinToString(" ")})"

    private fun nameOnly(name: String): String = "($name)"
}
