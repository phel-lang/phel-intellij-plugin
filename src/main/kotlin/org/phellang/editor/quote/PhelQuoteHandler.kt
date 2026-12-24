package org.phellang.editor.quote

import com.intellij.codeInsight.editorActions.QuoteHandler
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.highlighter.HighlighterIterator
import com.intellij.psi.TokenType
import org.phellang.language.lexer.PhelLexerAdapter
import org.phellang.language.psi.PhelTypes

/**
 * Tells the editor where a string or a regex starts and ends. The `#"` of a regex is a token of its own. A literal that
 * is never closed is a bad character up to the end of the file.
 */
class PhelQuoteHandler : QuoteHandler {

    override fun isOpeningQuote(iterator: HighlighterIterator, offset: Int): Boolean = when (iterator.tokenType) {
        PhelTypes.REGEX_START -> offset == iterator.end - 1
        PhelTypes.STRING -> offset == iterator.start
        else -> offset == iterator.start && isUnclosedString(iterator)
    }

    override fun isClosingQuote(iterator: HighlighterIterator, offset: Int): Boolean =
        isInsideLiteral(iterator) && offset == iterator.end - 1

    /**
     * Whether the quote typed at [offset] needs another one: not when the code already had an open literal. Strings may
     * span lines, so the typed quote turns the ones behind it inside out, and only the code without it can tell.
     */
    override fun hasNonClosedLiteral(editor: Editor, iterator: HighlighterIterator, offset: Int): Boolean =
        !hasOpenLiteral(StringBuilder(editor.document.charsSequence).deleteCharAt(offset))

    private fun hasOpenLiteral(code: CharSequence): Boolean {
        val lexer = PhelLexerAdapter()
        lexer.start(code)
        var afterRegexStart = false

        while (true) {
            val type = lexer.tokenType ?: return afterRegexStart
            if (type == TokenType.BAD_CHARACTER && (afterRegexStart || code[lexer.tokenStart] == '"')) return true
            afterRegexStart = type == PhelTypes.REGEX_START
            lexer.advance()
        }
    }

    override fun isInsideLiteral(iterator: HighlighterIterator): Boolean =
        iterator.tokenType == PhelTypes.STRING || iterator.tokenType == PhelTypes.REGEX_BODY

    private fun isUnclosedString(iterator: HighlighterIterator): Boolean =
        iterator.tokenType == TokenType.BAD_CHARACTER && iterator.document.charsSequence[iterator.start] == '"'
}
