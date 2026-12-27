package org.phellang.inspection.analysis

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.text.EditDistance
import org.phellang.indexing.PhelProjectSymbols
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelMetadata
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.analysis.PhelReadForms
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.references.PhelDefinitionSearcher
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Finds the type tags that name no type, such as `^long`, where the compiler makes them PHP types.
 *
 * PHP ignores the case of a class name, so `^closure` is a type, and so may be any other name. Only two kinds are
 * judged: the names people bring from other languages, and those that almost spell a type, such as `^strng`.
 */
internal object PhelUnknownTypeTagFinder {

    /** The names other languages use, with Phel's. */
    private val SYNONYMS = mapOf(
        "long" to "int", "integer" to "int", "short" to "int", "byte" to "int", "double" to "float", "boolean" to "bool",
        "str" to "string", "char" to "string", "fn" to "callable", "function" to "callable", "any" to "mixed",
    )
    private val TYPES = PhelTypeTags.PHP_TYPES + PhelTypeTags.VALUE_TYPE_ALIASES.keys
    private val LOWER_CASE_NAME = Regex("[a-z][A-Za-z0-9_-]*")

    /** Classes of PHP extensions that a type is one letter away from. */
    private val ALMOST_TYPES = setOf("pool", "stats")
    private const val REIFY = "reify"

    /** The methods of these have no `this` parameter in PHP, so its tag goes nowhere. */
    private val DROPS_THE_RECEIVER = setOf(REIFY, "defenum")

    /** `^private` for `^:private`: PHP reserves the name, so no class has it. */
    private const val PRIVATE = "private"

    /** The members of the tag [symbol] that name nothing, or none when it is no tag or not one that is checked. */
    fun unknownTypesIn(symbol: PhelSymbol): List<String> {
        if (!PhelTypeTags.isTypeTag(symbol)) return emptyList()
        val unknown = PhelTypeTags.members(symbol.text).map { it.name }.filter { isUnknown(it, symbol) }
        if (unknown.isEmpty() || !isChecked(symbol)) return emptyList()

        return unknown
    }

    /** False for a near miss, such as `^strng`: PHP may have a class of that name. */
    fun isCertain(name: String): Boolean = name in SYNONYMS || name == PRIVATE

    fun suggestionFor(name: String): String? = SYNONYMS[name] ?: typeSpelledAlmostLike(name)

    private fun typeSpelledAlmostLike(name: String): String? {
        if (!LOWER_CASE_NAME.matches(name) || name in TYPES || name in ALMOST_TYPES) return null

        return TYPES.map { it to EditDistance.optimalAlignment(name, it, true) }
            .filter { (type, distance) -> distance <= if (type.length > 4) 2 else 1 }
            .minByOrNull { (_, distance) -> distance }
            ?.first
    }

    private fun isUnknown(name: String, symbol: PhelSymbol): Boolean {
        if (name != PRIVATE && suggestionFor(name) == null) return false
        val file = symbol.containingFile as? PhelFile ?: return false

        return name !in PhelNamespaceUtils.extractUsedClasses(file) && !isDefined(name, symbol, file)
    }

    /** A struct, or anything else the namespace defines: the compiler takes the name for a type then. */
    private fun isDefined(name: String, symbol: PhelSymbol, file: PhelFile): Boolean {
        if (PhelDefinitionSearcher.findInCurrentFile(symbol, name).isNotEmpty()) return true
        val namespace = PhelNamespaceForm.fileNamespace(file) ?: return false

        return PhelProjectSymbols.of(file.project).findInNamespace(namespace, name) != null
    }

    private fun isChecked(symbol: PhelSymbol): Boolean {
        val tagged = PsiTreeUtil.getParentOfType(symbol, PhelMetadata::class.java)?.parent as? PhelForm ?: return false
        if (PhelFormWalker.isQuotedData(tagged) || !PhelReadForms.isRead(tagged)) return false

        return isField(tagged) || !isInAListOfTypes(symbol) && (isParameter(tagged) || isReturnType(tagged))
    }

    /** `^{:tag (long int)}`: the compiler drops such a tag from most functions, and finds nothing wrong with it. */
    private fun isInAListOfTypes(symbol: PhelSymbol): Boolean =
        PhelPsiUtils.formOf(symbol).parent.let { it is PhelList || it is PhelVec }

    private fun isField(tagged: PhelForm): Boolean =
        (tagged.parent as? PhelVec)?.let { isAt(2, it, PhelSpecialForms.WITH_FIELDS) } == true

    private fun isParameter(tagged: PhelForm): Boolean {
        val vector = tagged.parent as? PhelVec ?: return false
        if (!PhelParameterAnalyzer.isParameterVector(vector)) return false

        return holderOf(vector) !in DROPS_THE_RECEIVER || PhelPsiUtils.activeForms(vector).first() !== tagged
    }

    /** `(defn ^int f [x] ...)` or `(defn f ^int [x] ...)`. */
    private fun isReturnType(tagged: PhelForm): Boolean {
        if (tagged !is PhelVec) return isAt(1, tagged, PhelSpecialForms.FUNCTION_DEFINING - "fn")
        val function = PhelFormWalker.enclosingLists(tagged).firstOrNull() ?: return false

        return PhelParameterAnalyzer.declaresParameters(function) &&
                PhelParameterAnalyzer.findParameterVector(function) === tagged && holderOf(tagged) != REIFY
    }

    /** The form around the function [parameters] belongs to: the type of a method. */
    private fun holderOf(parameters: PhelVec): String? =
        PhelFormWalker.enclosingLists(parameters).elementAtOrNull(1)?.let(PhelFormWalker::headText)

    private fun isAt(index: Int, form: PsiElement, heads: Set<String>): Boolean {
        val list = form.parent as? PhelList ?: return false

        return PhelFormWalker.headText(list) in heads && PhelPsiUtils.activeForms(list).getOrNull(index) === form
    }
}
