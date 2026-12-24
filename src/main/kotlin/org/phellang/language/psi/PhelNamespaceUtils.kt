package org.phellang.language.psi

import com.intellij.openapi.util.Key
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import org.phellang.language.psi.files.PhelFile
import java.util.Optional

object PhelNamespaceUtils {
    private val USED_CLASSES_KEY: Key<CachedValue<Set<String>>> = Key.create("phel.namespace.usedClasses")
    private val REFERRED_SYMBOLS_KEY: Key<CachedValue<Set<String>>> = Key.create("phel.namespace.referredSymbols")
    private val CORE_FILTER_KEY: Key<CachedValue<PhelReferClojureFilter>> = Key.create("phel.namespace.coreFilter")
    private val IMPORTS_KEY: Key<CachedValue<List<PhelRequireClauseAnalyzer.RequireImport>>> =
        Key.create("phel.namespace.imports")
    private val ENVIRONMENT_DECLARATION_KEY: Key<CachedValue<Optional<PhelList>>> =
        Key.create("phel.namespace.environmentDeclaration")

    /**
     * The `(ns ...)` form whose requires, refers and `:use` classes are in force in [file]: its own,
     * else, for a file that joins a namespace with `(in-ns ...)`, that namespace's `ns` form in another
     * of its files. The compiler keeps them per namespace (`GlobalEnvironment::addRequireAlias`,
     * `addRefers`), so an `in-ns` file calls `s/join` under the `ns` file's `phel.string :as s`.
     *
     * Only for reading. A require is still added to, and removed from, the file's own `ns` form.
     */
    fun environmentDeclaration(file: PhelFile): PhelList? {
        PhelNamespaceForm.findNamespaceDeclaration(file)?.let { return it }

        return CachedValuesManager.getCachedValue(file, ENVIRONMENT_DECLARATION_KEY) {
            CachedValueProvider.Result.create(
                Optional.ofNullable(computeForeignDeclaration(file)),
                file,
                *PhelNamespaceFiles.dependencies(file.project),
            )
        }.orElse(null)
    }

    /** The `ns` form of another file of the namespace [file] joins with `in-ns`. */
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
     * `cachedPerPsi` for a value read from [file]'s [environmentDeclaration]. A file with its own `ns`
     * form reads only itself. An `in-ns` file reads another file's, so its value is dropped on any Phel
     * edit or file move, as [PhelNamespaceFiles]'s snapshot is: such files are few.
     */
    private fun <T> cachedPerEnvironment(file: PhelFile, key: Key<CachedValue<T>>, compute: () -> T): T =
        CachedValuesManager.getCachedValue(file, key) {
            if (PhelNamespaceForm.findNamespaceDeclaration(file) != null) {
                CachedValueProvider.Result.create(compute(), file)
            } else {
                CachedValueProvider.Result.create(compute(), file, *PhelNamespaceFiles.dependencies(file.project))
            }
        }

    /** Whether a require of [nsDeclaration] loads [namespace], which `clojure.string` does for `phel.string`. */
    fun isNamespaceRequired(nsDeclaration: PhelList, namespace: String): Boolean {
        val target = PhelStandardLibraryNamespaces.declaredNameOf(namespace)

        return PhelRequireClauseAnalyzer.imports(nsDeclaration)
            .any { PhelStandardLibraryNamespaces.declaredNameOf(it.fullNamespace) == target }
    }

    /** The core names [file] cannot use unqualified, as a test on the name. */
    internal fun coreNameFilter(file: PhelFile): PhelReferClojureFilter =
        cachedPerEnvironment(file, CORE_FILTER_KEY) { PhelReferClojureFilter.of(environmentDeclaration(file)) }

    /**
     * The names of the PHP classes that the file's `(:use ...)` clauses import: `Bar` for `Foo.Bar`, or the
     * one after `:as`. It is what users type in `(Bar. arg)` or `Bar/static-fn`.
     */
    fun extractUsedClasses(file: PhelFile): Set<String> {
        // Highlighting probes this once per symbol; cache the per-file result and let
        // the PSI modification tracker invalidate it whenever the file is edited.
        return cachedPerEnvironment(file, USED_CLASSES_KEY) {
            PhelUseClauseAnalyzer.computeUsedClasses(environmentDeclaration(file))
        }
    }

    fun isUseClassSymbol(symbol: PhelSymbol): Boolean = PhelUseClauseAnalyzer.isUseClassSymbol(symbol)

    fun extractShortClassName(text: String): String? = PhelUseClauseAnalyzer.extractShortClassName(text)

    fun buildUseFqnIndex(file: PhelFile): Map<String, String> =
        PhelUseClauseAnalyzer.buildUseFqnIndex(environmentDeclaration(file))

    /**
     * Every namespace [file]'s `(:require ...)` clauses import, with its alias. Cached per file: the
     * project's namespace lookup reads it for every file whenever a Phel file changes.
     */
    internal fun extractImports(file: PhelFile): List<PhelRequireClauseAnalyzer.RequireImport> =
        cachedPerEnvironment(file, IMPORTS_KEY) { PhelRequireClauseAnalyzer.imports(environmentDeclaration(file)) }

    /**
     * The full namespace, as written, that [qualifier] names through [file]'s `(:require ...)` clauses.
     * Null when no import matches; the compiler then reads the qualifier as the namespace's own name.
     *
     * An aliased import is reached by its alias, a plain one by its short name (the compiler's default
     * alias), and either by its full name, which a qualifier that is no alias always means
     * (`SymbolResolver::resolveWithAlias`), `clojure.string` for `phel.string` included. Two imports
     * claiming one alias: the compiler keeps the last (`GlobalEnvironment::addRequireAlias`), so this does too.
     */
    internal fun importedNamespaceFor(file: PhelFile, qualifier: String): String? {
        val declaredName = PhelStandardLibraryNamespaces.declaredNameOf(qualifier)

        return extractImports(file).lastOrNull { spec ->
            val byAlias = if (spec.alias != null) spec.alias == qualifier else spec.shortNamespace == qualifier
            byAlias || PhelStandardLibraryNamespaces.declaredNameOf(spec.fullNamespace) == declaredName
        }?.fullNamespace
    }

    /** [importedNamespaceFor], normalized to dots. */
    internal fun normalizedNamespaceFor(file: PhelFile, qualifier: String): String? =
        importedNamespaceFor(file, qualifier)?.let(PhelNamespaceNames::normalizeNamespace)

    fun extractReferredSymbols(file: PhelFile): Set<String> {
        return cachedPerEnvironment(file, REFERRED_SYMBOLS_KEY) {
            PhelRequireClauseAnalyzer.computeReferredSymbols(environmentDeclaration(file))
        }
    }

    fun isReferredSymbol(file: PhelFile, symbolName: String): Boolean =
        extractReferredSymbols(file).contains(symbolName)

    /** The namespace whose `:refer` brings [symbolName] into [file], as written. */
    fun findReferSource(file: PhelFile, symbolName: String): String? {
        // The cached set first: finding the spec walks every require, and most names are not referred.
        if (!isReferredSymbol(file, symbolName)) return null

        return PhelRequireClauseAnalyzer.findReferSource(environmentDeclaration(file), symbolName)
    }
}
