package org.phellang.language.psi

import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Key
import com.intellij.psi.PsiManager
import com.intellij.psi.search.FilenameIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import org.phellang.language.psi.files.PhelFile

object PhelProjectNamespaceFinder {

    private val PROJECT_NAMESPACES_KEY: Key<CachedValue<List<String>>> = Key.create("phel.project.namespaces")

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

    fun namespaceExists(project: Project, fullNamespace: String): Boolean {
        if (isStandardLibrary(fullNamespace)) return true

        val normalized = PhelNamespaceUtils.normalizeNamespace(fullNamespace)

        return findAllProjectNamespaces(project).any {
            PhelNamespaceUtils.normalizeNamespace(it) == normalized
        }
    }

    fun findByShortName(project: Project, shortNamespace: String): String? {
        return findAllProjectNamespaces(project).find {
            extractShortNamespace(it) == shortNamespace
        }
    }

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

    /**
     * The stdlib namespace [namespace] names, or null for any other. Clojure's names stand for Phel's
     * (`FrameworkNamespaces::clojureTarget`): `clojure.string` is `phel.string`, and `clojure.set`, whose
     * functions Phel keeps in core, is `phel.core`.
     */
    fun standardLibraryNamespaceOf(namespace: String): String? {
        val normalized = PhelNamespaceUtils.normalizeNamespace(namespace)
        val target = when {
            normalized == CLOJURE_SET -> STANDARD_LIBRARY_PREFIX + CORE
            normalized.startsWith(CLOJURE_PREFIX) -> STANDARD_LIBRARY_PREFIX + normalized.removePrefix(CLOJURE_PREFIX)
            else -> normalized
        }

        return target.takeIf { it in STANDARD_LIBRARY_NAMESPACES }
    }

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

    fun findAllProjectNamespaces(project: Project): List<String> {
        // Highlighting calls this (via namespaceExists / findByShortName) potentially once
        // per namespace-qualified symbol; scanning every project file each time is O(files)
        // per call. Cache the result per project and let any PSI edit invalidate it.
        return CachedValuesManager.getManager(project).getCachedValue(
            project, PROJECT_NAMESPACES_KEY,
            {
                CachedValueProvider.Result.create(
                    computeAllProjectNamespaces(project),
                    PsiModificationTracker.MODIFICATION_COUNT,
                )
            },
            false,
        )
    }

    private fun computeAllProjectNamespaces(project: Project): List<String> {
        val namespaces = mutableListOf<String>()

        val phelFiles = FilenameIndex.getAllFilesByExt(
            project, "phel", GlobalSearchScope.projectScope(project)
        )
        val psiManager = PsiManager.getInstance(project)

        for (virtualFile in phelFiles) {
            val psiFile = psiManager.findFile(virtualFile) as? PhelFile ?: continue
            val fileNamespace = PhelNamespaceUtils.fileNamespace(psiFile) ?: continue
            namespaces.add(fileNamespace)
        }

        return namespaces
    }
}
