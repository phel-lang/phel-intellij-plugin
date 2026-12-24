package org.phellang.language.psi

/**
 * What PHP's regex engine rejects in the pattern of a `#"..."` literal, which Phel compiles as it reads it (`PHEL120`).
 *
 * Only mistakes that are always wrong are found. A pattern with a construct this does not follow, such as `\Q...\E` or
 * `(?x)`, counts as valid.
 */
object PhelRegexSyntax {

    /** Constructs that change how the rest of the pattern reads. */
    private val NOT_FOLLOWED = Regex("""\\[QECo]|\(\*|\\N\{|\{\s*,|\{\d*\s|\{\d+,\d*\s|\[[.=]""")

    private val GROUP_START = Regex("""\(\?(?:[:=!>]|<[=!]|P?<([A-Za-z_]\w*)>|'([A-Za-z_]\w*)'|([imsU-]+)([:)]))""")
    private val COMMENT = Regex("""\(\?#[^)]*\)""")
    private val QUANTIFIER = Regex("""\{(\d+)(?:(,)(\d*))?}""")
    private val PROPERTY = Regex("""\\[pP](?:\{[^}]*}|[A-Za-z])""")
    private val REFERENCE = Regex("""\\[gk](?:\{[^}]+}|<[^>]+>|'[^']+'|[+-]?\d+)""")
    private val HEXADECIMAL = Regex("""\\x(?:\{[^}]*}|[0-9a-fA-F]{0,2})""")
    private val OCTAL = Regex("""\\[0-7]{1,3}""")
    private val CLASS_NAME = Regex("""\[:\^?[a-z]+:]""")

    private const val MAX_REPETITIONS = 65535
    private const val MEANINGLESS_ESCAPES = "FIJLMOTUYijlmquy"
    private const val POSITIONS = "ABGKZbz"
    private const val CHARACTER_KINDS = "DHSVWdhsvw"
    private const val NOT_IN_A_CLASS = "ABGKNRXZz"
    private val NAME_STARTS = ('0'..'9') + setOf('{', '<', '\'', '+', '-')
    private val CONTROL_CHARACTERS = mapOf('a' to 7, 'b' to 8, 'e' to 27, 'f' to 12, 'n' to 10, 'r' to 13, 't' to 9)

    /** Why the literal [text], its `#"` and `"` included, is no valid regex, or null. */
    fun problemIn(text: String): String? {
        val pattern = text.removePrefix("#").removeSurrounding("\"").replace("\\\"", "\"")
        if (NOT_FOLLOWED.containsMatchIn(pattern)) return null

        return Scanner(pattern).firstProblem()
    }

    private class Scanner(private val pattern: String) {
        private var index = 0
        private var openGroups = 0
        private var groups = 0
        private var highestReference = 0
        private val names = mutableSetOf<String>()

        /** Whether what precedes [index] can take a quantifier. */
        private var isRepeatable = false
        private var isUnclear = false

        fun firstProblem(): String? {
            while (index < pattern.length) {
                val problem = next()
                if (isUnclear) return null
                if (problem != null) return problem
            }

            return when {
                openGroups > 0 -> "a ) is missing"
                highestReference > groups -> "\\$highestReference refers to a group that is not there"
                else -> null
            }
        }

        private fun next(): String? = when (pattern[index]) {
            '\\' -> escape()
            '[' -> characterClass()
            '(' -> group()
            ')' -> closeGroup()
            '*', '+', '?' -> quantifier(length = 1)
            '{' -> repetitions()
            '|', '^', '$' -> read(1, repeatable = false)
            else -> read(1)
        }

        private fun read(length: Int, repeatable: Boolean = true): String? {
            index += length
            isRepeatable = repeatable
            return null
        }

        private fun read(match: MatchResult?): String? = if (match == null) unclear() else read(match.value.length)

        private fun unclear(): String? {
            isUnclear = true
            return null
        }

        private fun escape(): String? {
            val escaped = pattern.getOrNull(index + 1) ?: return unclear()

            return when (escaped) {
                in MEANINGLESS_ESCAPES -> "\\$escaped has no meaning"
                in POSITIONS -> read(2, repeatable = false)
                'p', 'P' -> property()
                'g', 'k' -> namedReference()
                'x' -> read(HEXADECIMAL.matchAt(pattern, index))
                'c' -> if (index + 2 < pattern.length) read(3) else unclear()
                in '1'..'9' -> reference()
                else -> read(2)
            }
        }

        private fun property(): String? {
            val match = PROPERTY.matchAt(pattern, index) ?: return "${pattern.substring(index, index + 2)} needs a property, as in \\p{L}"
            return read(match)
        }

        private fun namedReference(): String? {
            if (pattern.getOrNull(index + 2) in NAME_STARTS) return read(REFERENCE.matchAt(pattern, index))
            return "${pattern.substring(index, index + 2)} needs a group, as in \\k<name>"
        }

        /** `\1` to `\9` always refer to a group; `\10` and up may be an octal character. */
        private fun reference(): String? {
            val digits = pattern.drop(index + 1).takeWhile(Char::isDigit)
            if (digits.length == 1) highestReference = maxOf(highestReference, digits.toInt())
            return read(1 + digits.length)
        }

        private fun group(): String? {
            openGroups++
            if (pattern.getOrNull(index + 1) != '?') {
                groups++
                return read(1, repeatable = false)
            }
            COMMENT.matchAt(pattern, index)?.let {
                openGroups--
                // `a{2}(?#two)?` makes the quantifier before the comment a lazy one.
                return if (isRepeatable) read(it.value.length) else unclear()
            }
            val start = GROUP_START.matchAt(pattern, index) ?: return unclear()
            val name = start.groupValues[1] + start.groupValues[2]
            if (name.isNotEmpty()) {
                groups++
                if (!names.add(name)) return "two groups are named $name"
            }
            if (start.groupValues[4] == ")") openGroups--

            return read(start.value.length, repeatable = false)
        }

        private fun closeGroup(): String? {
            if (openGroups == 0) return "a ) closes nothing"
            openGroups--
            return read(1)
        }

        private fun repetitions(): String? {
            val (least, comma, most) = QUANTIFIER.matchAt(pattern, index)?.destructured ?: return read(1)
            val minimum = least.toIntOrNull() ?: Int.MAX_VALUE
            val maximum = if (most.isEmpty()) minimum else most.toIntOrNull() ?: Int.MAX_VALUE
            val quantifier = "{$least$comma$most}"

            return when {
                minimum > MAX_REPETITIONS || maximum > MAX_REPETITIONS -> "$quantifier is more than $MAX_REPETITIONS"
                minimum > maximum -> "the numbers in $quantifier are in the wrong order"
                else -> quantifier(quantifier.length)
            }
        }

        private fun quantifier(length: Int): String? {
            if (!isRepeatable) return "${pattern.substring(index, index + length)} has nothing to repeat"
            val isLazyOrPossessive = pattern.getOrNull(index + length) in setOf('?', '+')
            return read(if (isLazyOrPossessive) length + 1 else length, repeatable = false)
        }

        private fun characterClass(): String? {
            CLASS_NAME.matchAt(pattern, index)?.let { return "${it.value} only works inside another [...]" }
            index++
            if (pattern.getOrNull(index) == '^') index++

            var isFirst = true
            while (index < pattern.length) {
                if (pattern[index] == ']' && !isFirst) return read(1)
                isFirst = false

                val problem = classEntry()
                if (isUnclear || problem != null) return problem
            }

            return "a ] is missing"
        }

        /** One character, kind of character or range of a `[...]`. */
        private fun classEntry(): String? {
            val start = index
            val first = classMember()
            if (isUnclear || pattern.getOrNull(index) != '-' || pattern.getOrNull(index + 1) in setOf(null, ']')) return first.problem

            index++
            val last = classMember()
            val range = pattern.substring(start, index)
            // A - right after a range stands for itself.
            if (pattern.getOrNull(index) == '-') index++

            return first.problem ?: last.problem ?: when {
                first.isKind || last.isKind -> "$range is no range; write the - last"
                first.codePoint != null && last.codePoint != null && first.codePoint > last.codePoint -> "the range $range is in the wrong order"
                else -> null
            }
        }

        /** [codePoint] is null for a kind of character, such as `\d`, and for one whose code is not worked out. */
        private inner class Member(val codePoint: Int? = null, val isKind: Boolean = false, val problem: String? = null)

        private fun classMember(): Member {
            CLASS_NAME.matchAt(pattern, index)?.let { return kind(it.value.length) }
            if (pattern[index] != '\\') return character(pattern.codePointAt(index), Character.charCount(pattern.codePointAt(index)))
            val escaped = pattern.getOrNull(index + 1)

            return when (escaped) {
                null, 'g', 'k', in NOT_IN_A_CLASS -> Member(problem = unclear())
                in MEANINGLESS_ESCAPES -> Member(problem = "\\$escaped has no meaning")
                in CHARACTER_KINDS -> kind(2)
                'p', 'P' -> PROPERTY.matchAt(pattern, index)?.let { kind(it.value.length) } ?: Member(problem = property())
                'x' -> character(null, HEXADECIMAL.matchAt(pattern, index)!!.value.length)
                'c' -> if (index + 2 < pattern.length) character(null, 3) else Member(problem = unclear())
                in '0'..'7' -> character(null, OCTAL.matchAt(pattern, index)!!.value.length)
                in CONTROL_CHARACTERS -> character(CONTROL_CHARACTERS[escaped], 2)
                else -> character(pattern.codePointAt(index + 1), 1 + Character.charCount(pattern.codePointAt(index + 1)))
            }
        }

        private fun kind(length: Int): Member = Member(isKind = true).also { index += length }

        private fun character(codePoint: Int?, length: Int): Member = Member(codePoint).also { index += length }
    }
}
