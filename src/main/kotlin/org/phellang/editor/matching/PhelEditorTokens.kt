package org.phellang.editor.matching

import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.highlighter.HighlighterIterator
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.TokenSet
import org.phellang.language.psi.PhelTypes

/** Reads the code from the tokens of the editor, which know strings, comments and characters such as `\(`. */
internal object PhelEditorTokens {

    private val NO_CODE = TokenSet.create(TokenType.WHITE_SPACE, PhelTypes.LINE_COMMENT)

    private val CLOSING_CHARACTERS = mapOf(PhelTypes.PAREN2 to ')', PhelTypes.BRACKET2 to ']', PhelTypes.BRACE2 to '}')

    private val CLOSERS: Map<IElementType, Char> =
        PhelBraceMatcher.PAIRS.associate { it.leftBraceType to CLOSING_CHARACTERS.getValue(it.rightBraceType) }

    /** The bracket that closes an opening one of [type], or null for any other token. */
    fun closerOf(type: IElementType): Char? = CLOSERS[type]

    /**
     * What closes the brackets open at [offset], innermost first: `])` for `(let [x`. A closing bracket skips those of
     * another kind, which have lost their own, and one too many is ignored.
     */
    fun missingClosersAt(editor: Editor, offset: Int): String {
        val missing = ArrayDeque<Char>()
        val token = editor.highlighter.createIterator(0)

        while (!token.atEnd() && token.start < offset) {
            val closer = closerOf(token.tokenType)
            val closing = CLOSING_CHARACTERS[token.tokenType]
            if (closer != null) missing.addFirst(closer)
            else if (closing != null && closing in missing) while (missing.removeFirst() != closing) Unit
            token.advance()
        }

        return missing.joinToString("")
    }

    /**
     * The closing bracket to add at [offset], right behind an opening one. Null when a form follows, or when a closing
     * bracket that is one too many was waiting for it.
     */
    fun closerToAddAt(editor: Editor, offset: Int): Char? {
        val token = editor.highlighter.createIterator(offset - 1)
        val closer = closerOf(token.tokenType) ?: return null

        token.advance()
        val next = if (token.atEnd()) null else token.tokenType
        if (!PhelBraceMatcher.isClosedBefore(next)) return null

        return closer.takeIf { isMissingFrom(token, it, missingClosersAt(editor, offset)) }
    }

    /** Whether the [closer] at [offset] belongs to one bracket, and another around it still needs its own. */
    fun isCloserMissingAt(editor: Editor, offset: Int, closer: Char): Boolean {
        val token = editor.highlighter.createIterator(offset)
        if (token.atEnd() || token.start != offset || CLOSING_CHARACTERS[token.tokenType] != closer) return false

        return isMissingFrom(token, closer, missingClosersAt(editor, offset))
    }

    /** Whether the code from [token] on has too few of [closer] for the open brackets, which wait for [awaited]. */
    private fun isMissingFrom(token: HighlighterIterator, closer: Char, awaited: String): Boolean {
        var around = awaited
        var opened = ""

        while (!token.atEnd() && around.isNotEmpty()) {
            val own = closerOf(token.tokenType)
            val closing = CLOSING_CHARACTERS[token.tokenType]
            when {
                own != null -> opened = own + opened
                closing == null -> Unit
                closing in opened -> opened = opened.substringAfter(closing)
                closing in around -> {
                    if (closer in around.substringBefore(closing)) return true
                    around = around.substringAfter(closing)
                    opened = ""
                }
            }
            token.advance()
        }

        return closer in around
    }

    /** The last token before [offset] that is code, neither a comment nor whitespace. */
    fun lastCodeTokenBefore(editor: Editor, offset: Int): HighlighterIterator? {
        if (offset == 0) return null
        val token = editor.highlighter.createIterator(offset - 1)
        while (!token.atEnd() && token.tokenType in NO_CODE) token.retreat()

        return token.takeUnless { it.atEnd() }
    }
}
