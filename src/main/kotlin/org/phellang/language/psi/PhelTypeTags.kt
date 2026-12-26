package org.phellang.language.psi

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Type tags: the symbol after `^` on a parameter, a binding or a definition, as in `(defn f [^map m] ...)`.
 *
 * A tag names a type, never a var, but the short ones (`^map`, `^set`, `^atom`) are also names of core functions.
 * So a feature that takes symbols for vars has to skip what [isTypeTag] accepts.
 */
object PhelTypeTags {

    /** The short tags and the class each stands for, from `Phel\Shared\TagResolver::TYPE_ALIASES` (v0.53.0). */
    val VALUE_TYPE_ALIASES: Map<String, String> = mapOf(
        "map" to "Phel\\Lang\\Collections\\Map\\PersistentMapInterface",
        "vector" to "Phel\\Lang\\Collections\\Vector\\PersistentVectorInterface",
        "set" to "Phel\\Lang\\Collections\\HashSet\\PersistentHashSetInterface",
        "list" to "Phel\\Lang\\Collections\\LinkedList\\PersistentListInterface",
        "keyword" to "Phel\\Lang\\Keyword",
        "symbol" to "Phel\\Lang\\Symbol",
        "atom" to "Phel\\Lang\\Atom",
    )

    /** The PHP types that Phel copies into the generated signature unchanged. */
    val PHP_TYPES: List<String> = listOf(
        "int", "float", "string", "bool", "array", "callable", "iterable", "object", "mixed", "null", "void", "never",
        "true", "false", "self", "static", "parent",
    )

    /** One member of a tag: `?map` is a nullable `map`, and `map|null` has two members. The [name] is at [range]. */
    data class Member(val name: String, val nullable: Boolean, val range: TextRange)

    private val MEMBER = Regex("""(\??)([^?|&][^|&]*)""")

    /** True for the tag of `^tag`, and of its long form `^{:tag tag}`. */
    fun isTypeTag(symbol: PhelSymbol): Boolean =
        symbol.parent is PhelMetadata || isTagEntry(PhelPsiUtils.formOf(symbol))

    /** The same for the token of a [string], as in `^"App.User"`. */
    fun isTagInString(string: PsiElement): Boolean =
        string.parent is PhelMetadata || (string.parent as? PhelLiteral)?.let(::isTagEntry) == true

    private fun isTagEntry(form: PhelForm): Boolean {
        val map = form.parent as? PhelMap ?: return false
        if (map.parent !is PhelMetadata) return false

        val entries = PhelPsiUtils.activeForms(map)
        val index = entries.indexOf(form)
        return index % 2 == 1 && entries[index - 1].text == ":tag"
    }

    /** The members of a union (`|`) or intersection (`&`), without their `?`. */
    fun members(tag: String): List<Member> = MEMBER.findAll(tag)
        .map { match ->
            val (questionMark, name) = match.destructured
            val start = match.range.first + questionMark.length
            Member(name, nullable = questionMark.isNotEmpty(), TextRange.from(start, name.length))
        }
        .toList()

    fun backingClass(name: String): String? = VALUE_TYPE_ALIASES[name]
}
