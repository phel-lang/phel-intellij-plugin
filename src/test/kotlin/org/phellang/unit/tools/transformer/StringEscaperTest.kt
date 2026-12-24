package org.phellang.unit.tools.transformer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.phellang.tools.transformer.StringEscaper

class StringEscaperTest {

    @Test
    fun `should escape ampersand`() {
        val result = StringEscaper.escapeHtml("a & b")
        assertEquals("a &amp; b", result)
    }

    @Test
    fun `should escape less than`() {
        val result = StringEscaper.escapeHtml("<div>")
        assertEquals("&lt;div&gt;", result)
    }

    @Test
    fun `should escape greater than`() {
        val result = StringEscaper.escapeHtml("a > b")
        assertEquals("a &gt; b", result)
    }

    @Test
    fun `should escape all HTML special characters`() {
        val result = StringEscaper.escapeHtml("<tag attr=\"val\"> & text")
        assertEquals("&lt;tag attr=\"val\"&gt; &amp; text", result)
    }

    @Test
    fun `should handle empty string`() {
        val result = StringEscaper.escapeHtml("")
        assertEquals("", result)
    }

    @Test
    fun `should not modify string without special characters`() {
        val input = "plain text"
        val result = StringEscaper.escapeHtml(input)
        assertEquals(input, result)
    }
}
