package org.phellang.registry

data class CompletionInfo(
    val tailText: String,
    val priority: PhelCompletionPriority,
)

/**
 * @property replacement a function to call instead with the same arguments, which the quick-fix writes
 * @property advice what to do when no function is a drop-in replacement, as a clause that follows the version
 */
data class DeprecationInfo(
    val version: String,
    val replacement: String? = null,
    val advice: String? = null,
)

data class DocumentationLinks(
    val github: String = "",
    val docs: String = "",
)

data class DocumentationInfo(
    val summary: String,
    val example: String? = null,
    val deprecation: DeprecationInfo? = null,
    val links: DocumentationLinks = DocumentationLinks(),
) {
    fun toHtml(signature: String): String = buildString {
        append("<br />")
        // One line per arity.
        signature.takeIf(String::isNotBlank)
            ?.let { append("<code>${it.replace("\n", "<br />")}</code><br /><br />") }
        deprecation?.let { appendDeprecationNotice(it) }
        append(summary)
        append("<br />")

        example?.let { code ->
            append("<br /><pre><code>")
            append(code)
            append("</code></pre>")
        }
        append("<br />")
    }

    private fun StringBuilder.appendDeprecationNotice(deprecation: DeprecationInfo) {
        append("<b>&#9888; Deprecated since ").append(deprecation.version).append("</b>")
        deprecation.advice?.let { append(", ").append(it) }
        deprecation.replacement?.let { append(". Use <code>").append(it).append("</code> instead") }
        append(".<br /><br />")
    }
}

/**
 * A function of the standard library or of PHP, for completion and hover.
 *
 * @property namespace as `api.json` names it: `core`, `string`
 * @property name bare for core: `map`, but `string/join`
 * @property signature `(map f xs)`, one line per arity, or empty for what is no call
 */
data class PhelFunction(
    val namespace: String,
    val name: String,
    val signature: String,
    val completion: CompletionInfo,
    val documentation: DocumentationInfo,
) {
    val isDeprecated: Boolean
        get() = documentation.deprecation != null

    /** Lazy, as inlay hints and the arity inspection ask for it at every call. */
    val arities: List<PhelArity> by lazy { PhelArity.parseAll(signature) }

    /**
     * True for a macro or a special form, which cannot be passed as a value: `(map if xs)` does not compile.
     *
     * `CONTROL_FLOW` does not count as a whole: it also holds `not`, an ordinary function.
     */
    val isCallOnly: Boolean
        get() = completion.priority == PhelCompletionPriority.MACROS ||
                completion.priority == PhelCompletionPriority.SPECIAL_FORMS ||
                name in CALL_ONLY_CONTROL_FLOW

    fun toHtmlDocumentation(): String = documentation.toHtml(signature)

    private companion object {
        val CALL_ONLY_CONTROL_FLOW = setOf("if", "foreach")
    }
}
