package org.phellang.inspection.analysis

import com.intellij.openapi.util.Key
import com.intellij.psi.PsiFile
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.analysis.PhelDefinitionPrivacy
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi

/** Finds a private top-level definition that its own file, the only one that can use it, never mentions. */
internal object PhelUnusedPrivateDefinitionFinder {

    private val SYMBOL_COUNTS_KEY: Key<CachedValue<Map<String, Int>>> = Key.create("phel.unusedPrivate.symbolCounts")

    /** The names of the unused private definitions in [file]. */
    fun unusedPrivateDefinitionsIn(file: PhelFile): List<PhelSymbol> =
        PhelPsiUtils.activeForms(file).filterIsInstance<PhelList>().mapNotNull(::unusedPrivateDefinition)

    /** The defined name when [list] is a private definition nothing else in the file mentions. */
    private fun unusedPrivateDefinition(list: PhelList): PhelSymbol? {
        val forms = PhelPsiUtils.activeForms(list)
        if (forms.size < 2) return null

        val keyword = PhelPsiUtils.asSymbol(forms[0])?.text ?: return null
        if (keyword !in PhelSpecialForms.DEFINITION_FORMS) return null

        if (!PhelDefinitionPrivacy.isPrivateKeyword(keyword) && !PhelDefinitionPrivacy.isPrivate(forms)) return null

        val name = PhelPsiUtils.asSymbol(forms[1]) ?: return null
        val nameText = name.text

        return if (isReferenced(name, nameText)) null else name
    }

    /** A recursive call counts as a use, so a function that only calls itself is not reported. */
    private fun isReferenced(nameSymbol: PhelSymbol, name: String): Boolean {
        // The defining name is one of the counted symbols, unless it is itself a tag.
        val spellings = symbolCounts(nameSymbol.containingFile)[name] ?: 0
        val ownName = if (PhelTypeTags.isTypeTag(nameSymbol)) 0 else 1

        return spellings - ownName > 0
    }

    /** How many symbols in [file] spell each name. A type tag is no use: `^vector` names a type. */
    private fun symbolCounts(file: PsiFile): Map<String, Int> =
        cachedPerPsi(file, SYMBOL_COUNTS_KEY) {
            PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java)
                .filterNot(PhelTypeTags::isTypeTag)
                .groupingBy { it.text }
                .eachCount()
        }
}
