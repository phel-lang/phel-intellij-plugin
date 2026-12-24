package org.phellang.editor.indentation

import org.phellang.language.psi.PhelSymbolChars

import com.intellij.openapi.editor.Document

class PhelLineAnalyzer(private val document: Document) {

    fun getLineText(lineNumber: Int): String {
        if (lineNumber < 0 || lineNumber >= document.lineCount) {
            return ""
        }
        val lineStart = document.getLineStartOffset(lineNumber)
        val lineEnd = document.getLineEndOffset(lineNumber)
        return document.text.substring(lineStart, lineEnd)
    }

    /** How many levels [text] opens, minus how many it closes. All of `(`, `[` and `{` count, also in `#(` and `#{`. */
    fun bracketBalance(text: String): Int {
        var balance = 0
        forEachBracket(text) { _, char -> if (char in OPENERS) balance++ else balance-- }

        return balance
    }

    /**
     * Where the code of [text] ends: before a trailing comment and the whitespace in front of it. A bracket added
     * at the end of the line would be part of the comment.
     */
    fun activeCodeLength(text: String): Int = lastCodeCharacterIndex(text) + 1

    /** The last character of [text] that is code, or null when there is none. */
    fun lastCodeCharacter(text: String): Char? = lastCodeCharacterIndex(text).takeIf { it >= 0 }?.let(text::get)

    private fun lastCodeCharacterIndex(text: String): Int {
        var last = -1
        forEachCodeCharacter(text) { index, char -> if (!char.isWhitespace()) last = index }

        return last
    }

    /** The brackets [text] leaves open, outermost first: `(` and `[` for `(let [x`. An extra closer is ignored. */
    fun unclosedOpeners(text: String): List<Char> {
        val open = ArrayDeque<Char>()
        forEachBracket(text) { _, char -> if (char in OPENERS) open.addLast(char) else open.removeLastOrNull() }

        return open.toList()
    }

    private inline fun forEachBracket(text: String, onBracket: (Int, Char) -> Unit) {
        forEachCodeCharacter(text) { index, char ->
            if (char in OPENERS || char in CLOSERS) onBracket(index, char)
        }
    }

    /**
     * Calls [onCode] for each character of [text] that is code. Comments and the content of strings are left out. A
     * character literal such as `\(` is reported once, as its backslash.
     */
    private inline fun forEachCodeCharacter(text: String, onCode: (Int, Char) -> Unit) {
        var inString = false
        var inComment = false
        var i = 0

        while (i < text.length) {
            val char = text[i]

            when {
                inComment -> if (char == '\n') inComment = false

                // `\(` is a character literal, and inside a string `\"` is an escaped quote: both take two characters.
                // Reported at the index of the second one, because the code does not end before it.
                char == '\\' -> {
                    i++
                    if (!inString) onCode(minOf(i, text.length - 1), char)
                }

                char == '"' -> {
                    inString = !inString
                    onCode(i, char)
                }

                inString -> Unit

                char == ';' || opensHashComment(text, i) -> inComment = true

                else -> onCode(i, char)
            }

            i++
        }
    }

    /** `#!` opens a comment too, but not within a name: `a#!b` is one symbol. */
    private fun opensHashComment(text: String, index: Int): Boolean =
        text.startsWith("#!", index) && (index == 0 || !PhelSymbolChars.isSymbolPart(text[index - 1]))

    private companion object {
        val OPENERS = setOf('(', '[', '{')
        val CLOSERS = setOf(')', ']', '}')
    }
}
