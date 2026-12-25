package org.phellang.language.psi

import com.intellij.openapi.util.Key
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.files.phelFileChanges
import java.util.Optional

object PhelNamespaceUtils {
    private val USED_CLASSES_KEY: Key<CachedValue<Map<String, String>>> = Key.create("phel.namespace.usedClasses")
    private val REFERRED_SYMBOLS_KEY: Key<CachedValue<Set<String>>> = Key.create("phel.namespace.referredSymbols")
    private val CORE_FILTER_KEY: Key<CachedValue<PhelReferClojureFilter>> = Key.create("phel.namespace.coreFilter")
    private val IMPORTS_KEY: Key<CachedValue<List<PhelRequireClauseAnalyzer.RequireImport>>> =
        Key.create("phel.namespace.imports")
    private val ENVIRONMENT_DECLARATION_KEY: Key<CachedValue<Optional<PhelList>>> =
        Key.create("phel.namespace.environmentDeclaration")

    /**
     * The `(ns ...)` form in force in [file]: its own, or, when it joins a namespace with `(in-ns ...)`, the one in
     * another file of that namespace. The compiler keeps requires per namespace (`GlobalEnvironment::addRequireAlias`,
     * `addRefers`), so an `in-ns` file calls `s/join` under the `ns` file's `phel.string :as s`.
     */
    fun environmentDeclaration(file: PhelFile): PhelList? {
        PhelNamespaceForm.findNamespaceDeclaration(file)?.let { return it }

        return CachedValuesManager.getCachedValue(file, ENVIRONMENT_DECLARATION_KEY) {
            CachedValueProvider.Result.create(
                Optional.ofNullable(computeForeignDeclaration(file)),
                phelFileChanges(file.project) + file,
            )
        }.orElse(null)
    }

    private fun computeForeignDeclaration(file: PhelFile): PhelList? {
        val namespace = PhelNamespaceForm.declaredNamespace(file) ?: return null

        return PhelNamespaceFiles.filesOf(file.project, namespace)
            .asSequence()
            .filter { it != file }
            .mapNotNull(PhelNamespaceForm::findNamespaceDeclaration)
            .firstOrNull { declaration ->
                val name = PhelNamespaceForm.extractNamespaceFromDeclaration(declaration)
                name?.let(PhelNamespaceNames::normalizeNamespace) == namespace
            }
    }

    /**
     * Like `cachedPerPsi`, for a value read from the [environmentDeclaration]. That of an `in-ns` file is in another
     * file, so its value is dropped on every Phel edit.
     */
    private fun <T> cachedPerEnvironment(file: PhelFile, key: Key<CachedValue<T>>, compute: () -> T): T =
        CachedValuesManager.getCachedValue(file, key) {
            if (PhelNamespaceForm.findNamespaceDeclaration(file) != null) {
                CachedValueProvider.Result.create(compute(), file)
            } else {
                CachedValueProvider.Result.create(compute(), phelFileChanges(file.project) + file)
            }
        }

    /** Whether [nsDeclaration] requires [namespace]. `clojure.string` counts as `phel.string`. */
    fun isNamespaceRequired(nsDeclaration: PhelList, namespace: String): Boolean {
        val target = PhelStandardLibraryNamespaces.declaredNameOf(namespace)

        return PhelRequireClauseAnalyzer.imports(nsDeclaration)
            .any { PhelStandardLibraryNamespaces.declaredNameOf(it.fullNamespace) == target }
    }

    /** What of `phel.core` [file] cannot name without a qualifier. */
    internal fun coreNameFilter(file: PhelFile): PhelReferClojureFilter =
        cachedPerEnvironment(file, CORE_FILTER_KEY) { PhelReferClojureFilter.of(environmentDeclaration(file)) }

    /** The names of the PHP classes that `(:use ...)` imports: `Bar` for `Foo.Bar`, or the one after `:as`. */
    fun extractUsedClasses(file: PhelFile): Set<String> = buildUseFqnIndex(file).keys

    /** The full name of each of the [extractUsedClasses], as PHP writes it. */
    fun buildUseFqnIndex(file: PhelFile): Map<String, String> = cachedPerEnvironment(file, USED_CLASSES_KEY) {
        PhelUseClauseAnalyzer.buildUseFqnIndex(environmentDeclaration(file))
    }

    fun isUseClassSymbol(symbol: PhelSymbol): Boolean = PhelUseClauseAnalyzer.isUseClassSymbol(symbol)

    fun extractShortClassName(text: String): String? = PhelUseClauseAnalyzer.extractShortClassName(text)

    internal fun extractImports(file: PhelFile): List<PhelRequireClauseAnalyzer.RequireImport> =
        cachedPerEnvironment(file, IMPORTS_KEY) { PhelRequireClauseAnalyzer.imports(environmentDeclaration(file)) }

    /**
     * The namespace, as written, that [qualifier] names through [file]'s requires, or null. The compiler then reads the
     * qualifier itself as a namespace.
     *
     * An aliased import is reached by its alias, a plain one by its last part, and either by its full name
     * (`SymbolResolver::resolveWithAlias`), `clojure.string` for `phel.string` included. Of two imports with one alias
     * the last counts. That is how it was before Phel 1.0, which rejects the second one.
     */
    internal fun importedNamespaceFor(file: PhelFile, qualifier: String): String? =
        extractImports(file).getOrNull(indexOfImport(file, qualifier))?.fullNamespace

    /** The spec that requires the [importedNamespaceFor] a [qualifier]. */
    internal fun findRequireSpec(file: PhelFile, qualifier: String): PhelRequireClauseAnalyzer.Spec? =
        PhelRequireClauseAnalyzer.specsOf(environmentDeclaration(file)).getOrNull(indexOfImport(file, qualifier))

    private fun indexOfImport(file: PhelFile, qualifier: String): Int {
        val declaredName = PhelStandardLibraryNamespaces.declaredNameOf(qualifier)

        return extractImports(file).indexOfLast { spec ->
            val byAlias = if (spec.alias != null) spec.alias == qualifier else spec.shortNamespace == qualifier
            byAlias || PhelStandardLibraryNamespaces.declaredNameOf(spec.fullNamespace) == declaredName
        }
    }

    internal fun normalizedNamespaceFor(file: PhelFile, qualifier: String): String? =
        importedNamespaceFor(file, qualifier)?.let(PhelNamespaceNames::normalizeNamespace)

    fun extractReferredSymbols(file: PhelFile): Set<String> {
        return cachedPerEnvironment(file, REFERRED_SYMBOLS_KEY) {
            PhelRequireClauseAnalyzer.computeReferredSymbols(environmentDeclaration(file))
        }
    }

    fun isReferredSymbol(file: PhelFile, symbolName: String): Boolean =
        extractReferredSymbols(file).contains(symbolName)

    /** The namespace, as written, whose `:refer` brings [symbolName] into [file], or null. */
    fun findReferSource(file: PhelFile, symbolName: String): String? {
        // The cached set first: finding the spec walks every require, and most names are not referred.
        if (!isReferredSymbol(file, symbolName)) return null

        return PhelRequireClauseAnalyzer.findReferSource(environmentDeclaration(file), symbolName)
    }
}
