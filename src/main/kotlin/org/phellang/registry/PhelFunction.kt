package org.phellang.registry

/**
 * @property replacement a function to call instead with the same arguments, which the quick-fix writes
 * @property advice what to do when no function is a drop-in replacement, as a clause that follows the version
 */
data class DeprecationInfo(
    val version: String,
    val replacement: String? = null,
    val advice: String? = null,
)

/**
 * A function of the standard library or of PHP. Its [PhelFunctionDoc] is kept apart, as only hover needs it.
 *
 * @property namespace as `api.json` names it: `core`, `string`
 * @property name bare for core: `map`, but `string/join`
 * @property signature `(map f xs)`, one line per arity, or empty for what is no call
 * @property tailText the short text beside the name in the completion list
 */
data class PhelFunction(
    val namespace: String,
    val name: String,
    val signature: String,
    val priority: PhelCompletionPriority,
    val tailText: String,
    val deprecation: DeprecationInfo? = null,
) {
    /** `join` for `string/join`, and `/` for the `/` of core. */
    val bareName: String
        get() = name.removePrefix("$namespace/")

    val isDeprecated: Boolean
        get() = deprecation != null

    /** Lazy, as inlay hints and the arity inspection ask for it at every call. */
    val arities: List<PhelArity> by lazy { PhelArity.parseAll(signature) }

    /**
     * True for a macro or a special form, which cannot be passed as a value: `(map if xs)` does not compile.
     *
     * `CONTROL_FLOW` does not count as a whole: it also holds `not`, an ordinary function.
     */
    val isCallOnly: Boolean
        get() = priority == PhelCompletionPriority.MACROS ||
                priority == PhelCompletionPriority.SPECIAL_FORMS ||
                name in CALL_ONLY_CONTROL_FLOW

    private companion object {
        val CALL_ONLY_CONTROL_FLOW = setOf("if", "foreach")
    }
}

/**
 * What hover says about a [PhelFunction].
 *
 * @property summary HTML
 * @property example code, escaped for HTML
 * @property phpPage the page of the PHP manual: `function.strlen`
 */
data class PhelFunctionDoc(
    val summary: String,
    val example: String? = null,
    val phpPage: String? = null,
)
