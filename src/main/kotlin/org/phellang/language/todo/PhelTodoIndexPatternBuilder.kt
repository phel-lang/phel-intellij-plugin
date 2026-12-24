package org.phellang.language.todo

import com.intellij.lexer.Lexer
import com.intellij.psi.PsiFile
import com.intellij.psi.impl.search.IndexPatternBuilder
import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.TokenSet
import org.phellang.language.lexer.PhelLexerAdapter
import org.phellang.language.psi.PhelTypes
import org.phellang.language.psi.files.PhelFile

/** Lets the platform find `TODO` and `FIXME` in Phel's `;` comments. What `#_` discards is code, so it is left out. */
class PhelTodoIndexPatternBuilder : IndexPatternBuilder {

    override fun getIndexingLexer(file: PsiFile): Lexer? = if (file is PhelFile) PhelLexerAdapter() else null

    override fun getCommentTokenSet(file: PsiFile): TokenSet? = if (file is PhelFile) LINE_COMMENTS else null

    /** Zero, so the pattern sees the `;` too: it is no word character and cannot run into the `TODO`. */
    override fun getCommentStartDelta(tokenType: IElementType?): Int = 0

    override fun getCommentEndDelta(tokenType: IElementType?): Int = 0

    private companion object {
        val LINE_COMMENTS: TokenSet = TokenSet.create(PhelTypes.LINE_COMMENT)
    }
}
