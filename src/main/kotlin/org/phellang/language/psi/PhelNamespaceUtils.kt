package org.phellang.language.psi

import com.intellij.openapi.util.Key
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.files.PhelFile
import java.util.Optional
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi

object PhelNamespaceUtils {
    private val USED_CLASSES_KEY: Key<CachedValue<Set<String>>> = Key.create("phel.namespace.usedClasses")
    private val REFERRED_SYMBOLS_KEY: Key<CachedValue<Set<String>>> = Key.create("phel.namespace.referredSymbols")
    private val ALIAS_MAP_KEY: Key<CachedValue<Map<String, String>>> = Key.create("phel.namespace.aliasMap")
    private val NS_DECLARATION_KEY: Key<CachedValue<Optional<PhelList>>> = Key.create("phel.namespace.declaration")
    private val REQUIRE_FORMS_KEY: Key<CachedValue<List<PhelList>>> = Key.create("phel.namespace.requireForms")
    private val CORE_FILTER_KEY: Key<CachedValue<PhelReferClojureFilter>> = Key.create("phel.namespace.coreFilter")
    private val USE_FORMS_KEY: Key<CachedValue<List<PhelList>>> = Key.create("phel.namespace.useForms")
    private val IMPORTS_KEY: Key<CachedValue<List<PhelRequireClauseAnalyzer.RequireImport>>> =
        Key.create("phel.namespace.imports")
    private val OWN_IMPORTS_KEY: Key<CachedValue<List<PhelRequireClauseAnalyzer.RequireImport>>> =
        Key.create("phel.namespace.ownImports")
    private val ENVIRONMENT_DECLARATION_KEY: Key<CachedValue<Optional<PhelList>>> =
        Key.create("phel.namespace.environmentDeclaration")

    fun findNamespaceDeclaration(file: PhelFile): PhelList? {
        // Resolved once per file: highlighting and reference resolution look up the (ns …)
        // form repeatedly (per qualified symbol), and each lookup otherwise scans the tree.
        return cachedPerPsi(file, NS_DECLARATION_KEY) {
            Optional.ofNullable(computeNamespaceDeclaration(file))
        }.orElse(null)
    }

    /**
     * The `(ns ...)` form whose requires, refers and `:use` classes are in force in [file]: its own,
     * else, for a file that joins a namespace with `(in-ns ...)`, that namespace's `ns` form in another
     * of its files. The compiler keeps them per namespace (`GlobalEnvironment::addRequireAlias`,
     * `addRefers`), so an `in-ns` file calls `s/join` under the `ns` file's `phel.string :as s`.
     *
     * Only for reading. A require is still added to, and removed from, the file's own `ns` form.
     */
    fun environmentDeclaration(file: PhelFile): PhelList? {
        findNamespaceDeclaration(file)?.let { return it }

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
        val namespace = PhelNamespaceFiles.declaredNamespace(file) ?: return null

        return PhelNamespaceFiles.filesOf(file.project, namespace)
            .asSequence()
            .filter { it != file }
            .mapNotNull(::findNamespaceDeclaration)
            .firstOrNull { declaration -> extractNamespaceFromDeclaration(declaration)?.let(::normalizeNamespace) == namespace }
    }

    /**
     * [cachedPerPsi] for a value read from [file]'s [environmentDeclaration]. A file with its own `ns`
     * form reads only itself. An `in-ns` file reads another file's, so its value is dropped on any Phel
     * edit or file move, as [PhelNamespaceFiles]'s snapshot is: such files are few.
     */
    private fun <T> cachedPerEnvironment(file: PhelFile, key: Key<CachedValue<T>>, compute: () -> T): T =
        CachedValuesManager.getCachedValue(file, key) {
            if (findNamespaceDeclaration(file) != null) {
                CachedValueProvider.Result.create(compute(), file)
            } else {
                CachedValueProvider.Result.create(compute(), file, *PhelNamespaceFiles.dependencies(file.project))
            }
        }

    private fun computeNamespaceDeclaration(file: PhelFile): PhelList? {
        // (ns my-ns (:require ...) (:use ...))
        val lists = PsiTreeUtil.findChildrenOfType(file, PhelList::class.java)
        return lists.firstOrNull { list ->
            val forms = list.forms
            if (forms.isEmpty()) return@firstOrNull false

            PhelPsiUtils.asSymbol(forms[0])?.text == "ns"
        }
    }

    fun isNamespaceRequired(nsDeclaration: PhelList, namespace: String): Boolean {
        val target = normalizeNamespace(namespace)
        val requireForms = findRequireForms(nsDeclaration)
        return requireForms.any { requireForm ->
            // Check if the require form contains the namespace (either dot or backslash form)
            val symbols = PsiTreeUtil.findChildrenOfType(requireForm, PhelSymbol::class.java)
            symbols.any { sym -> sym.text?.let { normalizeNamespace(it) } == target }
        }
    }

    fun findRequireForms(nsDeclaration: PhelList): List<PhelList> {
        // Cached on the (cached, per-file) ns element: the validators look these up once per
        // qualified symbol, each otherwise re-walking the ns form's child lists.
        return cachedPerPsi(nsDeclaration, REQUIRE_FORMS_KEY) {
            findNsClauseForms(nsDeclaration, ":require")
        }
    }

    /**
     * Finds `(:use ...)` clauses inside an `(ns ...)` declaration. Phel's `:use`
     * brings PHP classes (not Phel namespaces) into scope under a short name, e.g.
     * `(:use Doctrine.ORM.EntityManager)` enables `EntityManager/create`, `(EntityManager. ...)`, etc.
     */
    fun findUseForms(nsDeclaration: PhelList): List<PhelList> {
        return cachedPerPsi(nsDeclaration, USE_FORMS_KEY) {
            findNsClauseForms(nsDeclaration, ":use")
        }
    }

    /** The `(:refer-clojure ...)` clauses of an `(ns ...)` declaration, which say what of `phel.core` it can name. */
    fun findReferClojureForms(nsDeclaration: PhelList): List<PhelList> = findNsClauseForms(nsDeclaration, ":refer-clojure")

    /** The core names [file] cannot use unqualified, as a test on the name. */
    internal fun coreNameFilter(file: PhelFile): PhelReferClojureFilter =
        cachedPerEnvironment(file, CORE_FILTER_KEY) { PhelReferClojureFilter.of(environmentDeclaration(file)) }

    private fun findNsClauseForms(nsDeclaration: PhelList, clauseKeyword: String): List<PhelList> {
        // A `#_`-discarded clause is no clause.
        return PsiTreeUtil.findChildrenOfType(nsDeclaration, PhelList::class.java).filter { list ->
            if (PhelPsiUtils.isDiscardedByFormComment(list)) return@filter false

            val forms = list.forms
            if (forms.isEmpty()) return@filter false

            PhelPsiUtils.asKeyword(forms[0])?.text == clauseKeyword
        }
    }

    /**
     * The names of the PHP classes that the file's `(:use ...)` clauses import: `Bar` for `Foo.Bar`, or the
     * one after `:as`. It is what users type in `(Bar. arg)` or `Bar/static-fn`.
     */
    fun extractUsedClasses(file: PhelFile): Set<String> {
        // Highlighting probes this once per symbol; cache the per-file result and let
        // the PSI modification tracker invalidate it whenever the file is edited.
        return cachedPerEnvironment(file, USED_CLASSES_KEY) { computeUsedClasses(file) }
    }

    private fun computeUsedClasses(file: PhelFile): Set<String> = PhelUseClauseAnalyzer.computeUsedClasses(file)

    fun isUseClassSymbol(symbol: PhelSymbol): Boolean = PhelUseClauseAnalyzer.isUseClassSymbol(symbol)

    fun extractShortClassName(text: String): String? = PhelUseClauseAnalyzer.extractShortClassName(text)

    fun buildUseFqnIndex(file: PhelFile): Map<String, String> = PhelUseClauseAnalyzer.buildUseFqnIndex(file)

    /**
     * Every namespace [file]'s `(:require ...)` clauses import, with its alias. Cached per file: the
     * project's namespace lookup reads it for every file whenever a Phel file changes.
     */
    internal fun extractImports(file: PhelFile): List<PhelRequireClauseAnalyzer.RequireImport> =
        cachedPerEnvironment(file, IMPORTS_KEY) { PhelRequireClauseAnalyzer.imports(file) }

    /** The requires in [file]'s own `(ns ...)` form, none for an `in-ns` file. Cached per file. */
    internal fun extractOwnImports(file: PhelFile): List<PhelRequireClauseAnalyzer.RequireImport> =
        cachedPerPsi(file, OWN_IMPORTS_KEY) { PhelRequireClauseAnalyzer.ownImports(file) }

    /**
     * The full namespace, as written, that [qualifier] names through [file]'s `(:require ...)` clauses.
     * Null when no import matches; the compiler then reads the qualifier as the namespace's own name.
     *
     * An aliased import is reached by its alias, a plain one by its short name (the compiler's default
     * alias), and either by its full name, which a qualifier that is no alias always means
     * (`SymbolResolver::resolveWithAlias`). Two imports claiming one alias: the compiler keeps the last
     * (`GlobalEnvironment::addRequireAlias`), so this does too.
     */
    internal fun importedNamespaceFor(file: PhelFile, qualifier: String): String? {
        val asWritten = normalizeNamespace(qualifier)

        return extractImports(file).lastOrNull { spec ->
            val byAlias = if (spec.alias != null) spec.alias == qualifier else spec.shortNamespace == qualifier
            byAlias || normalizeNamespace(spec.fullNamespace) == asWritten
        }?.fullNamespace
    }

    fun extractAliasMap(file: PhelFile): Map<String, String> {
        return cachedPerEnvironment(file, ALIAS_MAP_KEY) { PhelRequireClauseAnalyzer.computeAliasMap(file) }
    }

    /**
     * Extracts the namespace name from a function name.
     * e.g., "str/contains?" -> "str"
     *       "contains?" -> null (no namespace)
     */
    fun extractNamespace(functionName: String): String? {
        return if (functionName.contains("/")) {
            functionName.substringBefore("/")
        } else {
            null
        }
    }

    /**
     * Canonicalises a namespace to dot-separated form (Phel 0.35+).
     * Accepts the legacy backslash form so callers can compare namespaces written
     * either way without caring which the user typed.
     *
     * e.g., "phel\\string" -> "phel.string"
     *       "phel.string"  -> "phel.string"
     */
    fun normalizeNamespace(namespace: String): String {
        return namespace.replace('\\', '.')
    }

    /**
     * Whether [text] is shaped like a namespace: dot-separated (Phel 0.35+ canonical) or the legacy
     * backslash form. Both the import validator and the unused-import inspection screen candidate
     * symbols with this before treating them as imports.
     */
    fun looksLikeNamespace(text: String): Boolean = text.contains('\\') || text.contains('.')

    fun extractNamespaceFromDeclaration(nsDeclaration: PhelList): String? {
        val forms = nsDeclaration.forms
        if (forms.size < 2) return null

        val namespaceSymbol = PhelPsiUtils.asSymbol(forms[1])
        return namespaceSymbol?.text
    }

    fun extractShortNamespaceFromDeclaration(nsDeclaration: PhelList): String? {
        return extractNamespaceFromDeclaration(nsDeclaration)
            ?.let(PhelProjectNamespaceFinder::extractShortNamespace)
    }

    fun extractNamespaceFromFile(file: PhelFile): String? {
        val nsDeclaration = findNamespaceDeclaration(file) ?: return null
        return extractNamespaceFromDeclaration(nsDeclaration)
    }

    /**
     * The namespace [file]'s definitions belong to: the name in its `(ns X)`, as written, else the one
     * its `(in-ns X)` joins. That is how one namespace spans several files, as `phel.core` does over
     * the files under `core/`.
     */
    fun fileNamespace(file: PhelFile): String? =
        extractNamespaceFromFile(file) ?: PhelNamespaceFiles.declaredNamespace(file)

    /**
     * Converts a short namespace to its canonical Phel form (Phel 0.35+ dot-separated).
     * e.g., "string" -> "phel.string"
     *       "http"   -> "phel.http"
     */
    fun toPhelNamespace(shortNamespace: String): String {
        return "phel.$shortNamespace"
    }

    fun isCoreNamespace(namespace: String?): Boolean {
        return namespace == null || namespace == "core"
    }

    /**
     * Qualifiers that must never produce a `(:require …)`.
     *
     * `core` is referred into every namespace automatically. `php` is not a namespace at all: it is
     * the interop prefix the compiler reads directly (`php/strlen`, `php/aget`, `php/+`), so there is
     * no `phel.php` to require and emitting one names something that does not exist.
     */
    fun isNeverRequired(qualifier: String?): Boolean {
        return isCoreNamespace(qualifier) || qualifier == PHP_INTEROP_QUALIFIER
    }

    const val PHP_INTEROP_QUALIFIER = "php"

    fun isNamespaceImportedOrAliased(file: PhelFile, shortNamespace: String): Boolean {
        if (isCoreNamespace(shortNamespace)) {
            return true
        }

        val nsDeclaration = environmentDeclaration(file) ?: return false
        val phelNamespace = toPhelNamespace(shortNamespace)

        if (isNamespaceRequired(nsDeclaration, phelNamespace)) {
            return true
        }

        val aliasMap = extractAliasMap(file)
        return aliasMap.values.contains(shortNamespace)
    }

    fun extractReferredSymbols(file: PhelFile): Set<String> {
        return cachedPerEnvironment(file, REFERRED_SYMBOLS_KEY) { PhelRequireClauseAnalyzer.computeReferredSymbols(file) }
    }

    fun isReferredSymbol(file: PhelFile, symbolName: String): Boolean =
        extractReferredSymbols(file).contains(symbolName)

    fun findReferSource(file: PhelFile, symbolName: String): String? =
        PhelRequireClauseAnalyzer.findReferSource(file, symbolName)
}
