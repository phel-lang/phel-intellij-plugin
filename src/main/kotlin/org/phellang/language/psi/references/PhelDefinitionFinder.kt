package org.phellang.language.psi.references

import com.intellij.openapi.util.Key
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelReadForms
import org.phellang.language.psi.analysis.PhelTopLevelForm
import org.phellang.language.psi.analysis.PhelTypeFunctions
import org.phellang.language.psi.files.PhelTextCache
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi

internal object PhelDefinitionFinder {

    private val DEFINITIONS_BY_NAME_KEY: Key<CachedValue<Map<String, List<PsiElement>>>> =
        Key.create("phel.definitionsByName")

    private val DEFINED_NAMES = PhelTextCache("phel.definedNames") { file: PsiFile -> definitionsByName(file).keys.toSet() }

    private const val COMMENT = "comment"

    /** The definitions of [symbolName] anywhere in [file], in document order, those that are not [isLive] too. */
    fun collectDefinitionsIn(file: PsiFile, symbolName: String): List<PsiElement> {
        // So that no file is parsed again only to see that it does not define the name.
        if (symbolName !in DEFINED_NAMES.of(file)) return emptyList()

        return definitionsByName(file)[symbolName].orEmpty()
    }

    private fun definitionsByName(file: PsiFile): Map<String, List<PsiElement>> =
        cachedPerPsi(file, DEFINITIONS_BY_NAME_KEY) {
            PhelTopLevelForm.allIn(file)
                .flatMap(PhelTopLevelForm::definitions)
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
        if (defKeyword.text !in PhelSpecialForms.DEFINITION_FORMS) return null

        return PhelFormWalker.nameIntroducedBy(forms[1])
    }

    /**
     * Whether the compiler sees the definition that [name] is the name in. It does not see one after `#_`, in a
     * `(comment ...)`, in a quoted form or in the `:clj` branch of a `#?(...)`, and the `~name` of a template is not the
     * name itself.
     */
    fun isLive(name: PsiElement): Boolean {
        val list = definitionAround(name) ?: return false
        val nameForm = PsiTreeUtil.findFirstParent(name) { it.parent is PhelList } as? PhelForm ?: return false

        if (PhelPsiUtils.asSymbol(nameForm) !== name || nameForm.readerMacros.isNotEmpty()) return false
        if (!PhelReadForms.isRead(list) || PhelFormWalker.isInQuoteContext(list)) return false

        return PhelFormWalker.enclosingLists(list).none { PhelFormWalker.headText(it) == COMMENT }
    }

    /** The form that [name] is the name in, or for a method the type it belongs to. */
    fun definitionAround(name: PsiElement): PhelList? {
        val lists = PhelFormWalker.enclosingLists(name).take(2).toList()
        val list = lists.firstOrNull() ?: return null
        if (PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(list).getOrNull(1)) === name) return list

        return lists.getOrNull(1)?.takeIf { type -> PhelTypeFunctions.definedBy(type).any { it.declaration === name } }
    }
}
