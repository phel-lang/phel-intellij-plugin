package org.phellang.language.psi.analysis

import com.intellij.openapi.util.Key
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelKeyword
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol

/**
 * What stands in a form at the top of a file, in document order. The form keeps it until something in it changes, so
 * that after an edit only the edited form is read again, and not the whole file.
 */
internal class PhelTopLevelForm private constructor(private val form: PhelForm) {

    val symbols: List<PhelSymbol>
    val keywords: List<PhelKeyword>

    /** The lists that introduce a name, such as `(defn f [])` and `(ns app.main)`, quoted and discarded ones too. */
    val definitions: List<PhelList>

    /** The local that each symbol introduces or reads. */
    val locals: Map<PsiElement, PhelLocal> by lazy(LazyThreadSafetyMode.PUBLICATION) { PhelLocalsWalker.localsIn(form) }

    init {
        val elements = PsiTreeUtil.findChildrenOfAnyType(
            form, false, PhelSymbol::class.java, PhelKeyword::class.java, PhelList::class.java,
        )

        // `toList` leaves out the spare room of the lists, as they are kept.
        symbols = elements.filterIsInstance<PhelSymbol>().toList()
        keywords = elements.filterIsInstance<PhelKeyword>().toList()
        definitions = elements.filterIsInstance<PhelList>()
            .filter { PhelFormWalker.headText(it) in PhelSpecialForms.NAME_DECLARING }
            .toList()
    }

    fun mentions(name: String): Boolean = name in form.text

    /** The [locals] as they would be if the symbols in [newNames] had their new name. */
    fun localsWith(newNames: Map<PhelSymbol, String>): Map<PsiElement, PhelLocal> =
        PhelLocalsWalker.localsIn(form, newNames)

    companion object {
        private val KEY: Key<PhelTopLevelForm> = Key.create("phel.topLevelForm")

        fun allIn(file: PsiFile): List<PhelTopLevelForm> =
            PsiTreeUtil.getChildrenOfTypeAsList(file, PhelForm::class.java).map(::of)

        fun around(symbol: PhelSymbol): PhelTopLevelForm? =
            PsiTreeUtil.getTopmostParentOfType(symbol, PhelForm::class.java)?.let(::of)

        fun of(form: PhelForm): PhelTopLevelForm =
            form.getUserData(KEY) ?: PhelTopLevelForm(form).also { form.putUserData(KEY, it) }

        /** To be called whenever something in [form] has changed. */
        fun forget(form: PhelForm) = form.putUserData(KEY, null)
    }
}
