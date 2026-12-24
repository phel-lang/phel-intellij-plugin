package org.phellang.registry

import org.phellang.registry.PhelArity.Companion.parseAll

data class PhelArity(
    val params: List<String>,
    val variadic: Boolean,
) {
    val fixedCount: Int get() = if (variadic) params.size - 1 else params.size

    companion object {
        /** Reads one arity, such as `(name a b)` or `(name a b & rest)`. [parseAll] reads a signature with several. */
        fun parseSignature(signature: String): PhelArity? {
            val trimmed = signature.trim()
            if (!trimmed.startsWith("(") || !trimmed.endsWith(")")) return null
            val inner = trimmed.substring(1, trimmed.length - 1).trim()
            if (inner.isEmpty()) return null

            // `^string` and `^{:tag int}` are type tags of the parameter after them.
            val tokens = tokenize(inner).filterNot { it.startsWith("^") }
            if (tokens.isEmpty()) return null

            return fromTokens(withRestSpelledOut(tokens.drop(1))) // the first token is the function name
        }

        /** The registry also writes "zero or more" as a trailing `expr*`, as in `(apply f expr*)`. */
        private fun withRestSpelledOut(tokens: List<String>): List<String> {
            val last = tokens.lastOrNull() ?: return tokens
            if ("&" in tokens || last.length < 2 || !last.endsWith("*")) return tokens

            return tokens.dropLast(1) + "&" + last.dropLast(1)
        }

        fun fromParameterLists(parameterLists: List<List<String>>): List<PhelArity> =
            parameterLists.map(::fromParameters)

        /** Drops the `^tag` of each parameter. A destructuring form is one parameter. */
        private fun fromParameters(parameters: List<String>): PhelArity =
            fromTokens(parameters.mapNotNull(::labelOf))

        private fun labelOf(parameter: String): String? =
            tokenize(parameter).dropWhile { it.startsWith("^") }
                .joinToString(" ")
                .replace(LINE_BREAK, " ")
                .ifEmpty { null }

        private val LINE_BREAK = Regex("""\s*\n\s*""")

        private fun fromTokens(paramTokens: List<String>): PhelArity {
            val ampIndex = paramTokens.indexOf("&")
            if (ampIndex < 0) return PhelArity(params = paramTokens, variadic = false)

            val restName = paramTokens.getOrNull(ampIndex + 1) ?: "rest"
            return PhelArity(params = paramTokens.take(ampIndex) + restName, variadic = true)
        }

        fun parseAll(signature: String): List<PhelArity> =
            signature.lineSequence()
                .mapNotNull { parseSignature(it) }
                .toList()

        /** Splits at whitespace outside of brackets, so `[a b]` and `{n :name}` are one token each. */
        private fun tokenize(text: String): List<String> {
            val tokens = mutableListOf<String>()
            val current = StringBuilder()
            var depth = 0
            for (c in text) {
                when {
                    c == '[' || c == '{' || c == '(' -> {
                        depth++
                        current.append(c)
                    }

                    c == ']' || c == '}' || c == ')' -> {
                        depth--
                        current.append(c)
                    }

                    c.isWhitespace() && depth == 0 -> {
                        if (current.isNotEmpty()) {
                            tokens.add(current.toString())
                            current.clear()
                        }
                    }

                    else -> current.append(c)
                }
            }
            if (current.isNotEmpty()) tokens.add(current.toString())
            return tokens
        }
    }
}

fun List<PhelArity>.accepts(argCount: Int): Boolean {
    if (isEmpty()) return true // the arities are unknown
    for (arity in this) {
        if (arity.variadic) {
            if (argCount >= arity.fixedCount) return true
        } else {
            if (argCount == arity.params.size) return true
        }
    }
    return false
}

fun List<PhelArity>.describe(): String {
    if (isEmpty()) return "?"
    return joinToString(" or ") { arity ->
        if (arity.variadic) "${arity.fixedCount}+" else "${arity.params.size}"
    }
}

/** The arity that takes [argCount] arguments, a fixed one before a variadic one, or null when none does. */
fun List<PhelArity>.selectFor(argCount: Int): PhelArity? {
    val exact = firstOrNull { !it.variadic && it.params.size == argCount }
    if (exact != null) return exact
    return firstOrNull { it.variadic && argCount >= it.fixedCount }
}
