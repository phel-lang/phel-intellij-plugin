package org.phellang.tools.transformer

/** Covers what docstrings use: code blocks, inline code, links, bold, italic and line breaks. */
object MarkdownToHtmlTransformer {
    fun transform(markdown: String): String {
        val codeBlockPlaceholders = mutableMapOf<String, String>()
        var placeholderIndex = 0

        // Code blocks are taken out first, so that the conversions below do not change their content.
        var result = markdown.replace(Regex("```(?:phel)?\\s*\\n([\\s\\S]*?)```")) { match ->
            val code = match.groupValues[1].trimEnd()
            val placeholder = "\u0000CODE_BLOCK_${placeholderIndex++}\u0000"
            codeBlockPlaceholders[placeholder] = "<pre><code>\n$code\n</code></pre>"
            placeholder
        }

        result = convertInlineCode(result)
        result = convertLinks(result)
        result = convertBold(result)
        result = convertItalic(result)
        result = convertNewlines(result)

        codeBlockPlaceholders.forEach { (placeholder, codeBlock) ->
            result = result.replace(placeholder, codeBlock)
        }

        return result.trim()
    }

    private fun convertInlineCode(text: String): String {
        return text.replace(Regex("`([^`]+)`"), "<code>$1</code>")
    }

    private fun convertLinks(text: String): String {
        return text.replace(Regex("\\[([^]]+)]\\(([^)]+)\\)"), "<a href=\"$2\">$1</a>")
    }

    private fun convertBold(text: String): String {
        return text.replace(Regex("\\*\\*([^*]+)\\*\\*"), "<strong>$1</strong>")
            .replace(Regex("__([^_]+)__"), "<strong>$1</strong>")
    }

    private fun convertItalic(text: String): String {
        return text.replace(Regex("(?<![\\w*])\\*([^*]+)\\*(?![\\w*])"), "<em>$1</em>")
            .replace(Regex("(?<![\\w_])_([^_]+)_(?![\\w_])"), "<em>$1</em>")
    }

    private fun convertNewlines(text: String): String {
        var result = text
        result = result.replace(Regex("\\n{3,}"), "\n\n")
        result = result.replace("\n\n", "<br /><br />\n")
        result = result.replace("\n", "<br />\n")
        result = result.replace(Regex("(<br />\\s*){3,}"), "<br /><br />\n")
        return result
    }
}
