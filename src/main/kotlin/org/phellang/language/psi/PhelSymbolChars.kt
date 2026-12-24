package org.phellang.language.psi

/**
 * The characters of a symbol. Mirrors `ATOM_START` and `ATOM_CONT` in `Phel.flex`, where a comma is whitespace. Only
 * `"` differs: `a"b` is one symbol there, but the completion popup must not take the quote of a string for a name.
 */
object PhelSymbolChars {

    private val NEVER = setOf(
        '(', ')', '[', ']', '{', '}',
        ',', '`', '@', ';', '"',
        ' ', '\n', '\r', '\t',
    )

    /** Inside a symbol these are ordinary characters, as in `name#`. In front of one they are a prefix. */
    private val NEVER_FIRST = NEVER + setOf('\'', '#', '~', '^')

    fun isSymbolStart(c: Char): Boolean = c !in NEVER_FIRST

    fun isSymbolPart(c: Char): Boolean = c !in NEVER
}
