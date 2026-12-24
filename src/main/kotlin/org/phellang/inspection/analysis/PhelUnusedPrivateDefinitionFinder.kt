package org.phellang.inspection.analysis

import com.intellij.openapi.util.Key
import com.intellij.psi.PsiFile
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.analysis.PhelDefinitionPrivacy
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi

/** Finds the private definitions that nothing mentions in their namespace, which alone can use them. */
internal object PhelUnusedPrivateDefinitionFinder {

    private val SYMBOL_COUNTS_KEY: Key<CachedValue<Map<String, Int>>> = Key.create("phel.unusedPrivate.symbolCounts")

    /** The names of the unused private definitions in [file]. */
    fun unusedPrivateDefinitionsIn(file: PhelFile): List<PhelSymbol> {
        val unusedHere = PhelFormWalker.topLevelCalls(file)
            .mapNotNull(::privateNameDefinedBy)
            .filterNot(::isMentionedInItsFile)
        if (unusedHere.isEmpty()) return emptyList()
        val otherFiles = otherFilesOfTheNamespace(file)

        return unusedHere.filter { name -> otherFiles.none { name.text in symbolCounts(it) } }
    }

    private fun privateNameDefinedBy(call: PhelList): PhelSymbol? {
        val forms = PhelPsiUtils.activeForms(call)
        if (forms.size < 2) return null

        val keyword = PhelPsiUtils.asSymbol(forms[0])?.text
        if (keyword == null || keyword !in PhelSpecialForms.DEFINITION_FORMS) return null
        if (!PhelDefinitionPrivacy.isPrivateKeyword(keyword) && !PhelDefinitionPrivacy.isPrivate(forms)) return null

        return PhelPsiUtils.asSymbol(forms[1])
    }

    /** A recursive call counts as a use, so a function that only calls itself is not reported. */
    private fun isMentionedInItsFile(name: PhelSymbol): Boolean {
        // The defining name is one of the counted symbols, unless it is itself a tag.
        val spellings = symbolCounts(name.containingFile)[name.text] ?: 0
        val ownName = if (PhelTypeTags.isTypeTag(name)) 0 else 1

        return spellings - ownName > 0
    }

    /** Each file of `phel.core` under `core/` opens with `(in-ns phel.core)`, for example. */
    private fun otherFilesOfTheNamespace(file: PhelFile): List<PhelFile> {
        val namespace = PhelNamespaceForm.declaredNamespace(file) ?: return emptyList()

        return PhelNamespaceFiles.filesOf(file.project, namespace).filter { it != file }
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
