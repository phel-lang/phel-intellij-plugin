package org.phellang.language.psi.analysis

import com.intellij.openapi.util.Key
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelSymbol

/**
 * Leads from a symbol to the local it means. [PhelLocalsWalker] finds those of a whole top-level form at once, and the
 * form keeps them until something in it changes.
 */
internal object PhelLocals {

    private val KEY: Key<Map<PsiElement, PhelLocal>> = Key.create("phel.locals")

    /** The local that [symbol] introduces or reads, or null when it means something else. */
    fun of(symbol: PhelSymbol): PhelLocal? =
        PsiTreeUtil.getTopmostParentOfType(symbol, PhelForm::class.java)?.let(::localsIn)?.get(symbol)

    private fun localsIn(form: PhelForm): Map<PsiElement, PhelLocal> =
        form.getUserData(KEY) ?: PhelLocalsWalker.localsIn(form).also { form.putUserData(KEY, it) }

    /** To be called whenever something in [form] has changed. */
    fun forget(form: PhelForm) = form.putUserData(KEY, null)
}
