package org.phellang.indexing.scanner

import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelDefinitionPrivacy
import org.phellang.language.psi.analysis.PhelDocstringReader
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelTypeFunctions
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.registry.SymbolType

/** Reads the top-level definitions of a file. */
internal object PhelDefinitionScanner {

    /** A [definition], and the symbol of the file that names it. */
    class Found(val definition: PhelDefinition, val name: PhelSymbol)

    /** The public ones: only their own namespace can use the private ones. */
    fun definitionsIn(file: PhelFile): List<Found> = PhelFormWalker.topLevelCalls(file)
        .filterNot { PhelDefinitionPrivacy.isPrivate(PhelPsiUtils.activeForms(it)) }
        .flatMap(::definitionsBy)

    /** What [list] defines, private or not: a name, and the functions that come with a type. */
    fun definitionsBy(list: PhelList): List<Found> =
        definitionIn(list)?.let { listOf(it) + typeFunctionsOf(list, it.definition) }.orEmpty()

    private fun definitionIn(list: PhelList): Found? {
        // Active forms only: `(defn #_old new [x] ...)` defines `new`.
        val forms = PhelPsiUtils.activeForms(list)
        val keyword = PhelPsiUtils.asSymbol(forms.firstOrNull())?.text ?: return null
        val type = SymbolType.fromKeyword(keyword) ?: return null
        val name = PhelPsiUtils.asSymbol(forms.getOrNull(1)) ?: return null

        val parameterLists = PhelSignatureBuilder.parameterListsOf(type, forms)

        return Found(PhelDefinition(name.text, type, parameterLists, PhelDocstringReader.docstringOf(forms)), name)
    }

    /** `->Person` and the like, which exist as soon as the [type] that [list] defines does. */
    private fun typeFunctionsOf(list: PhelList, type: PhelDefinition): List<Found> =
        PhelTypeFunctions.definedBy(list).map { function ->
            val parameterLists = PhelSignatureBuilder.parameterListsOf(function)
            val definition = PhelDefinition(function.name, SymbolType.FUNCTION, parameterLists, type.docstring)

            Found(definition, function.declaration)
        }
}
