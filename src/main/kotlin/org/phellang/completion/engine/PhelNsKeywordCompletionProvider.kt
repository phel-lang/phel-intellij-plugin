package org.phellang.completion.engine

import com.intellij.codeInsight.completion.*
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.icons.AllIcons
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.ProcessingContext
import org.phellang.registry.PhelCompletionPriority
import org.phellang.core.utils.PhelErrorHandler
import org.phellang.language.psi.*
import org.phellang.language.psi.utils.PhelPsiUtils

class PhelNsKeywordCompletionProvider : CompletionProvider<CompletionParameters>() {
    override fun addCompletions(
        parameters: CompletionParameters, context: ProcessingContext, result: CompletionResultSet
    ) {
        PhelErrorHandler.safeOperation("ns keyword completion") {
            addNsKeywordCompletions(parameters.position, result)
        }
    }

    companion object {
        /** Adds the `ns` keywords that belong at [element]; false when none do. */
        fun addNsKeywordCompletions(element: PsiElement, result: CompletionResultSet): Boolean {
            val keywords = keywordsAt(element) ?: return false

            for (keyword in keywords) {
                val lookupElement = LookupElementBuilder.create(keyword.text)
                    .withTypeText(keyword.signature)
                    .withTailText(" ${keyword.description}", true)
                    .withIcon(AllIcons.Nodes.Tag)
                    .withBoldness(true)

                result.addElement(
                    PrioritizedLookupElement.withPriority(
                        lookupElement, PhelCompletionPriority.NS_KEYWORDS.value
                    )
                )
            }

            return true
        }

        /**
         * Which set of `ns` keywords, if any, belongs at the caret.
         *
         * Two shapes reach here: the caret inside an import form that sits directly under `ns`
         * (`(ns n (:require <caret>))`), and the caret one level deeper inside that form's own
         * option (`(ns n (:require m :refer [<caret>]))`).
         */
        private fun keywordsAt(element: PsiElement): List<NsKeyword>? {
            val containingList = PsiTreeUtil.getParentOfType(element, PhelList::class.java) ?: return null
            val parentList = PsiTreeUtil.getParentOfType(containingList, PhelList::class.java) ?: return null

            return if (getFirstFormText(parentList, element) == NS_FORM) {
                keywordsInImportForm(containingList, element)
            } else {
                keywordsInNestedOption(parentList, element)
            }
        }

        /** The caret is inside an import form sitting directly under `ns`. */
        private fun keywordsInImportForm(importList: PhelList, element: PsiElement): List<NsKeyword>? {
            val firstFormText = getFirstFormText(importList, element)

            // The head slot of the form, so the import keywords themselves belong here.
            if (firstFormText == null || isElementAtFirstFormPosition(importList, element)) {
                return NS_TOP_LEVEL_KEYWORDS
            }

            // Past the head of a :require / :use / :refer-clojure, so the per-import options belong here.
            return optionsAt(importList, element, firstFormText)
        }

        /** The caret is nested below an import form, e.g. inside its `:refer` vector. */
        private fun keywordsInNestedOption(importList: PhelList, element: PsiElement): List<NsKeyword>? {
            val grandparent = PsiTreeUtil.getParentOfType(importList, PhelList::class.java) ?: return null
            if (getFirstFormText(grandparent, element) != NS_FORM) return null

            val firstFormText = getFirstFormText(importList, element) ?: return null

            return optionsAt(importList, element, firstFormText)
        }

        /**
         * The options that can follow at [element], or null: `:require-file` has none, right after an option comes its
         * value, and in `(:require :as)` or `(:require [a.b] :as)` there is no namespace the option would belong to.
         */
        private fun optionsAt(clause: PhelList, element: PsiElement, clauseHead: String): List<NsKeyword>? {
            val options = OPTIONS_BY_CLAUSE[clauseHead] ?: return null
            val vector = if (clauseHead == REQUIRE) vectorSpecAt(clause, element) else null
            val forms = PhelPsiUtils.activeForms(vector ?: clause)
            val before = forms.takeWhile { !PsiTreeUtil.isAncestor(it, element, false) }
            val after = forms.drop(before.size + 1)
            if (keywordOf(before.lastOrNull()) in ALL_OPTIONS) return null

            // A clause may name several namespaces, each with its own options.
            val namespace = before.indices.lastOrNull { isNamespace(before, it) } ?: if (clauseHead == REFER_CLOJURE) 0 else return null
            if (before[namespace] is PhelVec) return null

            val own = before.drop(namespace + 1) + after.take(after.indices.firstOrNull { isNamespace(after, it) } ?: after.size)
            val given = own.mapNotNull(::keywordOf)

            return options.filter { it.text !in given }.ifEmpty { null }
        }

        /** The `[phel.string :as s]` around [element], when the namespace is written like that. */
        private fun vectorSpecAt(clause: PhelList, element: PsiElement): PhelVec? {
            val forms = PhelPsiUtils.activeForms(clause)
            val index = forms.indexOfFirst { PsiTreeUtil.isAncestor(it, element, false) }

            // `phel.string :refer [...]` has a vector too, which is the value of its option.
            return if (index > 0 && isNamespace(forms, index)) forms[index] as? PhelVec else null
        }

        /** True for a form that is neither an option nor the value of the one before it. */
        private fun isNamespace(forms: List<PhelForm>, index: Int): Boolean =
            keywordOf(forms[index]) == null && keywordOf(forms.getOrNull(index - 1)) !in ALL_OPTIONS

        private fun keywordOf(form: PhelForm?): String? = PhelPsiUtils.asKeyword(form)?.text

        private fun isElementAtFirstFormPosition(list: PhelList, element: PsiElement): Boolean {
            val firstForm = PhelPsiUtils.activeForms(list).firstOrNull() ?: return true
            return PsiTreeUtil.isAncestor(firstForm, element, false)
        }

        private fun getFirstFormText(list: PhelList, completionElement: PsiElement): String? {
            val firstForm = PhelPsiUtils.activeForms(list).firstOrNull() ?: return null

            // If the first form contains the completion element, it's being typed — no established first form
            if (PsiTreeUtil.isAncestor(firstForm, completionElement, false)) {
                return null
            }

            val symbol = PhelPsiUtils.asSymbol(firstForm)
            if (symbol != null) return symbol.text

            return PhelPsiUtils.asKeyword(firstForm)?.text
        }

        private const val NS_FORM = "ns"
        private const val REQUIRE = ":require"
        private const val REFER_CLOJURE = ":refer-clojure"

        private val NS_TOP_LEVEL_KEYWORDS = listOf(
            NsKeyword(REQUIRE, "(:require namespace)", "Import Phel module"),
            NsKeyword(":require-file", "(:require-file \"path\")", "Import PHP file"),
            NsKeyword(":use", "(:use ClassName)", "Import PHP class"),
            NsKeyword(REFER_CLOJURE, "(:refer-clojure :exclude [names])", "Choose the core names in scope"),
        )

        private val OPTIONS_BY_CLAUSE = mapOf(
            REQUIRE to listOf(
                NsKeyword(":as", ":as alias", "Create namespace alias"),
                NsKeyword(":refer", ":refer [symbols]", "Import specific symbols"),
            ),
            ":use" to listOf(
                NsKeyword(":as", ":as Alias", "Create class alias"),
            ),
            REFER_CLOJURE to listOf(
                NsKeyword(":exclude", ":exclude [names]", "Every core name but these"),
                NsKeyword(":only", ":only [names]", "No core name but these"),
            ),
        )

        private val ALL_OPTIONS = OPTIONS_BY_CLAUSE.values.flatten().mapTo(mutableSetOf()) { it.text }
    }

    private data class NsKeyword(
        val text: String,
        val signature: String,
        val description: String,
    )
}
