package org.phellang.language.psi

import com.intellij.psi.PsiElement
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Reads the `(:require ...)` clauses of a file's `(ns ...)` form: the namespaces they import, their
 * `:as` aliases and their `:refer` lists.
 *
 * Every reader goes through [specsIn], which knows the two spellings the compiler accepts
 * (`NsSymbol::analyzeRequire`): a flat spec, `a.b :as x :refer [y]`, and a vector spec,
 * `[a.b :as x :refer [y]]`, with the options in any order. A `:refer [...]` vector is an option of
 * the spec before it, never a namespace of its own, and `#_`-discarded forms are not there at all.
 *
 * Pure computation: [PhelNamespaceUtils] owns the per-file caching and delegates here.
 */
internal object PhelRequireClauseAnalyzer {
    /** One `(:require ...)` entry: the namespace as written, its default alias, and its `:as` alias. */
    data class RequireImport(val fullNamespace: String, val shortNamespace: String, val alias: String?)

    /**
     * One namespace spec of a require clause: the namespace as written, its alias, and its `:refer` vectors.
     * [forms] are the clause's own forms that spell it: the vector, or the flat namespace and its options.
     */
    class Spec(
        val namespaceSymbol: PhelSymbol,
        val aliasSymbol: PhelSymbol?,
        val referVectors: List<PhelForm>,
        val forms: List<PhelForm>,
    ) {
        val namespace: String = namespaceSymbol.text
        val alias: String? = aliasSymbol?.text

        /** What the compiler calls it without an `:as`: the last part of the namespace it loads, `core` for `clojure.set`. */
        val defaultAlias: String
            get() = PhelProjectNamespaceFinder.extractShortNamespace(PhelProjectNamespaceFinder.declaredNameOf(namespace))

        /** The bare names the spec refers. */
        val referredSymbols: List<PhelSymbol> get() = referVectors.flatMap(::referredSymbolsIn)
    }

    /** Every namespace imported by the `(:require ...)` clauses in force in [file]. */
    fun imports(file: PhelFile): List<RequireImport> = specsOf(file).map(::importOf)

    /**
     * The namespaces [file]'s own `(ns ...)` form requires, none for an `in-ns` file. Which files
     * require a namespace is a question about the text of each, and the namespace snapshot that
     * answers it is also what finds an `in-ns` file's `ns` form, so it must not ask for that.
     */
    fun ownImports(file: PhelFile): List<RequireImport> =
        PhelNamespaceUtils.findNamespaceDeclaration(file)?.let(::specsOfDeclaration)?.map(::importOf).orEmpty()

    private fun importOf(spec: Spec): RequireImport = RequireImport(spec.namespace, spec.defaultAlias, spec.alias)

    /** Symbols brought in unqualified via `(:require ns :refer [a b c])`. */
    fun computeReferredSymbols(file: PhelFile): Set<String> =
        specsOf(file).flatMapTo(mutableSetOf()) { spec -> spec.referredSymbols.map { it.text } }

    /**
     * The namespace a `:refer`-imported [symbolName] comes from, as written, or null when it isn't
     * refer'd from any require.
     *
     * One clause can hold several specs (`(:require a.b :as b c.d :refer [x])`), so the answer is the
     * spec whose `:refer` lists the name, never the clause's `:require` head. That head is what this
     * once returned, which made every referred name look unreferred.
     */
    fun findReferSource(file: PhelFile, symbolName: String): String? =
        specsOf(file).firstOrNull { spec -> spec.referredSymbols.any { it.text == symbolName } }?.namespace

    /** Whether a spec requiring [namespace] (either separator) has a `:refer [...]`. */
    fun refersFrom(file: PhelFile, namespace: String): Boolean {
        val normalized = PhelNamespaceUtils.normalizeNamespace(namespace)
        return specsOf(file).any { PhelNamespaceUtils.normalizeNamespace(it.namespace) == normalized && it.referVectors.isNotEmpty() }
    }

    /**
     * The namespace, as written, whose `:refer` is [vector] in [requireForm]; null when [vector] is no
     * `:refer` vector there. The spec that owns it, flat or `[ns :refer [...]]`, never the clause's first
     * namespace: `(:require a.b :as b c.d :refer [x])` refers `x` from `c.d`.
     */
    fun namespaceReferringWith(requireForm: PhelList, vector: PhelVec): String? =
        specsIn(requireForm).firstOrNull { spec -> spec.referVectors.any { unwrapped(it) === vector } }?.namespace

    private fun specsOf(file: PhelFile): List<Spec> {
        // The namespace's, which for an `in-ns` file is in another file.
        val nsDeclaration = PhelNamespaceUtils.environmentDeclaration(file) ?: return emptyList()
        return specsOfDeclaration(nsDeclaration)
    }

    private fun specsOfDeclaration(nsDeclaration: PhelList): List<Spec> =
        PhelNamespaceUtils.findRequireForms(nsDeclaration).flatMap(::specsIn)

    /** The specs of one `(:require ...)` clause, flat and vector alike. */
    fun specsIn(requireForm: PhelList): List<Spec> {
        val forms = PhelPsiUtils.activeForms(requireForm)
        val specs = mutableListOf<Spec>()

        var i = 1
        while (i < forms.size) {
            val form = forms[i]
            if (unwrapped(form) is PhelVec) {
                specAt(PhelPsiUtils.activeForms(unwrapped(form)), 0, vectorSpec = form)?.let { specs += it.first }
                i++
                continue
            }

            val spec = specAt(forms, i)
            if (spec == null) {
                i++
                continue
            }
            specs += spec.first
            i = spec.second
        }

        return specs
    }

    /**
     * The spec whose namespace is at [start] in [forms], with every `:as` / `:refer` option after it,
     * and the index just past them; null when [start] holds no namespace symbol. [vectorSpec] is the
     * vector [forms] were read from, null for a flat spec.
     */
    private fun specAt(forms: List<PhelForm>, start: Int, vectorSpec: PhelForm? = null): Pair<Spec, Int>? {
        val namespace = namespaceAt(forms, start) ?: return null
        var alias: PhelSymbol? = null
        val referVectors = mutableListOf<PhelForm>()

        var i = start + 1
        while (i < forms.size) {
            when (keywordAt(forms, i)) {
                ":as" -> alias = namespaceAt(forms, i + 1) ?: alias
                ":refer" -> forms.getOrNull(i + 1)?.let { referVectors += it }
                else -> break
            }
            i += 2
        }

        val ownForms = if (vectorSpec != null) listOf(vectorSpec) else forms.subList(start, minOf(i, forms.size))
        return Spec(namespace, alias, referVectors, ownForms) to i
    }

    /** The symbol at [index] when that form is a bare symbol, not a keyword or a collection. */
    private fun namespaceAt(forms: List<PhelForm>, index: Int): PhelSymbol? {
        val form = unwrapped(forms.getOrNull(index) ?: return null)
        if (form is PhelKeyword || form is PhelVec || form is PhelList || form is PhelMap) return null

        return PhelPsiUtils.asSymbol(form)
    }

    /**
     * The keyword text at [index] when that form *is* a keyword. `PhelPsiUtils.asKeyword` would also
     * find one nested inside a vector spec, reading `[a.b :refer [x]]` as a bare `:refer`.
     */
    private fun keywordAt(forms: List<PhelForm>, index: Int): String? {
        val form = forms.getOrNull(index) ?: return null
        return (unwrapped(form) as? PhelKeyword)?.text
    }

    /** The bare names in one `:refer [ …]` vector, `#_`-discarded ones left out. */
    private fun referredSymbolsIn(vector: PhelForm): List<PhelSymbol> {
        val refers = unwrapped(vector) as? PhelVec ?: return emptyList()

        return PhelPsiUtils.activeForms(refers)
            .mapNotNull(PhelPsiUtils::asSymbol)
            // A qualified symbol or PHP FQN in a :refer vector is not a bare referred name.
            .filter { !it.text.contains('\\') && !it.text.contains('/') }
    }

    /** [form] with the reader's generic `form` wrapper (metadata, reader macros) peeled off. */
    private fun unwrapped(form: PsiElement): PsiElement {
        if (form.node?.elementType == PhelTypes.FORM) {
            form.children.firstOrNull { it is PhelForm }?.let { return unwrapped(it) }
        }

        return form
    }
}
