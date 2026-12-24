package org.phellang.tools.transformer

/** The short text beside a completion: the first sentence of the description, cut when it is too long. */
object TailTextGenerator {

    private const val MAX_LENGTH = 100
    private const val TRUNCATED_LENGTH = 97

    /** Not the dot in `phel.test.gen`, `-128..127`, `i.e.` or `[k1 v1 ...]`, nor the end of `set!` or `??`. */
    private val SENTENCE_END = Regex("(?<![\\s.]|\\.[a-z])\\.(?=\\s|$)|[!?](?=\\s\\p{Lu}|$)")

    fun generate(description: String): String {
        val cleaned = cleanMarkdown(description)
        val firstSentence = extractFirstSentence(cleaned)
        return truncateIfNeeded(firstSentence)
    }

    private fun cleanMarkdown(text: String): String {
        return text
            .replace(Regex("```[\\s\\S]*?```"), "")
            .replace(Regex("`([^`]+)`"), "$1")
            .replace("\n", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun extractFirstSentence(text: String): String {
        return text.split(SENTENCE_END, limit = 2).first().trim()
    }

    private fun truncateIfNeeded(text: String): String {
        return if (text.length > MAX_LENGTH) {
            text.take(TRUNCATED_LENGTH) + "..."
        } else {
            text
        }
    }
}
