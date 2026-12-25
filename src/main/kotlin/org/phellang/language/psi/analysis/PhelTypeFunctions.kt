package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * The functions that a type-defining form defines beside the type itself.
 *
 * | Form                                   | Defines                        |
 * |----------------------------------------|--------------------------------|
 * | `defrecord`                            | `->Name`, `map->Name`, `Name?` |
 * | `deftype`                              | `->Name`, `Name?`              |
 * | `defstruct`, `defexception`, `defenum` | `Name?`                        |
 * | `defprotocol`, `definterface`          | one function for each method   |
 */
object PhelTypeFunctions {

    /**
     * One such function. [declaration] is the symbol it comes from: the type's name, or the method's.
     * [parameters] holds the parameters of each arity, as written, and nothing when a mistake hides them.
     */
    data class TypeFunction(val name: String, val declaration: PhelSymbol, val parameters: List<List<String>>)

    private const val CONSTRUCTOR_PREFIX = "->"
    private const val MAP_CONSTRUCTOR_PREFIX = "map->"
    private const val PREDICATE_SUFFIX = "?"

    /** Of a method that is written without a vector. */
    private val NO_PARAMETERS: List<List<String>> = listOf(emptyList())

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
            val fields = forms.filterIsInstance<PhelVec>().take(1)
            if (head in WITH_CONSTRUCTOR && fields.isNotEmpty()) {
                add(TypeFunction(CONSTRUCTOR_PREFIX + type.text, type, PhelParameterAnalyzer.parameterListsOf(fields)))
            }
            if (head in WITH_MAP_CONSTRUCTOR) add(TypeFunction(MAP_CONSTRUCTOR_PREFIX + type.text, type, listOf(listOf("m"))))
            add(TypeFunction(type.text + PREDICATE_SUFFIX, type, listOf(listOf("x"))))
        }
    }

    /**
     * What [name] becomes when its declaration is renamed to [newName]: `->Person` keeps its arrow. Any other name does
     * not ask for the declaration, as a rename would look it up again after each change.
     */
    fun renamed(name: String, newName: String, findDeclaration: () -> PsiElement?): String {
        val prefix = listOf(CONSTRUCTOR_PREFIX, MAP_CONSTRUCTOR_PREFIX).firstOrNull(name::startsWith).orEmpty()
        val suffix = PREDICATE_SUFFIX.takeIf(name::endsWith).orEmpty()
        if (prefix.isEmpty() && suffix.isEmpty()) return newName

        return when (findDeclaration()?.text) {
            name.removePrefix(prefix) -> prefix + newName
            name.removeSuffix(suffix) -> newName + suffix
            else -> newName
        }
    }

    private fun methodIn(form: PhelForm): TypeFunction? {
        val signature = PhelPsiUtils.activeForms(form as? PhelList ?: return null)
        val method = PhelPsiUtils.asSymbol(signature.firstOrNull()) ?: return null
        val vectors = signature.filterIsInstance<PhelVec>()

        return TypeFunction(
            method.text, method, if (vectors.isEmpty()) NO_PARAMETERS else PhelParameterAnalyzer.parameterListsOf(vectors)
        )
    }
}
