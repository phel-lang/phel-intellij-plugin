package org.phellang.inspection.analysis

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelStandardLibraryNamespaces.CORE_NAMESPACE
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelReadForms
import org.phellang.language.psi.analysis.PhelTopLevelForm
import org.phellang.language.psi.analysis.PhelTypeFunctions
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.references.PhelDefinitionSearcher
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * The names a file defines a second time (`PHEL004`), the functions a type or a protocol defines included.
 *
 * The compiler refuses the second definition once the first has a value. So `(declare f)` and `(def x)` come before
 * the real one, and `defonce` keeps what is there.
 */
internal object PhelDuplicateDefinitionFinder {

    data class Problem(val element: PsiElement, val name: String, val first: PsiElement, val isSameClassOnly: Boolean = false)

    private const val DECLARE = "declare"
    private const val DEFONCE = "defonce"
    private val VALUES = setOf("def", "def-", DEFONCE)
    private val MAY_BE_NIL = setOf("when", "when-not", "when-let", "when-some", "when-first", "if", "if-not", "if-let", "if-some", "cond", "case", "condp")
    private val NAMESPACE_FORMS = setOf("ns", "in-ns")

    /** These define functions, but no value under their own name. */
    private val WITHOUT_A_VALUE_OF_ITS_OWN = setOf("defenum", "definterface")

    /** What the macros without the star expand to, next to the functions: these only make the PHP class. */
    private val CLASS_ONLY = setOf("defstruct*", "defexception*", "definterface*")

    /** Each becomes a PHP class, whose name PHP reads without regard to case. */
    private val CLASSES = CLASS_ONLY + setOf("defstruct", "defrecord", "deftype", "defenum", "defexception", "definterface")

    /** What a definition may be nested in and still be made for sure to be one: no macro that could turn it into something else. */
    private val TRANSPARENT = PhelSpecialForms.FUNCTION_DEFINING + setOf("do", "let", "if", "if-not", "when", "when-not", "loop", "try")

    /** [className] is null for what becomes no PHP class of its own. */
    private class Definition(val list: PhelList, val head: String, val names: List<Pair<String, PsiElement>>, val className: PhelSymbol?)

    fun problemsIn(file: PhelFile): List<Problem> {
        // Core redefines names on purpose, and the compiler lets it.
        if (PhelNamespaceForm.fileNamespace(file)?.let(PhelNamespaceNames::normalizeNamespace) == CORE_NAMESPACE) return emptyList()

        val namespaces = mutableListOf(mutableListOf<Definition>())
        for (form in PsiTreeUtil.getChildrenOfTypeAsList(file, PhelForm::class.java)) {
            val isNamespaceForm = form is PhelList && PhelFormWalker.headText(form) in NAMESPACE_FORMS
            if (isNamespaceForm) namespaces += mutableListOf<Definition>()
            PhelTopLevelForm.of(form).definitions.mapNotNullTo(namespaces.last(), ::definitionIn)
        }

        return namespaces.flatMap(::problemsAmong)
    }

    private fun definitionIn(list: PhelList): Definition? {
        val head = PhelFormWalker.headText(list)
        if (head == null || head !in PhelSpecialForms.DEFINITION_FORMS) return null

        val className = PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(list).getOrNull(1)).takeIf { head in CLASSES }
        return Definition(list, head, namesDefinedBy(list, head), className)
    }

    /** [definitions] are those of one namespace, in the order of the file. */
    private fun problemsAmong(definitions: List<Definition>): List<Problem> {
        val repeatedNames = repeated(definitions.flatMap { definition -> definition.names.map { it.first } })
        val repeatedClasses = repeated(definitions.mapNotNull { it.className?.let(::phpNameOf) })
        val values = HashMap<String, PsiElement>()
        val classes = HashMap<String, PhelSymbol>()

        return definitions.mapNotNull { definition ->
            val isAlone = definition.names.none { it.first in repeatedNames } && definition.className?.let(::phpNameOf) !in repeatedClasses
            if (isAlone || !isMade(definition)) return@mapNotNull null

            val problem = problemWith(definition, values, classes)
            if (definition.list.parent is PhelFile) {
                if (hasValue(definition)) definition.names.forEach { (name, symbol) -> values.putIfAbsent(name, symbol) }
                definition.className?.let { classes.putIfAbsent(phpNameOf(it), it) }
            }
            problem
        }
    }

    private fun repeated(names: List<String>): Set<String> = names.groupingBy { it }.eachCount().filterValues { it > 1 }.keys

    /** [values] and [classes] are what the namespace has by then. */
    private fun problemWith(definition: Definition, values: Map<String, PsiElement>, classes: Map<String, PhelSymbol>): Problem? {
        val again = definition.names.firstOrNull { it.first in values }.takeIf { definition.head != DEFONCE }
        if (again != null) return Problem(again.second, again.first, values.getValue(again.first))

        val type = definition.className?.takeIf { definition.list.parent is PhelFile } ?: return null
        val sameClass = classes[phpNameOf(type)]?.takeIf { it.text != type.text } ?: return null
        return Problem(type, type.text, sameClass, isSameClassOnly = true)
    }

    /** False for a definition in a template, in code Phel skips, or in a macro that may do anything with it. */
    private fun isMade(definition: Definition): Boolean {
        val list = definition.list
        val isCertain = PhelFormWalker.enclosingCalls(list).all { PhelFormWalker.headText(it) in TRANSPARENT }
        if (!isCertain || PhelFormWalker.isInQuoteContext(list) || !PhelReadForms.isRead(list)) return false

        val headSymbol = PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(list).first()) ?: return false
        return PhelDefinitionSearcher.findInCurrentFile(headSymbol, definition.head).isEmpty()
    }

    private fun namesDefinedBy(list: PhelList, head: String): List<Pair<String, PsiElement>> {
        if (head in CLASS_ONLY) return emptyList()
        val forms = PhelPsiUtils.activeForms(list).drop(1)
        val own = when (head) {
            in WITHOUT_A_VALUE_OF_ITS_OWN -> emptyList()
            DECLARE -> forms.mapNotNull(PhelPsiUtils::asSymbol)
            else -> listOfNotNull(PhelPsiUtils.asSymbol(forms.firstOrNull()))
        }

        return own.map { it.text to it } + PhelTypeFunctions.definedBy(list).map { it.name to it.declaration }
    }

    /** False for `(def x)` and `(def x nil)`, and for a value such as `(when test 1)`, which may be nil. */
    private fun hasValue(definition: Definition): Boolean {
        if (definition.head == DECLARE) return false
        if (definition.head !in VALUES) return true
        val value = PhelPsiUtils.activeForms(definition.list).drop(2).lastOrNull() ?: return false

        return value.text != "nil" && (value as? PhelList)?.let(PhelFormWalker::headText) !in MAY_BE_NIL
    }

    private fun phpNameOf(type: PhelSymbol): String = type.text.replace('-', '_').lowercase()
}
