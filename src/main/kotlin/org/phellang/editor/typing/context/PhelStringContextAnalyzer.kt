package org.phellang.editor.typing.context

object PhelStringContextAnalyzer {
    fun isInsideString(text: CharSequence, offset: Int): Boolean {
        if (offset < 0 || offset >= text.length) {
            return false
        }
        if (text.isEmpty()) {
            return false
        }

        var quoteCount = 0
        var i = 0
        while (i < offset && i < text.length) {
            val c = text[i]
            if (c == '"') {
                if (!isEscapedQuote(text, i)) {
                    quoteCount++
                }
            }
            i++
        }

        return quoteCount % 2 == 1
    }

    private fun isEscapedQuote(text: CharSequence, quotePosition: Int): Boolean {
        var backslashCount = 0
        var j = quotePosition - 1
        while (j >= 0 && text[j] == '\\') {
            backslashCount++
            j--
        }
        return backslashCount % 2 == 1
    }
}
