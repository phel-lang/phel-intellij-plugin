package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * The functions a type-defining form defines beside the type itself, which no `defn` spells out.
 *
 * | Form                           | Defines                               |
 * |--------------------------------|---------------------------------------|
 * | `defrecord`                    | `->Name`, `map->Name`, `Name?`        |
 * | `deftype`                      | `->Name`, `Name?`                     |
 * | `defstruct`, `defexception`, `defenum` | `Name?`                       |
 * | `defprotocol`, `definterface`  | one function for each method          |
 */
object PhelTypeFunctions {

    /**
     * One such function. [declaration] is the symbol it comes from: the type's name, or the method's.
     * [parameters] holds the parameters of each arity, as written.
     */
    data class TypeFunction(val name: String, val declaration: PhelSymbol, val parameters: List<List<String>>)

    private const val CONSTRUCTOR_PREFIX = "->"
    private const val MAP_CONSTRUCTOR_PREFIX = "map->"
    private const val PREDICATE_SUFFIX = "?"

    /** `(definterface Limits (check [this x]) :php/const (MAX 10))`: what follows is no method. */
    private const val INTERFACE_CONSTANTS = ":php/const"

    private val WITH_CONSTRUCTOR = setOf("defrecord", "deftype")
    private val WITH_MAP_CONSTRUCTOR = setOf("defrecord")
    private val WITH_PREDICATE = WITH_CONSTRUCTOR +
            setOf("defstruct", "defstruct*", "defexception", "defexception*", "defenum")
    private val WITH_METHODS = setOf("defprotocol", "definterface", "definterface*")

    fun definedBy(list: PhelList): List<TypeFunction> {
        val head = PhelFormWalker.headText(list)
        if (head !in WITH_PREDICATE && head !in WITH_METHODS) return emptyList()

        val forms = PhelPsiUtils.activeForms(list)
        val type = PhelPsiUtils.asSymbol(forms.getOrNull(1)) ?: return emptyList()
        if (head in WITH_METHODS) return forms.drop(2).takeWhile { it.text != INTERFACE_CONSTANTS }.mapNotNull(::methodIn)

        return buildList {
            val fields = forms.drop(2).firstNotNullOfOrNull(::vectorIn)?.let(::entriesOf)
            if (head in WITH_CONSTRUCTOR && fields != null) add(TypeFunction(CONSTRUCTOR_PREFIX + type.text, type, listOf(fields)))
            if (head in WITH_MAP_CONSTRUCTOR) add(TypeFunction(MAP_CONSTRUCTOR_PREFIX + type.text, type, listOf(listOf("m"))))
            add(TypeFunction(type.text + PREDICATE_SUFFIX, type, listOf(listOf("x"))))
        }
    }

    /**
     * What [name], the name of a function [declaration] stands for, becomes when [declaration] is renamed
     * to [newName]: `->Person` keeps its arrow.
     */
    fun renamed(name: String, declaration: PsiElement?, newName: String): String {
        val declared = declaration?.text ?: return newName

        return when (declared) {
            name.removePrefix(CONSTRUCTOR_PREFIX), name.removePrefix(MAP_CONSTRUCTOR_PREFIX) ->
                name.dropLast(declared.length) + newName

            name.removeSuffix(PREDICATE_SUFFIX) -> newName + name.drop(declared.length)
            else -> newName
        }
    }

    private fun methodIn(form: PhelForm): TypeFunction? {
        val signature = PhelPsiUtils.activeForms(PhelFormWalker.unwrapped(form) as? PhelList ?: return null)
        val method = PhelPsiUtils.asSymbol(signature.firstOrNull()) ?: return null

        return TypeFunction(method.text, method, signature.mapNotNull(::vectorIn).map(::entriesOf))
    }

    private fun vectorIn(form: PhelForm): PhelVec? = PhelFormWalker.unwrapped(form) as? PhelVec

    private fun entriesOf(vector: PhelVec): List<String> = PhelPsiUtils.activeForms(vector).map { it.text }
}
