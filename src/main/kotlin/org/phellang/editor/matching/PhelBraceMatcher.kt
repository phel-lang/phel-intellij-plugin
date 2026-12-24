package org.phellang.editor.matching

import com.intellij.lang.BracePair
import com.intellij.lang.PairedBraceMatcher
import com.intellij.psi.PsiFile
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.TokenSet
import org.phellang.language.psi.PhelTypes

class PhelBraceMatcher : PairedBraceMatcher {

    override fun getPairs(): Array<BracePair> = PAIRS

    override fun isPairedBracesAllowedBeforeType(lbraceType: IElementType, contextType: IElementType?): Boolean =
        isClosedBefore(contextType)

    override fun getCodeConstructStart(file: PsiFile, openingBraceOffset: Int): Int = openingBraceOffset

    companion object {
        internal val PAIRS = arrayOf(
            BracePair(PhelTypes.PAREN1, PhelTypes.PAREN2, false),
            BracePair(PhelTypes.HASH_PAREN, PhelTypes.PAREN2, false),
            BracePair(PhelTypes.READER_COND, PhelTypes.PAREN2, false),
            BracePair(PhelTypes.READER_COND_SPLICE, PhelTypes.PAREN2, false),
            BracePair(PhelTypes.BRACKET1, PhelTypes.BRACKET2, false),
            BracePair(PhelTypes.BRACE1, PhelTypes.BRACE2, false),
            BracePair(PhelTypes.HASH_BRACE, PhelTypes.BRACE2, false),
        )

        private val NO_FORM = TokenSet.create(
            TokenType.WHITE_SPACE, PhelTypes.LINE_COMMENT, PhelTypes.PAREN2, PhelTypes.BRACKET2, PhelTypes.BRACE2,
        )

        /** A bracket typed right before a form is meant to go around it, so it is not closed there. */
        internal fun isClosedBefore(next: IElementType?): Boolean = next == null || next in NO_FORM
    }
}
