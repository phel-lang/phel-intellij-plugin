package org.phellang.registry.data

import org.phellang.registry.CompletionInfo
import org.phellang.registry.DocumentationInfo
import org.phellang.registry.DocumentationLinks
import org.phellang.registry.DeprecationInfo
import org.phellang.registry.PhelFunction

import org.phellang.registry.PhelCompletionPriority

internal fun registerJsonFunctions(): List<PhelFunction> = listOf(
    PhelFunction(
        namespace = "json",
        name = "json/decode",
        signature = "(decode json)\n(decode json {:flags flags, :depth depth})",
        completion = CompletionInfo(
            tailText = "Decodes a JSON string to a Phel value",
            priority = PhelCompletionPriority.JSON_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Decodes a JSON string to a Phel value. Throws <code>JsonException</code> when the input is not valid JSON or nests deeper than <code>:depth</code>.
""",
            example = "(decode \"{\\\"name\\\":\\\"Alice\\\"}\") ; =&gt; {:name \"Alice\"}",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/json.phel#L117",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "json",
        name = "json/decode-value",
        signature = "(decode-value x)",
        completion = CompletionInfo(
            tailText = "Converts a JSON value to Phel format",
            priority = PhelCompletionPriority.JSON_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Converts a JSON value to Phel format.",
            example = "(decode-value [1 2 3]) ; =&gt; [1 2 3]",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/json.phel#L100",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "json",
        name = "json/encode",
        signature = "(encode value)\n(encode value {:flags flags, :depth depth})",
        completion = CompletionInfo(
            tailText = "Encodes a Phel value to a JSON string, preserving keyword and symbol namespaces",
            priority = PhelCompletionPriority.JSON_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Encodes a Phel value to a JSON string, preserving keyword and symbol namespaces. Throws <code>JsonException</code> when keys collide or PHP cannot encode a value, such as <code>NAN</code> or invalid UTF-8.
""",
            example = "(encode {:name \"Alice\"}) ; =&gt; \"{\\\"name\\\":\\\"Alice\\\"}\"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/json.phel#L67",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "json",
        name = "json/encode-value",
        signature = "(encode-value x)",
        completion = CompletionInfo(
            tailText = "Converts a Phel value to JSON-compatible format",
            priority = PhelCompletionPriority.JSON_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Converts a Phel value to JSON-compatible format. Keywords and symbols keep their namespaces. Throws <code>JsonException</code> when map keys encode to the same JSON key.
""",
            example = "(encode-value :name) ; =&gt; \"name\"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/json.phel#L44",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "json",
        name = "json/valid-key?",
        signature = "(valid-key? v)",
        completion = CompletionInfo(
            tailText = "Checks if a value can be used as a JSON key",
            priority = PhelCompletionPriority.PREDICATE_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Checks if a value can be used as a JSON key.",
            example = "(valid-key? :name) ; =&gt; true",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/json.phel#L4",
                docs = "",
            ),
        ),
    )
)
