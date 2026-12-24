package org.phellang.registry

import org.phellang.registry.PhelArity.Companion.parseAll

data class PhelArity(
    val params: List<String>,
    val variadic: Boolean,
) {
    val fixedCount: Int get() = if (variadic) params.size - 1 else params.size

    companion object {
        /**
         * Parses a signature string like "(name a b)" or "(name a b & rest)".
         * For multi-arity (newline-separated), call [parseAll].
         */
        fun parseSignature(signature: String): PhelArity? {
            val trimmed = signature.trim()
            if (!trimmed.startsWith("(") || !trimmed.endsWith(")")) return null
            val inner = trimmed.substring(1, trimmed.length - 1).trim()
            if (inner.isEmpty()) return null

            // A `^string` or `^{:tag int}` before a parameter is its type tag, not one more parameter:
            // `(defn f [^string s] ...)` takes one argument, and was flagged when called with one.
            val tokens = tokenize(inner).filterNot { it.startsWith("^") }
            if (tokens.isEmpty()) return null

            return fromTokens(withRestSpelledOut(tokens.drop(1))) // first token is the function name
        }

        /** The registry also writes "zero or more" as a trailing `expr*`, as in `(apply f expr*)`. */
        private fun withRestSpelledOut(tokens: List<String>): List<String> {
            val last = tokens.lastOrNull() ?: return tokens
            if ("&" in tokens || last.length < 2 || !last.endsWith("*")) return tokens

            return tokens.dropLast(1) + "&" + last.dropLast(1)
        }

        /** One arity for each parameter list a definition writes out. */
        fun fromParameterLists(parameterLists: List<List<String>>): List<PhelArity> =
            parameterLists.map(::fromParameters)

        /** A form still carries its `^tag`, and is one parameter however it is laid out. */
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

        /**
         * Splits the parameter region into top-level tokens. Vectors and maps used for
         * destructuring count as a single token; their inner text is preserved literally.
         */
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
    if (isEmpty()) return true // unknown arity -- don't flag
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

/** Returns the arity that best matches the given argument count, or null when none does. */
fun List<PhelArity>.selectFor(argCount: Int): PhelArity? {
    // Prefer exact-fixed match first.
    val exact = firstOrNull { !it.variadic && it.params.size == argCount }
    if (exact != null) return exact
    return firstOrNull { it.variadic && argCount >= it.fixedCount }
}
