package org.phellang.fixtures

import org.phellang.registry.CompletionInfo
import org.phellang.registry.DeprecationInfo
import org.phellang.registry.DocumentationInfo
import org.phellang.registry.PhelCompletionPriority
import org.phellang.registry.PhelFunction

/**
 * The registry holds few deprecations, and which ones changes between Phel releases, so tests install these.
 * Install with `PhelFunctionRegistry.installTestFunctions(...)` and clear afterwards.
 */
object PhelDeprecatedFunctionFixtures {

    val PUT = deprecated(
        name = "put",
        signature = "(put ds key value)",
        summary = "Puts a value into a data structure.",
        deprecation = DeprecationInfo(version = "0.25.0", replacement = "assoc"),
    )

    val PUT_IN = deprecated(
        name = "put-in",
        signature = "(put-in ds ks v)",
        summary = "Puts a value into a nested data structure.",
        deprecation = DeprecationInfo(version = "0.25.0", replacement = "assoc-in"),
    )

    val PUSH = deprecated(
        name = "push",
        signature = "(push xs x)",
        summary = "Inserts x at the end of the sequence xs.",
        deprecation = DeprecationInfo(version = "0.25.0", replacement = "conj"),
    )

    val UNSET = deprecated(
        name = "unset",
        signature = "(unset ds key)",
        summary = "Removes an entry from a data structure.",
        deprecation = DeprecationInfo(version = "0.25.0", replacement = "dissoc"),
    )

    val UNSET_IN = deprecated(
        name = "unset-in",
        signature = "(unset-in ds ks)",
        summary = "Removes an entry from a nested data structure.",
        deprecation = DeprecationInfo(version = "0.25.0", replacement = "dissoc-in"),
    )

    val FUNCTION_P = deprecated(
        name = "function?",
        signature = "(function? x)",
        summary = "Checks if x is a function.",
        deprecation = DeprecationInfo(version = "0.32.0", replacement = "fn?"),
    )

    /** The replacement is in a namespace the caller has to require. */
    val STR_CONTAINS = deprecated(
        name = "str-contains?",
        signature = "(str-contains? s subs)",
        summary = "Checks if the string contains the substring.",
        deprecation = DeprecationInfo(version = "0.49.0", replacement = "string/contains?"),
    )

    val ALL = listOf(PUT, PUT_IN, PUSH, UNSET, UNSET_IN, FUNCTION_P, STR_CONTAINS)

    private fun deprecated(
        name: String,
        signature: String,
        summary: String,
        deprecation: DeprecationInfo,
    ) = PhelFunction(
        namespace = "core",
        name = name,
        signature = signature,
        completion = CompletionInfo(
            tailText = summary,
            // The generator routes any deprecated function here before any other rule.
            priority = PhelCompletionPriority.DEPRECATED_FUNCTIONS,
        ),
        documentation = DocumentationInfo(summary = summary, deprecation = deprecation),
    )
}
