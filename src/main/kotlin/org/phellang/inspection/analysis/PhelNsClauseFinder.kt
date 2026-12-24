package org.phellang.inspection.analysis

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelKeyword
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.utils.PhelPsiUtils

/** The clauses of an `(ns ...)` form, and the options in them, that the compiler refuses. */
internal object PhelNsClauseFinder {

    data class Problem(val element: PsiElement, val code: String, val message: String)

    private const val REQUIRE = ":require"
    private const val USE = ":use"
    private const val REFER_CLOJURE = ":refer-clojure"
    private const val REFER = ":refer"
    private val CLAUSES = setOf(REQUIRE, USE, REFER_CLOJURE, ":require-file")

    /** [forms] are those of the `ns` form, its head included. */
    fun problemsIn(forms: List<PhelForm>): List<Problem> = forms.drop(2).flatMap { clause ->
        when (clause) {
            is PhelVec -> listOf(Problem(clause, "PHEL003", "A clause of 'ns' is a list, such as (:require phel.string)"))
            is PhelList -> problemsInClause(PhelPsiUtils.activeForms(clause))
            else -> emptyList()
        }
    }

    private fun problemsInClause(forms: List<PhelForm>): List<Problem> {
        val head = keywordOf(forms.firstOrNull()) ?: return emptyList()

        return when (head) {
            !in CLAUSES -> listOf(unexpected(forms.first(), "'ns'", ":require, :use or :refer-clojure"))
            REQUIRE -> requireProblems(forms) + forms.filterIsInstance<PhelVec>().flatMap { requireProblems(PhelPsiUtils.activeForms(it)) }
            USE -> keywordsIn(forms).filter { it.text != ":as" }.map { unexpected(it, USE, ":as") }
            REFER_CLOJURE -> referClojureProblems(forms)
            else -> emptyList()
        }
    }

    private fun requireProblems(forms: List<PhelForm>): List<Problem> {
        val options = keywordsIn(forms)
        val unknown = options.filter { it.text !in setOf(":as", REFER, ":all") }.map { unexpected(it, REQUIRE, ":as or :refer") }
        val referAll = options.zipWithNext().filter { (option, value) -> option.text == REFER && value.text == ":all" }
            .map { (_, all) -> Problem(all, "PHEL007", ":refer :all is not supported. List the names, or use :as") }

        return unknown + referAll
    }

    private fun referClojureProblems(forms: List<PhelForm>): List<Problem> =
        forms.drop(1).chunked(2).mapNotNull { pair ->
            when {
                keywordOf(pair.first()) !in setOf(":exclude", ":only") -> unexpected(pair.first(), REFER_CLOJURE, ":exclude or :only")
                pair.getOrNull(1) !is PhelVec ->
                    Problem(pair.first(), "PHEL007", "${pair.first().text} takes a vector of names, such as [map]")

                else -> null
            }
        }

    private fun keywordsIn(forms: List<PhelForm>): List<PhelForm> = forms.drop(1).filter { keywordOf(it) != null }

    private fun keywordOf(form: PhelForm?): String? = (form as? PhelKeyword)?.text

    private fun unexpected(form: PhelForm, where: String, expected: String): Problem =
        Problem(form, "PHEL007", "Unexpected ${form.text} in $where. Expected $expected")
}
