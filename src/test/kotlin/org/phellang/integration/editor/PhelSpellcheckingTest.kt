package org.phellang.integration.editor

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.spellchecker.inspections.SpellCheckingInspection
import com.intellij.spellchecker.inspections.SpellCheckingInspection.SpellCheckingScope
import com.intellij.spellchecker.inspections.Splitter
import com.intellij.spellchecker.tokenizer.TokenConsumer
import org.phellang.integration.PhelIntegrationTestCase

/** The words that the IDE looks up. The inspection that underlines the wrong ones is in a plugin that tests do not load. */
class PhelSpellcheckingTest : PhelIntegrationTestCase() {

    private fun checkedWords(source: String): List<String> {
        val words = ArrayList<String>()
        val consumer = object : TokenConsumer() {
            override fun consumeToken(
                element: PsiElement, text: String, useRename: Boolean, offset: Int, rangeToCheck: TextRange, splitter: Splitter,
            ) = splitter.split(text, rangeToCheck) { words += it.substring(text) }
        }
        val file = myFixture.configureByText("words.phel", source)
        for (element in PsiTreeUtil.collectElements(file) { true }) {
            SpellCheckingInspection.tokenize(element, consumer, SpellCheckingScope.entries.toSet())
        }

        return words
    }

    fun testChecksStringsAndComments() {
        assertEquals(listOf("helo", "world"), checkedWords("(def greeting \"helo world\")\n"))
        assertEquals(listOf("Returns", "greetng"), checkedWords("(defn greet \"Returns greetng.\" [] 1)\n"))
        assertEquals(listOf("coment", "about", "things"), checkedWords("; coment about things\n"))
    }

    fun testLeavesTheCodeItselfAlone() {
        assertEmpty(checkedWords("(defn greet [nme] {:naem nme 'wrnog #\"regx\"})\n"))
    }
}
