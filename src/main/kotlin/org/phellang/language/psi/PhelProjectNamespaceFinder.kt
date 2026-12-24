package org.phellang.language.psi

object PhelProjectNamespaceFinder {

    // Canonical Phel 0.35+ form is dot-separated. The legacy backslash form is still
    // accepted on input via [normalize] but never emitted from this finder.
    val STANDARD_LIBRARY_SHORT_TO_FULL = mapOf(
        "ai" to "phel.ai",
        "async" to "phel.async",
        "base64" to "phel.base64",
        "bench" to "phel.bench",
        "cli" to "phel.cli",
        "core" to "phel.core",
        "edn" to "phel.edn",
        "html" to "phel.html",
        "http" to "phel.http",
        "http-client" to "phel.http-client",
        "json" to "phel.json",
        "match" to "phel.match",
        "mock" to "phel.mock",
        "pprint" to "phel.pprint",
        "reader" to "phel.reader",
        "reflect" to "phel.reflect",
        "repl" to "phel.repl",
        "router" to "phel.router",
        "schema" to "phel.schema",
        "string" to "phel.string",
        "test" to "phel.test",
        "trace" to "phel.trace",
        "transit" to "phel.transit",
        "walk" to "phel.walk",
        "watch" to "phel.watch",
    )

    // Sub-namespaces that don't have a short-form alias (mapped only by full name)
    private val EXTRA_STANDARD_LIBRARY_NAMESPACES = setOf(
        "phel.schema.coercer",
        "phel.schema.explainer",
        "phel.schema.generator",
        "phel.schema.instrument",
        "phel.schema.registry",
        "phel.schema.validator",
        "phel.test.gen",
        "phel.test.rose",
        "phel.test.selector",
        "phel.test.shrink",
    )

    private const val STANDARD_LIBRARY_PREFIX = "phel."
    private const val CORE = "core"

    private const val CLOJURE_PREFIX = "clojure."
    private const val CLOJURE_SET = "clojure.set"

    val STANDARD_LIBRARY_NAMESPACES: Set<String> =
        STANDARD_LIBRARY_SHORT_TO_FULL.values.toSet() + EXTRA_STANDARD_LIBRARY_NAMESPACES

    /**
     * Returns the trailing segment of a namespace regardless of whether the segments
     * are split with the canonical `.` (Phel 0.35+) or the legacy `\`.
     */
    fun extractShortNamespace(fullNamespace: String): String {
        val lastDot = fullNamespace.lastIndexOf('.')
        val lastBackslash = fullNamespace.lastIndexOf('\\')
        val cut = maxOf(lastDot, lastBackslash)
        return if (cut < 0) fullNamespace else fullNamespace.substring(cut + 1)
    }

    fun isStandardLibrary(fullNamespace: String): Boolean = standardLibraryNamespaceOf(fullNamespace) != null

    /** The stdlib namespace [namespace] names, or null for any other. */
    fun standardLibraryNamespaceOf(namespace: String): String? =
        declaredNameOf(namespace).takeIf { it in STANDARD_LIBRARY_NAMESPACES }

    /**
     * [namespace] as its files declare it, with dots. Clojure's names stand for Phel's
     * (`FrameworkNamespaces::clojureTarget`): `clojure.string` is `phel.string`, and `clojure.set`, whose
     * functions Phel keeps in core, is `phel.core`.
     */
    fun declaredNameOf(namespace: String): String {
        val normalized = PhelNamespaceUtils.normalizeNamespace(namespace)

        return when {
            normalized == CLOJURE_SET -> STANDARD_LIBRARY_PREFIX + CORE
            normalized.startsWith(CLOJURE_PREFIX) -> STANDARD_LIBRARY_PREFIX + normalized.removePrefix(CLOJURE_PREFIX)
            else -> normalized
        }
    }

    /** Whether [namespace], written with dots, is Phel's own by its name, listed here or not. */
    fun isPhelNamespace(namespace: String): Boolean = namespace.startsWith(STANDARD_LIBRARY_PREFIX)

    /**
     * The name the registry files [namespace]'s functions under, or null for a namespace that is no
     * stdlib one: its full name without `phel.`, so `string` for `phel.string` and `schema.coercer`
     * for `phel.schema.coercer`, whose functions are `schema.coercer/coerce` and the like. A hyphen
     * stays, as in `api.json` since Phel 1.0.0-rc3: `phel.http-client`'s functions are `http-client/get`.
     */
    fun registryNamespaceOf(namespace: String): String? =
        standardLibraryNamespaceOf(namespace)?.removePrefix(STANDARD_LIBRARY_PREFIX)

    /**
     * The registry's name for [name] of [namespace]: `string/join`, or bare for core. [namespace] is a stdlib
     * namespace, or a qualifier no require accounts for, taken as the registry namespace it spells.
     */
    fun registryNameOf(namespace: String, name: String): String {
        val registryNamespace = registryNamespaceOf(namespace) ?: namespace
        return if (registryNamespace == CORE) name else "$registryNamespace/$name"
    }

    fun getStandardLibraryFullNamespace(shortName: String): String? {
        return STANDARD_LIBRARY_SHORT_TO_FULL[shortName.lowercase()]
    }
}
