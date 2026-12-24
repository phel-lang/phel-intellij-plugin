package org.phellang.unit.editor.quote.integration

import com.intellij.codeInsight.editorActions.TypedHandlerDelegate
import com.intellij.openapi.editor.CaretModel
import com.intellij.openapi.editor.Document
import com.intellij.openapi.editor.Editor
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.mockito.Mockito.*
import org.phellang.editor.quote.integration.PhelTypingQuoteHandler

class PhelTypingQuoteHandlerTest {

    @Test
    fun `handleQuoteCharacter should skip existing quote`() {
        val editor = mock(Editor::class.java)
        val document = mock(Document::class.java)
        val caretModel = mock(CaretModel::class.java)
        val text = "hello\"world"

        `when`(editor.caretModel).thenReturn(caretModel)
        `when`(document.charsSequence).thenReturn(text)

        val result = PhelTypingQuoteHandler.handleQuoteCharacter(editor, document, 5)

        assertEquals(TypedHandlerDelegate.Result.STOP, result)
        verify(caretModel).moveToOffset(6)
        verify(document, never()).insertString(anyInt(), anyString())
    }

    @Test
    fun `handleQuoteCharacter should auto-close quote when appropriate`() {
        val editor = mock(Editor::class.java)
        val document = mock(Document::class.java)
        val caretModel = mock(CaretModel::class.java)
        val text = "hello world"

        `when`(editor.caretModel).thenReturn(caretModel)
        `when`(document.charsSequence).thenReturn(text)

        val result = PhelTypingQuoteHandler.handleQuoteCharacter(editor, document, 5)

        assertEquals(TypedHandlerDelegate.Result.STOP, result)
        verify(document).insertString(5, "\"\"")
        verify(caretModel).moveToOffset(6)
    }

    @Test
    fun `handleQuoteCharacter should continue when inside string`() {
        val editor = mock(Editor::class.java)
        val document = mock(Document::class.java)
        val text = "\"hello world\""

        `when`(document.charsSequence).thenReturn(text)

        val result = PhelTypingQuoteHandler.handleQuoteCharacter(editor, document, 5)

        assertEquals(TypedHandlerDelegate.Result.CONTINUE, result)
        verify(document, never()).insertString(anyInt(), anyString())
    }

    @ParameterizedTest
    @CsvSource(
        "'\"hello\"', 0, STOP, false",
        "'\"hello\"', 6, STOP, false",
        "'hello world', 5, STOP, true",
        "'hello', 5, STOP, true",
        "'\"hello world\"', 5, CONTINUE, false",
        "'\"inside string\"', 5, CONTINUE, false"
    )
    fun `a typed quote is skipped, closed or left to the editor`(
        text: String, offset: Int, expectedResult: TypedHandlerDelegate.Result, insertsPair: Boolean
    ) {
        val editor = mock(Editor::class.java)
        val document = mock(Document::class.java)
        val caretModel = mock(CaretModel::class.java)

        `when`(editor.caretModel).thenReturn(caretModel)
        `when`(document.charsSequence).thenReturn(text)

        val result = PhelTypingQuoteHandler.handleQuoteCharacter(editor, document, offset)

        assertEquals(expectedResult, result)
        if (insertsPair) {
            verify(document).insertString(offset, "\"\"")
        } else {
            verify(document, never()).insertString(anyInt(), anyString())
        }
        if (expectedResult == TypedHandlerDelegate.Result.STOP) {
            verify(caretModel).moveToOffset(offset + 1)
        } else {
            verify(caretModel, never()).moveToOffset(anyInt())
        }
    }
}
