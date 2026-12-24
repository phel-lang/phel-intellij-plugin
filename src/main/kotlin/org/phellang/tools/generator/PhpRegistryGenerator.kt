package org.phellang.tools.generator

import org.phellang.registry.DeprecationInfo
import org.phellang.registry.PhelCompletionPriority
import org.phellang.registry.PhelFunction
import org.phellang.registry.PhelFunctionDoc
import org.phellang.registry.PhelRegistryLine
import org.phellang.tools.model.PhpFunctionDoc
import org.phellang.tools.transformer.StringEscaper

/** Turns the functions of the PHP documentation into the lines of `registry/php.tsv`, after the superglobals. */
object PhpRegistryGenerator {

    private const val NAMESPACE = "php"

    /** Written `php/$_SERVER` in Phel. Listed by hand, as the documentation is read for its functions only. */
    private val SUPERGLOBALS = mapOf(
        "\$GLOBALS" to "References all variables available in global scope",
        "\$_SERVER" to "Server and execution environment information",
        "\$_GET" to "HTTP GET variables",
        "\$_POST" to "HTTP POST variables",
        "\$_FILES" to "HTTP file upload variables",
        "\$_COOKIE" to "HTTP cookies",
        "\$_SESSION" to "Session variables",
        "\$_REQUEST" to "HTTP request variables",
        "\$_ENV" to "Environment variables",
    )

    fun linesFor(docs: List<PhpFunctionDoc>): List<String> =
        SUPERGLOBALS.map { (name, summary) -> superglobal(name, summary) } + docs.sortedBy { it.name }.map(::function)

    /** A variable, so it has no signature. */
    private fun superglobal(name: String, summary: String): String = line(
        PhelFunction(NAMESPACE, "$NAMESPACE/$name", signature = "", PhelCompletionPriority.PHP_INTEROP, summary),
        phpPage = "reserved.variables",
    )

    private fun function(doc: PhpFunctionDoc): String {
        val deprecation = doc.deprecation?.let { deprecation ->
            DeprecationInfo("PHP ${deprecation.since}", deprecation.replacement?.let { "$NAMESPACE/$it" }, deprecation.advice)
        }
        val priority = if (deprecation == null) {
            PhelCompletionPriority.PHP_NATIVE_FUNCTIONS
        } else {
            PhelCompletionPriority.DEPRECATED_FUNCTIONS
        }

        return line(
            PhelFunction(NAMESPACE, "$NAMESPACE/${doc.name}", doc.signature, priority, doc.summary, deprecation),
            phpPage = doc.page ?: "function.${doc.name.replace('_', '-')}",
        )
    }

    private fun line(function: PhelFunction, phpPage: String): String =
        PhelRegistryLine.write(function, PhelFunctionDoc(StringEscaper.escapeHtml(function.tailText), phpPage = phpPage))
}
