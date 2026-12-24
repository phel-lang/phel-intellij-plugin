package org.phellang.language.psi.references

import com.intellij.openapi.util.Key
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelTypeFunctions
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi

internal object PhelDefinitionFinder {

    private val DEFINITIONS_BY_NAME_KEY: Key<CachedValue<Map<String, List<PsiElement>>>> =
        Key.create("phel.definitionsByName")

    /**
     * The definitions of [symbolName] anywhere in [file], in document order.
     * Quoted and `#_`-discarded ones are among them, although the compiler never sees those.
     */
    fun collectDefinitionsIn(file: PsiFile, symbolName: String): List<PsiElement> =
        definitionsByName(file)[symbolName].orEmpty()

    private fun definitionsByName(file: PsiFile): Map<String, List<PsiElement>> =
        cachedPerPsi(file, DEFINITIONS_BY_NAME_KEY) {
            PsiTreeUtil.findChildrenOfType(file, PhelList::class.java)
                .flatMap(::definitionsIn)
                .groupBy({ it.first }, { it.second })
        }

    /** Every name [list] defines, with the symbol that defines it: `->Person` too for a `(defrecord Person ...)`. */
    fun definitionsIn(list: PhelList): List<Pair<String, PsiElement>> =
        listOfNotNull(definedNameIn(list)?.let { it.text to it }) +
                PhelTypeFunctions.definedBy(list).map { it.name to it.declaration }

    private fun definedNameIn(list: PhelList): PsiElement? {
        val forms = PhelPsiUtils.activeForms(list)
        if (forms.size < 2) return null

        val defKeyword = PhelPsiUtils.asSymbol(forms[0]) ?: return null
        if (!isDefiningKeyword(defKeyword.text)) return null

        return PhelFormWalker.nameIntroducedBy(forms[1])
    }

    fun isDefiningKeyword(keyword: String?): Boolean = keyword in PhelSpecialForms.NAME_DECLARING
}
