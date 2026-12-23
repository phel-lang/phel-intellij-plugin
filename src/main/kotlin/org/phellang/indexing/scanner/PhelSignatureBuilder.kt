package org.phellang.indexing.scanner

import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.utils.PhelPsiUtils

/** Renders the call signature shown for an indexed definition, e.g. `(my-fn x & rest)`. */
internal object PhelSignatureBuilder {

    fun signatureFor(keyword: String, name: String, forms: List<PhelForm>): String = when (keyword) {
        "defn", "defmacro" -> functionSignature(name, forms)
        "defstruct" -> structSignature(name, forms)
        "definterface" -> "($name ...)"
        else -> nameOnly(name)
    }

    /** The signature of a function with these [arities], one line each. */
    fun signatureOf(name: String, arities: List<List<String>>): String =
        if (arities.isEmpty()) nameOnly(name) else arities.joinToString("\n") { format(name, it) }

    /**
     * Whether the definition writes out its parameters: a vector, or `([params] body)` clauses. A
     * signature without them reads `(name)`, the same as a function of no arguments, which an
     * unfinished `(defn f` is not.
     */
    fun declaresParameters(keyword: String, forms: List<PhelForm>): Boolean = when (keyword) {
        "defn", "defmacro" -> findDirectParameterVector(forms) != null || arityClauseVectors(forms).isNotEmpty()
        "defstruct" -> findDirectParameterVector(forms) != null
        else -> false
    }

    /**
     * A `defn` is single-arity when it has a direct parameter vector and multi-arity only when the
     * body is made of `([params] body)` clauses with no top-level vector.
     *
     * The direct vector is checked first on purpose: otherwise a single-arity body whose first form
     * is a vector-headed list — `(defn idx [i] ([10 20 30] i))`, a vector used as a function — reads
     * as a 3-arity clause.
     */
    private fun functionSignature(name: String, forms: List<PhelForm>): String {
        val paramVec = findDirectParameterVector(forms)
        if (paramVec != null) return format(name, parameterNames(paramVec))

        val arities = multiAritySignatures(name, forms)
        return if (arities.isEmpty()) nameOnly(name) else arities.joinToString("\n")
    }

    private fun structSignature(name: String, forms: List<PhelForm>): String {
        val fieldsVec = findDirectParameterVector(forms) ?: return nameOnly(name)

        return format(name, parameterNames(fieldsVec))
    }

    /** Each arity is a list whose first form is a parameter vector. */
    private fun multiAritySignatures(name: String, forms: List<PhelForm>): List<String> =
        arityClauseVectors(forms).map { format(name, parameterNames(it)) }

    private fun arityClauseVectors(forms: List<PhelForm>): List<PhelVec> =
        forms.drop(2)
            .filterIsInstance<PhelList>()
            .mapNotNull { PhelPsiUtils.activeForms(it).firstOrNull() as? PhelVec }

    private fun findDirectParameterVector(forms: List<PhelForm>): PhelVec? =
        forms.drop(2).filterIsInstance<PhelVec>().firstOrNull()

    /** The parameters a call fills: a macro may name `&form` and `&env` first, which the compiler passes itself. */
    private fun parameterNames(paramVec: PhelVec): List<String> =
        PhelPsiUtils.activeForms(paramVec).mapNotNull { it.text?.takeIf(String::isNotBlank) }
            .dropWhile { it in IMPLICIT_MACRO_PARAMETERS }

    private val IMPLICIT_MACRO_PARAMETERS = setOf("&form", "&env")

    private fun format(name: String, params: List<String>): String =
        if (params.isEmpty()) nameOnly(name) else "($name ${params.joinToString(" ")})"

    private fun nameOnly(name: String): String = "($name)"
}
