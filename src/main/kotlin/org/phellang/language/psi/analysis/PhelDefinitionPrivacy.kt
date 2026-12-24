package org.phellang.language.psi.analysis

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelKeyword
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.PhelMetadata
import org.phellang.language.psi.utils.PhelFormReader
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Tells whether a definition is private, so that another namespace cannot reach it
 * (`SymbolResolver::isPrivateDefinitionAllowed`).
 *
 * There are three spellings: `defn-` and its family, `^:private` on the name, and `:private` or `{:private true}`
 * between the name and the value.
 */
internal object PhelDefinitionPrivacy {

    private val PRIVATE_KEYWORDS = setOf("defn-", "def-", "defmacro-")

    private const val PRIVATE_KEY = ":private"

    fun isPrivateKeyword(keyword: String): Boolean = keyword in PRIVATE_KEYWORDS

    /** [nameSymbol] is the defined name, so the nearest list around it is the defining form. */
    fun isPrivateDefinition(nameSymbol: PsiElement): Boolean {
        val list = PsiTreeUtil.getParentOfType(nameSymbol, PhelList::class.java) ?: return false
        val forms = PhelPsiUtils.activeForms(list)
        if (forms.size < 2) return false

        val keyword = PhelPsiUtils.asSymbol(forms[0])?.text ?: return false
        return isPrivateKeyword(keyword) || isPrivate(forms)
    }

    /** [forms] are the forms of the definition, at least two. A `:private` in the body does not count. */
    fun isPrivate(forms: List<PhelForm>): Boolean =
        hasPrivateNameFlag(forms[1]) || hasPrivateMetadataSlot(forms)

    /** `^:private` or `^{:private true}` on the name. */
    private fun hasPrivateNameFlag(nameForm: PhelForm): Boolean {
        val metadata = PsiTreeUtil.getChildrenOfType(nameForm, PhelMetadata::class.java) ?: return false

        return metadata.any { meta ->
            PsiTreeUtil.getChildOfType(meta, PhelKeyword::class.java)?.text == PRIVATE_KEY ||
                    PsiTreeUtil.getChildOfType(meta, PhelMap::class.java)?.let { declaresPrivate(it) } == true
        }
    }

    /**
     * The last form is the value and never metadata: `(def x {:private true})` is public, `(def x {:private true} 1)`
     * is private.
     */
    private fun hasPrivateMetadataSlot(forms: List<PhelForm>): Boolean {
        for (i in 2 until forms.size - 1) {
            when (val form = forms[i]) {
                is PhelKeyword -> if (form.text == PRIVATE_KEY) return true
                is PhelMap -> if (declaresPrivate(form)) return true
                // A docstring may precede the flag; anything else ends the metadata slot.
                else -> if (PhelFormReader.stringLiteralOf(form) == null) return false
            }
        }

        return false
    }

    /** `{:private false}` is public. */
    private fun declaresPrivate(map: PhelMap): Boolean =
        PhelFormReader.mapValueFor(map, PRIVATE_KEY)?.text == "true"
}
