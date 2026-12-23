package org.phellang.language.psi

import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * What `(:refer-clojure :exclude [map])` or `(:refer-clojure :only [inc])` in an `ns` form leaves out of the
 * names every namespace gets from `phel.core`. `phel.core/map` still works, and special forms always do.
 */
internal class PhelReferClojureFilter private constructor(private val only: Set<String>?, private val excluded: Set<String>) {

    fun hides(coreName: String): Boolean = coreName in excluded || only != null && coreName !in only

    companion object {
        fun of(nsDeclaration: PhelList?): PhelReferClojureFilter {
            // The compiler keeps the last clause.
            val clause = nsDeclaration?.let(PhelNamespaceUtils::findReferClojureForms)?.lastOrNull()
            val forms = clause?.let(PhelPsiUtils::activeForms).orEmpty()

            return PhelReferClojureFilter(namesAfter(":only", forms), namesAfter(":exclude", forms).orEmpty())
        }

        private fun namesAfter(option: String, forms: List<PhelForm>): Set<String>? {
            val index = forms.indexOfFirst { PhelPsiUtils.asKeyword(it)?.text == option }
            val names = forms.getOrNull(index + 1) as? PhelVec
            if (index < 0 || names == null) return null

            return PhelPsiUtils.activeForms(names).mapNotNullTo(mutableSetOf()) { PhelPsiUtils.asSymbol(it)?.text }
        }
    }
}
