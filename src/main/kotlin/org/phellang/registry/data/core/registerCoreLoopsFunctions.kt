package org.phellang.registry.data.core

import org.phellang.registry.CompletionInfo
import org.phellang.registry.DocumentationInfo
import org.phellang.registry.DocumentationLinks
import org.phellang.registry.DeprecationInfo
import org.phellang.registry.PhelFunction

import org.phellang.registry.PhelCompletionPriority

internal fun registerCoreLoopsFunctions(): List<PhelFunction> = listOf(
    PhelFunction(
        namespace = "core",
        name = "dotimes",
        signature = "(dotimes [binding n] & body)",
        completion = CompletionInfo(
            tailText = "Evaluates body n times with binding bound to integers from 0 to n-1",
            priority = PhelCompletionPriority.MACROS,
        ),
        documentation = DocumentationInfo(
            summary = """
Evaluates body <code>n</code> times with <code>binding</code> bound to integers from 0 to n-1. Returns nil.
""",
            example = "(dotimes [i 5] (println i))",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/core/loops.phel#L18",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "core",
        name = "run!",
        signature = "(run! f coll)",
        completion = CompletionInfo(
            tailText = "Calls (f x) for each element in coll for side effects",
            priority = PhelCompletionPriority.CORE_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Calls <code>(f x)</code> for each element in <code>coll</code> for side effects. Stops early when <code>f</code> returns a <code>reduced</code> value. Returns nil.
""",
            example = "(run! println [1 2 3])",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/core/loops.phel#L10",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "core",
        name = "while",
        signature = "(while test & body)",
        completion = CompletionInfo(
            tailText = "Repeatedly evaluates body (for side effects) as long as test is logical true",
            priority = PhelCompletionPriority.MACROS,
        ),
        documentation = DocumentationInfo(
            summary = """
Repeatedly evaluates <code>body</code> (for side effects) as long as <code>test</code> is logical true. Returns nil.
""",
            example = "(while (pos? @counter) (swap! counter dec))",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/core/loops.phel#L29",
                docs = "",
            ),
        ),
    )
)
