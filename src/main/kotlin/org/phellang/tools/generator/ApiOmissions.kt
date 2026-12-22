package org.phellang.tools.generator

import org.phellang.tools.model.ApiFunction

/**
 * Public stdlib definitions that `api.json` leaves out.
 *
 * Phel exports runtime definitions, and `definterface` compiles to a PHP interface that leaves none.
 * Without an entry here the registry lacks the name, and code implementing it is reported as unresolved.
 */
object ApiOmissions {

    private data class Omission(val namespace: String, val name: String, val description: String)

    private val omissions = listOf(
        Omission(
            namespace = "router",
            name = "router/Router",
            description = "Interface every router implements: `routes`, `match-by-path`, `match-by-name` and `generate`.",
        ),
    )

    /** [apiFunctions] plus every omission it does not list, so a name Phel starts exporting keeps its own entry. */
    fun complete(apiFunctions: List<ApiFunction>): List<ApiFunction> {
        val listed = apiFunctions.mapTo(HashSet()) { it.name }
        val (exported, missing) = omissions.partition { it.name in listed }
        exported.forEach { println("Warning: api.json now lists '${it.name}', remove it from ApiOmissions") }

        return apiFunctions + missing.mapNotNull { omission ->
            apiFunctions.firstOrNull { it.namespace == omission.namespace && it.githubUrl.isNotBlank() }
                ?.let { sibling -> describe(omission, sibling) }
        }
    }

    /** Not callable, so no signature. The link is the [sibling]'s source file, which names the same Phel release. */
    private fun describe(omission: Omission, sibling: ApiFunction): ApiFunction = ApiFunction(
        namespace = omission.namespace,
        name = omission.name,
        description = omission.description,
        doc = omission.description,
        signatures = emptyList(),
        githubUrl = sibling.githubUrl.substringBefore('#'),
        docUrl = "",
        meta = null,
    )
}
