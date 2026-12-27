package org.phellang.unit.tools.transformer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.phellang.tools.transformer.MarkdownToHtmlTransformer

class MarkdownToHtmlTransformerTest {

    private fun assertHtml(vararg expected: Pair<String, String>) {
        for ((markdown, html) in expected) assertEquals(html, MarkdownToHtmlTransformer.transform(markdown), markdown)
    }

    @Test
    fun `code, links, bold and italic`() = assertHtml(
        "Use `map` and `nil?`" to "Use <code>map</code> and <code>nil?</code>",
        "See [PHP docs](https://php.net) for more" to "See <a href=\"https://php.net\">PHP docs</a> for more",
        "This is **bold** text" to "This is <strong>bold</strong> text",
        "This is __bold__ text" to "This is <strong>bold</strong> text",
        "This is *italic* text" to "This is <em>italic</em> text",
        "This is _italic_ text" to "This is <em>italic</em> text",
        "snake_case_name" to "snake_case_name",
    )

    @Test
    fun `line breaks`() = assertHtml(
        "Line 1\nLine 2" to "Line 1<br />\nLine 2",
        "Paragraph 1\n\nParagraph 2" to "Paragraph 1<br /><br />\nParagraph 2",
        "A\n\n\n\n\nB" to "A<br /><br />\nB",
    )

    @Test
    fun `a code block keeps its text and its lines`() = assertHtml(
        "```phel\n(f *a* `b`)\n(g)\n```" to "<pre><code>\n(f *a* `b`)\n(g)\n</code></pre>",
        "```\n(f)\n```" to "<pre><code>\n(f)\n</code></pre>",
        "First:\n```phel\n(a)\n```\nSecond:\n```phel\n(b)\n```" to
                "First:<br />\n<pre><code>\n(a)\n</code></pre><br />\nSecond:<br />\n<pre><code>\n(b)\n</code></pre>",
    )

    @Test
    fun `the space around a text is left out`() = assertHtml(
        "" to "",
        "  text with spaces  " to "text with spaces",
    )
}
