package org.phellang.editor.enter

import com.intellij.openapi.editor.Document
import org.phellang.editor.indentation.PhelLineAnalyzer

class PhelEnterHandlerParenthesisManager {

    /** True when the code of the line, without a trailing comment, ends with `(` and no `)` follows the caret. */
    fun shouldAddClosingParenthesis(document: Document, caretPosition: Int, textBeforeCaret: String): Boolean {
        if (PhelLineAnalyzer(document).lastCodeCharacter(textBeforeCaret) != '(') {
            return false
        }

        val textAfterCaret = if (caretPosition < document.textLength) {
            document.text.substring(caretPosition).trimStart()
        } else {
            ""
        }

        return !textAfterCaret.startsWith(')')
    }

    fun createClosingParenthesisText(currentIndentationSpaces: Int): String {
        val closingIndent = " ".repeat(currentIndentationSpaces)
        return "\n$closingIndent)"
    }
}
