package org.phellang.language.psi

/** How namespaces and qualified names are spelled. Text only, no PSI. */
object PhelNamespaceNames {
    /** The prefix of PHP interop, as in `php/strlen`. The compiler reads it directly, there is no `phel.php`. */
    const val PHP_INTEROP_QUALIFIER = "php"

    /** [namespace] with dots, the spelling since Phel 0.35: `phel.string` for `phel\string`. */
    fun normalizeNamespace(namespace: String): String = namespace.replace('\\', '.')

    /** Whether [text] has a separator, as a namespace has, or a PHP class with its namespace. */
    fun looksLikeNamespace(text: String): Boolean = text.contains('\\') || text.contains('.')

    /** The last segment, with either separator: `string` for `phel.string`. */
    fun extractShortNamespace(fullNamespace: String): String =
        fullNamespace.substring(maxOf(fullNamespace.lastIndexOf('.'), fullNamespace.lastIndexOf('\\')) + 1)

    /** `string` for `string/join`, null for a name without a qualifier. */
    fun extractNamespace(functionName: String): String? = functionName.substringBefore('/', "").ifEmpty { null }

    /**
     * Where the name starts in [text]: behind the first `/`, where Phel splits it (`Symbol::create`), so that `c//` is
     * the `/` of `c`. A `/` in front or at the end splits nothing.
     */
    fun nameStart(text: String): Int {
        val slash = text.indexOf('/')

        return if (slash > 0 && slash < text.length - 1) slash + 1 else 0
    }

    /** `phel.string` for `string`. */
    fun toPhelNamespace(shortNamespace: String): String = "phel.$shortNamespace"

    /** Whether [qualifier] never needs a `(:require ...)`: core is referred everywhere, and `php` is no namespace. */
    fun isNeverRequired(qualifier: String?): Boolean =
        qualifier == null || qualifier == "core" || qualifier == PHP_INTEROP_QUALIFIER
}
