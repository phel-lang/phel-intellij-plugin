package org.phellang.tools.transformer

object StringEscaper {
    fun escapeHtml(text: String): String {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    }

    fun toKotlinString(text: String): String {
        val escaped = text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r")
            .replace("\t", "\\t").replace("$", "\\$")
        return "\"$escaped\""
    }

    /** A short text without quotes, line breaks or tags becomes a normal string literal instead. */
    fun toTripleQuotedString(text: String): String {
        if (!text.contains("\"") && !text.contains("\n") && !text.contains("<") && text.length < 80) {
            return toKotlinString(text)
        }

        val escaped = text.replace("$", "\${'$'}")
        return "\"\"\"\n$escaped\n\"\"\""
    }
}
