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
        // Multi-arity signatures are newline-separated (see KotlinCodeGenerator); render each
        // arity on its own line, mirroring the project-symbol popup (PhelDocHtml.projectSymbol).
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
 * This class consolidates all information needed for both:
 * - **Code Completion**: suggestions while typing (Ctrl+Space)
 * - **Quick Documentation**: hover/popup documentation (Ctrl+Q / F1)
 *
 * @property namespace The Phel namespace this function belongs to (e.g., "core", "string")
 * @property name The function name, bare for core (e.g., "map", "string/join")
 * @property signature The function signature in Phel syntax (e.g., "(map f xs)")
 * @property completion Data for the Code Completion popup
 * @property documentation Data for the Quick Documentation popup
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

    /**
     * The call shapes [signature] spells, parsed on first use and kept: inlay hints and the arity
     * inspection ask for them at every call site on every highlighting pass.
     */
    val arities: List<PhelArity> by lazy { PhelArity.parseAll(signature) }

    /**
     * True when this can only ever *head* a form — a macro or a special form, never a value.
     *
     * `(map inc xs)` is fine because `inc` is a function, but `(map if xs)` and `(println let)` are
     * not expressible: macros are expanded at compile time and special forms are not first-class.
     *
     * Read off the completion priority, which is sound here only because of how the generator
     * assigns it. `meta.macro` from `api.json` — Phel's own flag — is consulted before any name
     * list, so [PhelCompletionPriority.MACROS] holds exactly the macros;
     * [PhelCompletionPriority.SPECIAL_FORMS] is a curated list of genuine special forms.
     * `CONTROL_FLOW` is deliberately *not* included: it is a ranking bucket holding `if`, `foreach`
     * and `not`, and `not` is an ordinary function that `(map not xs)` may legitimately pass.
     */
    val isCallOnly: Boolean
        get() {
            val shortName = name.substringAfter("/")
            if (shortName in ALWAYS_A_VALUE) return false

            return completion.priority == PhelCompletionPriority.MACROS ||
                    completion.priority == PhelCompletionPriority.SPECIAL_FORMS ||
                    shortName in CALL_ONLY_CONTROL_FLOW
        }

    fun toHtmlDocumentation(): String = documentation.toHtml(signature)

    private companion object {
        /** The two CONTROL_FLOW members that are real special forms rather than functions. */
        val CALL_ONLY_CONTROL_FLOW = setOf("if", "foreach")

        /** Ordinary functions that a name list routed into an otherwise call-only bucket. */
        val ALWAYS_A_VALUE = setOf("not")
    }
}
