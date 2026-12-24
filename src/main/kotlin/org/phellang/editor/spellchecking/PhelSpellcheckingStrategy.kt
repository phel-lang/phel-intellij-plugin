package org.phellang.editor.spellchecking

import com.intellij.psi.PsiElement
import com.intellij.spellchecker.tokenizer.SpellcheckingStrategy
import com.intellij.spellchecker.tokenizer.Tokenizer
import org.phellang.language.psi.PhelTypes

/** Checks strings, docstrings included, and comments. Not symbols: most names, such as `defn`, are no English words. */
class PhelSpellcheckingStrategy : SpellcheckingStrategy() {

    override fun getTokenizer(element: PsiElement): Tokenizer<*> = when (element.node?.elementType) {
        PhelTypes.STRING -> TEXT_TOKENIZER
        PhelTypes.LINE_COMMENT -> TEXT_TOKENIZER
        else -> EMPTY_TOKENIZER
    }
}
