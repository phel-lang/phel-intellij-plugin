package org.phellang.unit.editor.typing.pairing

import com.intellij.openapi.editor.Document
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito.*
import org.phellang.editor.typing.pairing.PhelCharacterPairing

class PhelCharacterPairingTest {

    private lateinit var mockDocument: Document

    @BeforeEach
    fun setUp() {
        mockDocument = mock(Document::class.java)
    }

    @ParameterizedTest
    @CsvSource(
        "'(', ')'", "'[', ']'", "'{', '}'"
    )
    fun `getClosingCharacter should return correct closing character`(opening: Char, expected: Char) {
        val result = PhelCharacterPairing.getClosingCharacter(opening)

        assertEquals(expected, result)
    }

    @ParameterizedTest
    @ValueSource(chars = ['a', 'b', 'c', '1', '2', '3', ' ', '\n', '\t'])
    fun `getClosingCharacter should return null for non-opening characters`(c: Char) {
        val result = PhelCharacterPairing.getClosingCharacter(c)

        assertNull(result)
    }

    @ParameterizedTest
    @ValueSource(chars = [')', ']', '}'])
    fun `isClosingCharacter should return true for closing characters`(c: Char) {
        val result = PhelCharacterPairing.isClosingCharacter(c)

        assertTrue(result)
    }

    @ParameterizedTest
    @ValueSource(chars = ['(', '[', '{', 'a', 'b', 'c', '1', '2', '3'])
    fun `isClosingCharacter should return false for non-closing characters`(c: Char) {
        val result = PhelCharacterPairing.isClosingCharacter(c)

        assertFalse(result)
    }

    @Test
    fun `shouldAutoClose should return true for normal text`() {
        val text = "hello world"
        `when`(mockDocument.charsSequence).thenReturn(text)

        val result = PhelCharacterPairing.shouldAutoClose(mockDocument, 5)

        assertTrue(result)
    }

    @Test
    fun `shouldAutoClose should return false when inside string`() {
        val text = "\"hello world\""
        `when`(mockDocument.charsSequence).thenReturn(text)

        val result = PhelCharacterPairing.shouldAutoClose(mockDocument, 5)

        assertFalse(result)
    }

    @Test
    fun `shouldAutoClose should return false when next character is alphanumeric`() {
        val text = "hello"
        `when`(mockDocument.charsSequence).thenReturn(text)

        val result = PhelCharacterPairing.shouldAutoClose(mockDocument, 0) // Next char is 'h'

        assertFalse(result)
    }

    @Test
    fun `shouldAutoClose should return false when next character is dash`() {
        val text = "test-symbol"
        `when`(mockDocument.charsSequence).thenReturn(text)

        val result = PhelCharacterPairing.shouldAutoClose(mockDocument, 4) // Next char is '-'

        assertFalse(result)
    }

    @Test
    fun `shouldAutoClose should return false when next character is underscore`() {
        val text = "test_symbol"
        `when`(mockDocument.charsSequence).thenReturn(text)

        val result = PhelCharacterPairing.shouldAutoClose(mockDocument, 4) // Next char is '_'

        assertFalse(result)
    }

    @Test
    fun `shouldAutoClose should return true when next character is whitespace`() {
        val text = "hello world"
        `when`(mockDocument.charsSequence).thenReturn(text)

        val result = PhelCharacterPairing.shouldAutoClose(mockDocument, 5) // Next char is ' '

        assertTrue(result)
    }

    @Test
    fun `shouldAutoClose should return true at end of document`() {
        val text = "hello"
        `when`(mockDocument.charsSequence).thenReturn(text)

        val result = PhelCharacterPairing.shouldAutoClose(mockDocument, 5) // At end

        assertTrue(result)
    }

    @Test
    fun `shouldSkipClosingChar should return true when closing char is already present`() {
        val text = "hello)"
        `when`(mockDocument.charsSequence).thenReturn(text)

        val result = PhelCharacterPairing.shouldSkipClosingChar(mockDocument, 5, ')')

        assertTrue(result)
    }

    @Test
    fun `shouldSkipClosingChar should return false when different char is present`() {
        val text = "hello]"
        `when`(mockDocument.charsSequence).thenReturn(text)

        val result = PhelCharacterPairing.shouldSkipClosingChar(mockDocument, 5, ')')

        assertFalse(result)
    }

    @Test
    fun `shouldSkipClosingChar should return false at end of document`() {
        val text = "hello"
        `when`(mockDocument.charsSequence).thenReturn(text)

        val result = PhelCharacterPairing.shouldSkipClosingChar(mockDocument, 5, ')')

        assertFalse(result)
    }
}
