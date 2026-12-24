package org.phellang.language.psi

/** How namespaces and qualified names are spelled. Text only, no PSI, so every layer may use it. */
object PhelNamespaceNames {
    /** The prefix of PHP interop, as in `php/strlen`. The compiler reads it directly, there is no `phel.php`. */
    const val PHP_INTEROP_QUALIFIER = "php"

    /** [namespace] with dots, as Phel writes it since 0.35: `phel.string` for the older `phel\string` too. */
    fun normalizeNamespace(namespace: String): String = namespace.replace('\\', '.')

    /** Whether [text] has the separator that sets a namespace, or a PHP class with its namespace, apart from a plain name. */
    fun looksLikeNamespace(text: String): Boolean = text.contains('\\') || text.contains('.')

    /** The last segment, with either separator: `string` for `phel.string`. */
    fun extractShortNamespace(fullNamespace: String): String =
        fullNamespace.substring(maxOf(fullNamespace.lastIndexOf('.'), fullNamespace.lastIndexOf('\\')) + 1)

    /** `string` for `string/join`, null for a name without a qualifier. */
    fun extractNamespace(functionName: String): String? = functionName.substringBefore('/', "").ifEmpty { null }

    /** `phel.string` for `string`. */
    fun toPhelNamespace(shortNamespace: String): String = "phel.$shortNamespace"

    fun isCoreNamespace(namespace: String?): Boolean = namespace == null || namespace == "core"

    /** Whether [qualifier] never needs a `(:require ...)`: core is referred everywhere, and `php` is no namespace. */
    fun isNeverRequired(qualifier: String?): Boolean =
        isCoreNamespace(qualifier) || qualifier == PHP_INTEROP_QUALIFIER
}
