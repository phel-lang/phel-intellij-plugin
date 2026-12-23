package org.phellang.language.psi

import java.math.BigInteger

/**
 * What Phel's reader rejects inside a single literal, in the words it uses (`PHEL120`).
 *
 * Phel 1.0 made the reader strict: anything that starts like a number has to be one, and a keyword needs a name.
 * The lexer hands such text over as the literal it was meant to be, and this tells whether it is a valid one.
 */
object PhelLiteralSyntax {

    private const val DIGITS = """\d+(?:_\d+)*"""

    private val INTEGER = Regex("""[+-]?($DIGITS)""")
    private val BIG_INTEGER = Regex("""[+-]?(?:0|[1-9]\d*(?:_\d+)*)N""")
    private val BIG_DECIMAL = Regex("""[+-]?$DIGITS(?:\.$DIGITS)?(?:[eE][+-]?\d+)?M""")
    private val FLOAT = Regex("""[+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?""")
    private val HEXADECIMAL = Regex("""[+-]?0[xX]([0-9a-fA-F]+(?:_[0-9a-fA-F]+)*)""")
    private val BINARY = Regex("""[+-]?0[bB]([01]+(?:_[01]+)*)""")
    private val OCTAL = Regex("""[+-]?0([0-7]+(?:_[0-7]+)*)""")
    private val DECIMAL_WITH_LEADING_ZERO = Regex("""[+-]?0[\d_]*[89][\d_]*""")
    private val RADIX = Regex("""[+-]?([2-9]|[12]\d|3[0-6])[rR]([0-9a-zA-Z]+(?:_[0-9a-zA-Z]+)*)""")
    private val RATIO = Regex("""[+-]?$DIGITS/($DIGITS)""")

    /** A backslash and what it escapes, so that the second one of `\\400` is not taken for the start of an octal. */
    private val STRING_ESCAPE = Regex("""\\(?:([0-7]{1,3})|u\{([0-9a-fA-F]+)}|.)""", RegexOption.DOT_MATCHES_ALL)

    private const val MAX_BYTE = 0xFF
    private const val MAX_CODE_POINT = 0x10FFFF
    private val SURROGATES = 0xD800..0xDFFF

    /** Why [text] is no number, or null when it is one. */
    fun numberProblem(text: String): String? {
        val denominator = RATIO.matchEntire(text)?.groupValues?.get(1)

        return when {
            denominator != null -> "Invalid ratio $text: the denominator is zero".takeIf { denominator.all { it in "0_" } }
            isNumber(text) -> null
            else -> "Invalid number: $text"
        }
    }

    private fun isNumber(text: String): Boolean {
        RADIX.matchEntire(text)?.let { match ->
            val (base, digits) = match.destructured
            return digits.all { it == '_' || Character.digit(it, base.toInt()) >= 0 }
        }

        return integerValue(text) != null || BIG_DECIMAL.matches(text) || text.any { it in ".eE" } && FLOAT.matches(text)
    }

    /** The value of an integer literal in any notation, or null when [text] is no valid one. */
    fun integerValue(text: String): BigInteger? {
        val radix = RADIX.matchEntire(text)?.destructured
        val (digits, base) = when {
            DECIMAL_WITH_LEADING_ZERO.matches(text) -> return null
            BIG_INTEGER.matches(text) -> text.trimStart('+', '-').dropLast(1) to 10
            HEXADECIMAL.matches(text) -> HEXADECIMAL.matchEntire(text)!!.groupValues[1] to 16
            BINARY.matches(text) -> BINARY.matchEntire(text)!!.groupValues[1] to 2
            OCTAL.matches(text) -> OCTAL.matchEntire(text)!!.groupValues[1] to 8
            radix != null -> radix.component2() to radix.component1().toInt()
            INTEGER.matches(text) -> INTEGER.matchEntire(text)!!.groupValues[1] to 10
            else -> return null
        }
        val magnitude = digits.replace("_", "").toBigIntegerOrNull(base) ?: return null

        return if (text.startsWith("-")) magnitude.negate() else magnitude
    }

    /** Why [text] is no keyword, or null when it is one. `:/` is, so is `:a/b/c`, the `b/c` of `a`, and so is `::/a`. */
    fun keywordProblem(text: String): String? {
        if (text == ":/") return null
        val name = text.removePrefix(":").removePrefix(":")
        val isKeyword = name.isNotEmpty() && (text.startsWith("::") || !name.startsWith("/")) && name.indexOf('/') != name.lastIndex

        return if (isKeyword) null else "Invalid keyword: $text has no name"
    }

    /** The first escape sequence of the string [text] that names no character, or null. */
    fun stringProblem(text: String): String? =
        STRING_ESCAPE.findAll(text).firstNotNullOfOrNull { match ->
            val (octal, codePoint) = match.destructured
            when {
                octal.isNotEmpty() -> octalProblem("\\$octal", octal, "\\377")
                codePoint.isNotEmpty() && !isUnicodeScalar(codePoint) -> "Invalid escape sequence ${match.value}: not a Unicode character"
                else -> null
            }
        }

    /** Why the character literal [text] names no character, or null. */
    fun characterProblem(text: String): String? =
        text.removePrefix("\\o").takeIf { it != text && it.isNotEmpty() }?.let { octalProblem(text, it, "\\o377") }

    private fun octalProblem(text: String, digits: String, highest: String): String? =
        "Octal escape sequence out of range: $text is above $highest".takeIf { digits.toInt(8) > MAX_BYTE }

    private fun isUnicodeScalar(hexadecimal: String): Boolean {
        val codePoint = hexadecimal.trimStart('0').ifEmpty { "0" }.takeIf { it.length <= 6 }?.toInt(16) ?: return false
        return codePoint <= MAX_CODE_POINT && codePoint !in SURROGATES
    }
}
