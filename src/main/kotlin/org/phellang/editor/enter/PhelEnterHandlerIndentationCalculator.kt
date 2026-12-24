package org.phellang.editor.enter

import com.intellij.application.options.CodeStyle
import com.intellij.openapi.editor.Document
import com.intellij.psi.PsiFile
import org.phellang.editor.indentation.PhelIndentationCalculator

class PhelEnterHandlerIndentationCalculator {

    private val indentationCalculator = PhelIndentationCalculator()

    /** The whole indentation of the new line: one level per open bracket, as wide as the file's Code Style says. */
    fun targetIndentation(file: PsiFile, document: Document, currentLineNumber: Int, textBeforeCaret: String): String {
        val level = indentationCalculator.calculateIndentationLevel(document, currentLineNumber, textBeforeCaret)
        val options = CodeStyle.getIndentOptions(file)

        if (options.USE_TAB_CHARACTER) {
            return "\t".repeat(level)
        }

        return " ".repeat(level * options.INDENT_SIZE)
    }

    fun getCurrentIndentationSpaces(currentLineText: String): Int {
        return currentLineText.takeWhile { it.isWhitespace() }.length
    }
}
