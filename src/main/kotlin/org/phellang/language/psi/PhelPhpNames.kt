package org.phellang.language.psi

/** What may follow `php/`, as upstream's `PhpIdentifier::assertReference` and `PhpVarNode::INFIX_OPERATORS` have it. */
object PhelPhpNames {

    private val OPERATORS = setOf(
        "+", "-", "*", ".", "/", "%", "=", "=&", "<", ">", "<=", ">=", "<=>", "===", "==", "!=", "!==", "|", "&", "**", "^",
        "<<", ">>", "!", "~",
    )
    private val SPECIAL_FORMS = setOf("aget-in", "aset-in", "apush-in", "aunset-in", "->")
    private val IDENTIFIER = Regex("""[A-Za-z_\x{80}-\x{10FFFF}][A-Za-z0-9_\x{80}-\x{10FFFF}]*""")

    /** True when [name], what follows `php/`, is an operator or a valid PHP function, constant or variable name. */
    fun isValid(name: String): Boolean = name in OPERATORS || name in SPECIAL_FORMS ||
            name.removePrefix("$").removePrefix("\\").split('\\', '/', '.').all(IDENTIFIER::matches)
}
