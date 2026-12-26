package org.phellang.language.psi

import org.phellang.language.psi.files.PhelFile

/**
 * The spellings of PHP interop, see https://phel-lang.org/documentation/php-interop/.
 *
 * | Written                         | Means                      |
 * |---------------------------------|----------------------------|
 * | `(Foo. args)`, `(new Foo args)` | a new object               |
 * | `(.method obj args)`            | a method call              |
 * | `(.-field obj)`                 | a field                    |
 * | `(Foo/method args)`             | a static method call       |
 * | `Foo/CONST`, `Foo/$field`       | a constant, a static field |
 * | `Foo/.method`                   | a method, as a function    |
 *
 * Only the text tells a class from a Phel namespace: it starts with a `\` or an uppercase letter, or the file's
 * `(:use ...)` imports it.
 */
object PhelInteropShorthands {

    private const val NEW_KEYWORD = "new"

    const val PHP_QUALIFIER = "php/"

    const val STATIC_FIELD_MARK = "$"
    const val METHOD_MARK = "."

    /** The `$` of `Foo/$count` or the dot of `Foo/.area` for the [name] behind the `/`. PHP's own names have none. */
    fun memberMark(name: String): String =
        name.take(1).takeIf { it == STATIC_FIELD_MARK || it == METHOD_MARK }.orEmpty()

    fun isPhpQualified(text: String): Boolean = text.startsWith(PHP_QUALIFIER)

    /** True for a call that goes to PHP, `php/foo`, `.method` or `.-field`, and for core's `php-` helpers. */
    fun isInteropCall(name: String): Boolean = INTEROP_CALL_PREFIXES.any { name.startsWith(it) }

    private val INTEROP_CALL_PREFIXES = listOf(PHP_QUALIFIER, ".", "php-")

    fun isInteropClassName(text: String): Boolean {
        if (text.isEmpty()) return false
        if (text.startsWith("\\")) return true
        return text[0] in 'A'..'Z'
    }

    /**
     * True when [text] is one of the spellings above, or a class with a leading `\`.
     * [usedClasses] are the short names that the file's `(:use ...)` imports.
     */
    fun isInteropShorthand(text: String, usedClasses: Set<String> = emptySet()): Boolean {
        if (text.isEmpty()) return false

        // (.-field obj)
        if (text.length > 2 && text.startsWith(".-")) return true

        // (.method obj args), but not `.` and `..`
        if (text.length > 1 && text[0] == '.' && text[1] != '.' && text[1] != '-') return true

        // (ClassName. args)
        if (text.length > 1 && text.endsWith(".")) {
            val prefix = text.dropLast(1)
            if (isInteropClassName(prefix) || prefix in usedClasses) return true
        }

        if (text == NEW_KEYWORD) return true

        // ClassName/method or ClassName/CONST
        if (text.contains("/") && !text.startsWith("/") && !text.endsWith("/")) {
            val qualifier = text.substringBeforeLast('/')
            if (isInteropClassName(qualifier)) return true
            val shortQualifier = PhelNamespaceUtils.extractShortClassName(qualifier)
            if (shortQualifier != null && shortQualifier in usedClasses) return true
        }

        // \Foo or \Foo\Bar, a class on its own, as in a catch
        if (text.startsWith("\\") && !text.contains("/")) return true

        return false
    }

    fun isInteropShorthand(symbol: PhelSymbol): Boolean {
        val text = symbol.text
        val file = symbol.containingFile as? PhelFile
        val usedClasses = if (file != null) PhelNamespaceUtils.extractUsedClasses(file) else emptySet()
        return isInteropShorthand(text, usedClasses)
    }
}
