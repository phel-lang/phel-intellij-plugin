package org.phellang.tools.generator

import org.phellang.registry.DeprecationInfo
import org.phellang.registry.PhelFunction
import org.phellang.registry.PhelFunctionDoc
import org.phellang.registry.PhelRegistryLine
import org.phellang.tools.model.ApiFunction
import org.phellang.tools.model.PriorityRules
import org.phellang.tools.transformer.MarkdownToHtmlTransformer
import org.phellang.tools.transformer.StringEscaper
import org.phellang.tools.transformer.TailTextGenerator

/** Turns the functions of `api.json` into the lines of `registry/phel.tsv`, sorted to keep the changes readable. */
object PhelRegistryGenerator {

    fun linesFor(apiFunctions: List<ApiFunction>): List<String> = apiFunctions
        .filterNot { it.signatures.isEmpty() && it.description.isBlank() }
        .sortedWith(compareBy({ it.namespace }, { it.name }))
        .map { PhelRegistryLine.write(functionOf(it), docOf(it)) }

    /** The `v1.0.0` in the links to the source code. Fails when they name several releases. */
    fun releaseOf(apiFunctions: List<ApiFunction>): String =
        apiFunctions.mapNotNull { SOURCE_LINK.find(it.githubUrl)?.groupValues?.get(1) }.distinct().single()

    private val SOURCE_LINK = Regex("""/phel-lang/blob/([^/]+)/""")

    private fun functionOf(apiFunction: ApiFunction): PhelFunction = PhelFunction(
        namespace = apiFunction.namespace,
        name = apiFunction.name,
        // One line per arity: the arity inspection and the documentation popup rely on it.
        signature = apiFunction.signatures.joinToString("\n"),
        priority = PriorityRules.determinePriority(apiFunction),
        tailText = TailTextGenerator.generate(apiFunction.description),
        deprecation = apiFunction.meta?.deprecated?.let { DeprecationInfo(it, apiFunction.meta.supersededBy) },
    )

    private fun docOf(apiFunction: ApiFunction): PhelFunctionDoc = PhelFunctionDoc(
        summary = MarkdownToHtmlTransformer.transform(apiFunction.description),
        example = apiFunction.meta?.example?.let(StringEscaper::escapeHtml),
    )
}
