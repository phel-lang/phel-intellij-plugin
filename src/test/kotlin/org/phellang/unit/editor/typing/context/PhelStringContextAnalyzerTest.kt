package org.phellang.unit.editor.typing.context

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.phellang.editor.typing.context.PhelStringContextAnalyzer

class PhelStringContextAnalyzerTest {

    @Test
    fun `isInsideString should return false for empty text`() {
        val result = PhelStringContextAnalyzer.isInsideString("", 0)

        assertFalse(result)
    }

    @Test
    fun `isInsideString should return false when no quotes present`() {
        val text = "hello world"
        val result = PhelStringContextAnalyzer.isInsideString(text, 5)

        assertFalse(result)
    }

    @Test
    fun `isInsideString should return true when inside simple string`() {
        val text = "\"hello world\""
        val result = PhelStringContextAnalyzer.isInsideString(text, 5)

        assertTrue(result)
    }

    @Test
    fun `isInsideString should return false when outside string`() {
        val text = "\"hello\" world"
        val result = PhelStringContextAnalyzer.isInsideString(text, 10)

        assertFalse(result)
    }

    @Test
    fun `isInsideString should handle escaped quotes correctly`() {
        val text = "\"hello \\\"world\\\" test\""
        val result = PhelStringContextAnalyzer.isInsideString(text, 15)

        assertTrue(result)
    }

    @Test
    fun `isInsideString should handle multiple strings`() {
        val text = "\"first\" \"second\" \"third\""

        assertFalse(PhelStringContextAnalyzer.isInsideString(text, 0))
        assertTrue(PhelStringContextAnalyzer.isInsideString(text, 3))
        assertFalse(PhelStringContextAnalyzer.isInsideString(text, 7))
        assertFalse(PhelStringContextAnalyzer.isInsideString(text, 8))
        assertTrue(PhelStringContextAnalyzer.isInsideString(text, 11))
        assertFalse(PhelStringContextAnalyzer.isInsideString(text, 16))
        assertTrue(PhelStringContextAnalyzer.isInsideString(text, 19))
    }

    @Test
    fun `isInsideString should handle various positions correctly`() {
        val testCases = listOf(
            Triple("\"hello\"", 0, false),
            Triple("\"hello\"", 1, true),
            Triple("\"hello\"", 5, true),
            Triple("\"hello\"", 6, true),   // At closing quote (still inside)
            Triple("\"hello\"", 7, false)
        )

        testCases.forEach { (text, offset, expected) ->
            val result = PhelStringContextAnalyzer.isInsideString(text, offset)
            assertEquals(expected, result, "Failed for '$text' at offset $offset")
        }
    }

    @Test
    fun `string context should handle complex escaped scenarios`() {
        val text = "\"start \\\\\\\" middle \\\" end\""

        assertTrue(PhelStringContextAnalyzer.isInsideString(text, 5))
        assertTrue(PhelStringContextAnalyzer.isInsideString(text, 10))
        assertTrue(PhelStringContextAnalyzer.isInsideString(text, 20))
        assertTrue(PhelStringContextAnalyzer.isInsideString(text, 25))
    }

    @Test
    fun `analyzer should handle edge cases gracefully`() {
        val text = "\"hello\""

        assertFalse(PhelStringContextAnalyzer.isInsideString(text, 0))
        assertTrue(PhelStringContextAnalyzer.isInsideString(text, 1))
        assertTrue(PhelStringContextAnalyzer.isInsideString(text, 6))
        assertFalse(PhelStringContextAnalyzer.isInsideString(text, 7))
    }

    @Test
    fun `analyzer should handle offset beyond text length`() {
        val text = "\"hello\""

        assertDoesNotThrow {
            PhelStringContextAnalyzer.isInsideString(text, 100)
        }

        assertFalse(PhelStringContextAnalyzer.isInsideString(text, 100))
    }

    @Test
    fun `analyzer should handle negative offset gracefully`() {
        val text = "\"hello\""

        assertDoesNotThrow {
            PhelStringContextAnalyzer.isInsideString(text, -1)
        }

        assertFalse(PhelStringContextAnalyzer.isInsideString(text, -1))
    }
}
