package org.phellang.tools.generator

import org.phellang.tools.model.ApiFunction

/**
 * Public stdlib definitions that `api.json` leaves out.
 *
 * Phel exports runtime definitions, and `definterface` compiles to a PHP interface that leaves none.
 * Without an entry here the registry lacks the name, and code implementing it is reported as unresolved.
 */
object ApiOmissions {

    /** Not callable, so no signature. */
    private val omissions = listOf(
        ApiFunction(
            namespace = "router",
            name = "router/Router",
            description = "Interface every router implements: `routes`, `match-by-path`, `match-by-name` and `generate`.",
            signatures = emptyList(),
        ),
    )

    /** [apiFunctions] plus every omission it does not list, so a name Phel starts exporting keeps its own entry. */
    fun complete(apiFunctions: List<ApiFunction>): List<ApiFunction> {
        val namespaces = apiFunctions.mapTo(HashSet()) { it.namespace }
        val names = apiFunctions.mapTo(HashSet()) { it.name }
        val (exported, missing) = omissions.filter { it.namespace in namespaces }.partition { it.name in names }
        exported.forEach { println("Warning: api.json now lists '${it.name}', remove it from ApiOmissions") }

        return apiFunctions + missing
    }
}
