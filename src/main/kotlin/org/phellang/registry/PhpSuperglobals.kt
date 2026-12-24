package org.phellang.registry

/**
 * PHP's superglobals, written `php/$_SERVER` in Phel. Listed by hand: `updatePhpRegistry` reads functions
 * only, and these are variables. For the same reason the signature is empty.
 */
internal fun phpSuperglobals(): List<PhelFunction> = listOf(
    superglobal("\$GLOBALS", "References all variables available in global scope"),
    superglobal("\$_SERVER", "Server and execution environment information"),
    superglobal("\$_GET", "HTTP GET variables"),
    superglobal("\$_POST", "HTTP POST variables"),
    superglobal("\$_FILES", "HTTP file upload variables"),
    superglobal("\$_COOKIE", "HTTP cookies"),
    superglobal("\$_SESSION", "Session variables"),
    superglobal("\$_REQUEST", "HTTP request variables"),
    superglobal("\$_ENV", "Environment variables"),
)

private fun superglobal(name: String, summary: String): PhelFunction = PhelFunction(
    namespace = "php",
    name = "php/$name",
    signature = "",
    completion = CompletionInfo(tailText = summary, priority = PhelCompletionPriority.PHP_INTEROP),
    documentation = DocumentationInfo(
        summary = summary,
        links = DocumentationLinks(docs = "https://www.php.net/manual/en/reserved.variables.php"),
    ),
)
