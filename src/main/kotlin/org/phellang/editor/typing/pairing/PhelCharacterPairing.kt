package org.phellang.editor.typing.pairing

import com.intellij.openapi.editor.Document
import org.phellang.editor.typing.context.PhelStringContextAnalyzer

object PhelCharacterPairing {
    private val OPENING_TO_CLOSING = mapOf(
        '(' to ')',
        '[' to ']',
        '{' to '}'
    )

    private val CLOSING_CHARS = setOf(')', ']', '}')

    fun getClosingCharacter(openingChar: Char): Char? {
        return OPENING_TO_CLOSING[openingChar]
    }

    fun isClosingCharacter(c: Char): Boolean {
        return c in CLOSING_CHARS
    }

    fun shouldAutoClose(document: Document, offset: Int): Boolean {
        val text = document.charsSequence

        if (PhelStringContextAnalyzer.isInsideString(text, offset)) {
            return false
        }

        if (offset < text.length) {
            val charAtOffset = text[offset]
            if (charAtOffset == '"') {
                return false
            }
            
            if (charAtOffset.isLetterOrDigit() || charAtOffset == '-' || charAtOffset == '_') {
                return false
            }
        }

        return true
    }

    fun shouldSkipClosingChar(document: Document, offset: Int, closingChar: Char): Boolean {
        val text = document.charsSequence

        if (offset >= text.length) {
            return false
        }

        val charAtOffset = text[offset]

        return charAtOffset == closingChar
    }
}
