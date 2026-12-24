package org.phellang.editor.quote.integration

import com.intellij.codeInsight.editorActions.TypedHandlerDelegate
import com.intellij.openapi.editor.Document
import com.intellij.openapi.editor.Editor
import org.phellang.editor.quote.analysis.PhelQuotePositionAnalyzer
import org.phellang.editor.typing.context.PhelStringContextAnalyzer

object PhelTypingQuoteHandler {

    fun handleQuoteCharacter(editor: Editor, document: Document, offset: Int): TypedHandlerDelegate.Result {
        val text = document.charsSequence

        // If we're at a quote, skip over it instead of inserting a new pair
        if (PhelQuotePositionAnalyzer.isAtQuoteCharacter(text, offset)) {
            editor.caretModel.moveToOffset(offset + 1)
            return TypedHandlerDelegate.Result.STOP
        }

        if (!PhelStringContextAnalyzer.isInsideString(text, offset)) {
            insertQuotePair(editor, document, offset)
            return TypedHandlerDelegate.Result.STOP
        }

        return TypedHandlerDelegate.Result.CONTINUE
    }

    private fun insertQuotePair(editor: Editor, document: Document, offset: Int) {
        document.insertString(offset, "\"\"")
        editor.caretModel.moveToOffset(offset + 1)
    }
}
