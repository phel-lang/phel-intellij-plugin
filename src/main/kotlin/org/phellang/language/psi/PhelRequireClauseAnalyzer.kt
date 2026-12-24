package org.phellang.language.psi

import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Reads the `(:require ...)` clauses of an `(ns ...)` form. It caches nothing: [PhelNamespaceUtils] does.
 *
 * The compiler accepts two spellings of a spec (`NsSymbol::analyzeRequire`), with the options in any order:
 * flat, `a.b :as x :refer [y]`, and as a vector, `[a.b :as x :refer [y]]`.
 */
internal object PhelRequireClauseAnalyzer {
    /** One required namespace, as written. [shortNamespace] is what it is called without an `:as`. */
    data class RequireImport(val fullNamespace: String, val shortNamespace: String, val alias: String?)

    /**
     * One spec. [forms] are the forms of the clause that spell it: the vector, or the flat namespace and its options.
     */
    class Spec(
        val namespaceSymbol: PhelSymbol,
        val aliasSymbol: PhelSymbol?,
        val referVectors: List<PhelForm>,
        val forms: List<PhelForm>,
    ) {
        val namespace: String = namespaceSymbol.text
        val alias: String? = aliasSymbol?.text

        /** The alias without an `:as`: the last part of the namespace it loads, which is `core` for `clojure.set`. */
        val defaultAlias: String
            get() = PhelNamespaceNames.extractShortNamespace(PhelStandardLibraryNamespaces.declaredNameOf(namespace))

        val referredSymbols: List<PhelSymbol> get() = referVectors.flatMap(::referredSymbolsIn)
    }

    fun imports(nsDeclaration: PhelList?): List<RequireImport> = specsOf(nsDeclaration).map(::importOf)

    /** As written. */
    fun requiredNamespaces(nsDeclaration: PhelList?): List<String> = specsOf(nsDeclaration).map { it.namespace }

    private fun importOf(spec: Spec): RequireImport = RequireImport(spec.namespace, spec.defaultAlias, spec.alias)

    fun computeReferredSymbols(nsDeclaration: PhelList?): Set<String> =
        specsOf(nsDeclaration).flatMapTo(mutableSetOf()) { spec -> spec.referredSymbols.map { it.text } }

    /** The namespace, as written, whose `:refer` lists [symbolName], or null. */
    fun findReferSource(nsDeclaration: PhelList?, symbolName: String): String? =
        specsOf(nsDeclaration).firstOrNull { spec -> spec.referredSymbols.any { it.text == symbolName } }?.namespace

    /** Whether a spec of [namespace], in either spelling, has a `:refer`. */
    fun refersFrom(nsDeclaration: PhelList?, namespace: String): Boolean {
        val normalized = PhelNamespaceNames.normalizeNamespace(namespace)
        return specsOf(nsDeclaration).any {
            PhelNamespaceNames.normalizeNamespace(it.namespace) == normalized && it.referVectors.isNotEmpty()
        }
    }

    /**
     * The namespace, as written, whose `:refer` is [vector], or null:
     * `c.d` for the `[x]` of `(:require a.b :as b c.d :refer [x])`.
     */
    fun namespaceReferringWith(requireForm: PhelList, vector: PhelVec): String? =
        specsIn(requireForm).firstOrNull { spec -> spec.referVectors.any { PhelPsiUtils.unwrapped(it) === vector } }?.namespace

    private fun specsOf(nsDeclaration: PhelList?): List<Spec> =
        nsDeclaration?.let(PhelNamespaceForm::findRequireForms).orEmpty().flatMap(::specsIn)

    fun specsIn(requireForm: PhelList): List<Spec> {
        val forms = PhelPsiUtils.activeForms(requireForm)
        val specs = mutableListOf<Spec>()

        var i = 1
        while (i < forms.size) {
            val form = forms[i]
            if (PhelPsiUtils.unwrapped(form) is PhelVec) {
                specAt(PhelPsiUtils.activeForms(PhelPsiUtils.unwrapped(form)), 0, vectorSpec = form)?.let { specs += it.first }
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
     * The spec whose namespace is at [start], and the index behind it. Null when no symbol is there.
     * [vectorSpec] is the vector that [forms] were read from, null for a flat spec.
     */
    private fun specAt(forms: List<PhelForm>, start: Int, vectorSpec: PhelForm? = null): Pair<Spec, Int>? {
        val namespace = namespaceAt(forms, start) ?: return null
        var alias: PhelSymbol? = null
        val referVectors = mutableListOf<PhelForm>()

        var i = start + 1
        while (i < forms.size) {
            when (PhelPsiUtils.asKeyword(forms[i])?.text) {
                ":as" -> alias = namespaceAt(forms, i + 1) ?: alias
                ":refer" -> forms.getOrNull(i + 1)?.let { referVectors += it }
                else -> break
            }
            i += 2
        }

        val ownForms = if (vectorSpec != null) listOf(vectorSpec) else forms.subList(start, minOf(i, forms.size))
        return Spec(namespace, alias, referVectors, ownForms) to i
    }

    private fun namespaceAt(forms: List<PhelForm>, index: Int): PhelSymbol? {
        val form = PhelPsiUtils.unwrapped(forms.getOrNull(index) ?: return null)
        if (form is PhelKeyword || form is PhelVec || form is PhelList || form is PhelMap) return null

        return PhelPsiUtils.asSymbol(form)
    }

    private fun referredSymbolsIn(vector: PhelForm): List<PhelSymbol> {
        val refers = PhelPsiUtils.unwrapped(vector) as? PhelVec ?: return emptyList()

        return PhelPsiUtils.activeForms(refers)
            .mapNotNull(PhelPsiUtils::asSymbol)
            // `a/b` and `\A` are no names to refer.
            .filter { !it.text.contains('\\') && !it.text.contains('/') }
    }
}
