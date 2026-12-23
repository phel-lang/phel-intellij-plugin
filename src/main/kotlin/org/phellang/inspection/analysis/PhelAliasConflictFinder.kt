package org.phellang.inspection.analysis

import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelProjectNamespaceFinder
import org.phellang.language.psi.PhelRequireClauseAnalyzer
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelUseClauseAnalyzer
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * The names an `ns` form gives to two things (`PHEL004`): an alias of two namespaces, a name referred from two, or
 * a short name of two classes. A namespace and a class may share one.
 */
internal object PhelAliasConflictFinder {

    /** [forms] are those of the `ns` form, its head included. */
    fun problemsIn(forms: List<PhelForm>): List<PhelNsClauseFinder.Problem> {
        val clauses = forms.filterIsInstance<PhelList>().groupBy { PhelPsiUtils.asKeyword(PhelPsiUtils.activeForms(it).firstOrNull())?.text }
        val required = clauses[":require"].orEmpty().flatMap(PhelRequireClauseAnalyzer::specsIn)
        val used = clauses[":use"].orEmpty().flatMap(PhelUseClauseAnalyzer::importsOf)

        val aliases = required.map { spec ->
            // Without an alias, `clojure.set` is known as `core`: Phel keeps those functions in `phel.core`.
            val defaultAlias = PhelProjectNamespaceFinder.extractShortNamespace(namespaceIdentity(spec.namespace))
            Naming(spec.aliasSymbol ?: spec.namespaceSymbol, spec.alias ?: defaultAlias, spec.namespace)
        }
        val referred = required.flatMap { spec -> spec.referredSymbols.map { Naming(it, it.text, spec.namespace) } }
        val classes = used.map { Naming(it.nameSource, it.shortName, it.className) }

        return conflictsIn(aliases, ::namespaceIdentity) { "The alias '${it.name}' already names ${it.target}" } +
                conflictsIn(referred, ::namespaceIdentity) { "'${it.name}' is already referred from ${it.target}" } +
                conflictsIn(classes, ::classIdentity) { "The alias '${it.name}' already names ${it.target}" }
    }

    /** [symbol] is where the `ns` form gives [name] to [target]. */
    private class Naming(val symbol: PhelSymbol, val name: String, val target: String)

    private fun conflictsIn(
        namings: List<Naming>,
        identity: (String) -> String,
        message: (Naming) -> String,
    ): List<PhelNsClauseFinder.Problem> = namings.groupBy { it.name }.values.flatMap { sameName ->
        val first = sameName.first()
        sameName.filter { identity(it.target) != identity(first.target) }
            .map { PhelNsClauseFinder.Problem(it.symbol, "PHEL004", message(first)) }
    }

    /** `clojure.string` is `phel.string`. */
    private fun namespaceIdentity(namespace: String): String =
        PhelProjectNamespaceFinder.standardLibraryNamespaceOf(namespace) ?: PhelNamespaceUtils.normalizeNamespace(namespace)

    /** PHP ignores the case of a class name. */
    private fun classIdentity(className: String): String = className.replace('\\', '.').removePrefix(".").lowercase()
}
