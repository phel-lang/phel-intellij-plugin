package org.phellang.completion.engine

import com.intellij.codeInsight.completion.*
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.icons.AllIcons
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.ProcessingContext
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.registry.PhelCompletionPriority

class PhelNsKeywordCompletionProvider : CompletionProvider<CompletionParameters>() {
    override fun addCompletions(
        parameters: CompletionParameters, context: ProcessingContext, result: CompletionResultSet
    ) {
        addNsKeywordCompletions(parameters.position, result)
    }

    companion object {
        /** Adds the keywords that fit at [element]. False where a function can stand, unlike in most of an `ns`. */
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

        /** Empty where a new name, a namespace or a class is written. Null where code stands, and in a vector of names. */
        private fun keywordsAt(element: PsiElement): List<NsKeyword>? {
            val lists = PhelFormWalker.enclosingLists(element).toList()
            val ns = lists.indexOfFirst { getFirstFormText(it, element) == NS_FORM }
            if (ns < 0 || isUnquotedIn(lists[ns], element)) return null

            return when (ns) {
                0 -> emptyList()
                1 -> keywordsInClause(lists.first(), element)
                // A clause holds no lists. This is the code below one whose closing bracket is missing.
                else -> null
            }
        }

        private fun keywordsInClause(clause: PhelList, element: PsiElement): List<NsKeyword>? {
            val head = getFirstFormText(clause, element) ?: return NS_TOP_LEVEL_KEYWORDS
            // No clause, but the code below an `ns` whose closing bracket is missing.
            if (NS_TOP_LEVEL_KEYWORDS.none { it.text == head }) return null

            return optionsAt(clause, element, head)
        }

        /** True for the `(map symbol names)` of a macro's `` `(ns ~name (:require ~@(map symbol names))) ``. */
        private fun isUnquotedIn(ns: PhelList, element: PsiElement): Boolean =
            generateSequence(element) { it.parent }.takeWhile { it !== ns }
                .any { form -> form is PhelForm && form.readerMacros.any { it.text == "~" || it.text == "~@" } }

        private fun optionsAt(clause: PhelList, element: PsiElement, clauseHead: String): List<NsKeyword>? {
            val options = OPTIONS_BY_CLAUSE[clauseHead] ?: return emptyList()
            val vector = if (clauseHead == REQUIRE) vectorSpecAt(clause, element) else null
            val forms = PhelPsiUtils.activeForms(vector ?: clause)
            val before = forms.takeWhile { !PsiTreeUtil.isAncestor(it, element, false) }
            val after = forms.drop(before.size + 1)

            val optionBefore = keywordOf(before.lastOrNull())
            if (optionBefore in ALL_OPTIONS) {
                val takesNames = optionBefore != AS && options.any { it.text == optionBefore }
                return if (takesNames && forms.getOrNull(before.size) is PhelVec) null else emptyList()
            }

            // A clause may name several namespaces, each with its own options.
            val owner = before.indices.lastOrNull { isNamespace(before, it) }
                ?: if (clauseHead == REFER_CLOJURE) 0 else -1
            if (owner < 0 || before[owner] is PhelVec) return emptyList()

            val next = after.indices.firstOrNull { isNamespace(after, it) } ?: after.size
            val given = (before.drop(owner + 1) + after.take(next)).mapNotNull(::keywordOf)

            return options.filter { it.text !in given }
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

        private fun getFirstFormText(list: PhelList, completionElement: PsiElement): String? {
            val firstForm = PhelPsiUtils.activeForms(list).firstOrNull() ?: return null

            // The caret is in the first form, which is still being typed.
            if (PsiTreeUtil.isAncestor(firstForm, completionElement, false)) {
                return null
            }

            val symbol = PhelPsiUtils.asSymbol(firstForm)
            if (symbol != null) return symbol.text

            return PhelPsiUtils.asKeyword(firstForm)?.text
        }

        private const val NS_FORM = "ns"
        private const val REQUIRE = ":require"
        private const val AS = ":as"
        private const val REFER_CLOJURE = ":refer-clojure"

        private val NS_TOP_LEVEL_KEYWORDS = listOf(
            NsKeyword(REQUIRE, "(:require namespace)", "Import Phel module"),
            NsKeyword(":require-file", "(:require-file \"path\")", "Import PHP file"),
            NsKeyword(":use", "(:use ClassName)", "Import PHP class"),
            NsKeyword(REFER_CLOJURE, "(:refer-clojure :exclude [names])", "Choose the core names in scope"),
        )

        private val OPTIONS_BY_CLAUSE = mapOf(
            REQUIRE to listOf(
                NsKeyword(AS, ":as alias", "Create namespace alias"),
                NsKeyword(":refer", ":refer [symbols]", "Import specific symbols"),
            ),
            ":use" to listOf(
                NsKeyword(AS, ":as Alias", "Create class alias"),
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
