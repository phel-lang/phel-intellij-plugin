package org.phellang.language.psi

import org.phellang.registry.PhelFunctionRegistry

object PhelStandardLibraryNamespaces {

    private const val STANDARD_LIBRARY_PREFIX = "phel."
    private const val CORE = "core"

    /** Every file can use its functions without a require. */
    const val CORE_NAMESPACE = STANDARD_LIBRARY_PREFIX + CORE

    private const val CLOJURE_PREFIX = "clojure."
    private const val CLOJURE_SET = "clojure.set"

    val ALL: Set<String> = (PhelFunctionRegistry.namespaces - PhelNamespaceNames.PHP_INTEROP_QUALIFIER)
        .mapTo(LinkedHashSet()) { STANDARD_LIBRARY_PREFIX + it }

    fun isStandardLibrary(fullNamespace: String): Boolean = standardLibraryNamespaceOf(fullNamespace) != null

    /** The declared name of a standard library namespace, `phel.string` for `clojure.string`, or null for any other. */
    fun standardLibraryNamespaceOf(namespace: String): String? =
        declaredNameOf(namespace).takeIf { it in ALL }

    /**
     * [namespace] as its files declare it, with dots. Clojure's names stand for Phel's
     * (`FrameworkNamespaces::clojureTarget`): `clojure.string` is `phel.string`, and `clojure.set` is `phel.core`,
     * which has its functions.
     */
    fun declaredNameOf(namespace: String): String {
        val normalized = PhelNamespaceNames.normalizeNamespace(namespace)

        return when {
            normalized == CLOJURE_SET -> CORE_NAMESPACE
            normalized.startsWith(CLOJURE_PREFIX) -> STANDARD_LIBRARY_PREFIX + normalized.removePrefix(CLOJURE_PREFIX)
            else -> normalized
        }
    }

    /** Whether [namespace], written with dots, is Phel's own by its name, even when the registry does not list it. */
    fun isPhelNamespace(namespace: String): Boolean = namespace.startsWith(STANDARD_LIBRARY_PREFIX)

    /**
     * The registry's name for [namespace], or null outside the standard library: `string` for `phel.string`,
     * `schema.coercer` for `phel.schema.coercer`. A hyphen stays: `http-client`.
     */
    fun registryNamespaceOf(namespace: String): String? =
        standardLibraryNamespaceOf(namespace)?.removePrefix(STANDARD_LIBRARY_PREFIX)

    /**
     * The registry's name for a function: `string/join`, or `map` for one of core. A [namespace] outside the standard
     * library is taken for a qualifier that no require explains, and used as it is.
     */
    fun registryNameOf(namespace: String, name: String): String {
        val registryNamespace = registryNamespaceOf(namespace) ?: namespace
        return if (registryNamespace == CORE) name else "$registryNamespace/$name"
    }

    /**
     * `phel.string` for `string`, or null. The last part of a sub-namespace is not enough:
     * `registry` is not `phel.schema.registry`.
     */
    fun fullNameOf(shortName: String): String? {
        if ('.' in shortName) return null

        return (STANDARD_LIBRARY_PREFIX + shortName.lowercase()).takeIf { it in ALL }
    }
}
