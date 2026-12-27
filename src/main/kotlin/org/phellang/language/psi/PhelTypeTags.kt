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

    /** True for the tag of `^tag`, and for each type in its long form: `^{:tag tag}` or `^{:tag (int string)}`. */
    fun isTypeTag(symbol: PhelSymbol): Boolean =
        symbol.parent is PhelMetadata || isTagEntry(PhelPsiUtils.formOf(symbol))

    /** The same for the token of a [string], as in `^"App.User"`. */
    fun isTagInString(string: PsiElement): Boolean =
        string.parent is PhelMetadata || (string.parent as? PhelLiteral)?.let(::isTagEntry) == true

    private fun isTagEntry(form: PhelForm): Boolean {
        val tag = wholeTagAround(form)
        val map = tag.parent as? PhelMap ?: return false
        val metadata = map.parent as? PhelMetadata ?: return false
        if (tag !== form && isOnDefinedName(metadata)) return false

        val entries = PhelPsiUtils.activeForms(map)
        val index = entries.indexOf(tag)
        return index % 2 == 1 && entries[index - 1].text == ":tag"
    }

    /** In a tag, a list is a union of types, and a vector an intersection. */
    private tailrec fun wholeTagAround(form: PhelForm): PhelForm {
        val container = form.parent

        return if (container is PhelList || container is PhelVec) wholeTagAround(container) else form
    }

    /** The compiler runs the metadata of a name that it defines: the list in `(def ^{:tag (f)} x 1)` is a call. */
    private fun isOnDefinedName(metadata: PhelMetadata): Boolean {
        val name = metadata.parent
        val forms = PhelPsiUtils.activeForms(name.parent as? PhelList ?: return false)

        return forms.getOrNull(1) === name && PhelPsiUtils.asSymbol(forms[0])?.text in PhelSpecialForms.DEFINITION_FORMS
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
