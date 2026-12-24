package org.phellang.completion.infrastructure

import org.phellang.registry.PhelCompletionPriority

/** What a completion for a name bound in the current scope is. */
enum class PhelLocalSymbolKind(
    /** The tail text of the lookup element. */
    val displayText: String,
    val priority: PhelCompletionPriority,
) {
    FUNCTION_PARAMETER("Function Parameter", PhelCompletionPriority.CURRENT_SCOPE_LOCALS),
    LET_BINDING("Let Binding", PhelCompletionPriority.CURRENT_SCOPE_LOCALS),
    LOOP_BINDING("Loop Binding", PhelCompletionPriority.CURRENT_SCOPE_LOCALS),

    /** Of any other binding form, such as `for` or `if-let`. */
    LOCAL_VARIABLE("Local Variable", PhelCompletionPriority.CURRENT_SCOPE_LOCALS),
}
