package org.phellang.indexing.scanner

import org.phellang.registry.PhelArity
import org.phellang.registry.SymbolType

/** A public top-level definition. [parameterLists] holds the parameters of each arity, as written, if they are known. */
data class PhelDefinition(
    val name: String,
    val type: SymbolType,
    val parameterLists: List<List<String>>,
    val docstring: String?,
) {
    /** `(my-fn x & rest)`, one line for each arity. */
    val signature: String get() = PhelSignatureBuilder.signatureFor(type, name, parameterLists)

    val arities: List<PhelArity> get() = PhelArity.fromParameterLists(parameterLists)
}
