package org.phellang.inspection.analysis

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.utils.PhelPsiUtils

/** Collects the names a body reads. A type tag is no name: `^atom` never reads a binding called `atom`. */
internal object PhelSymbolTexts {

    fun of(forms: List<PhelForm>, except: List<PhelSymbol> = emptyList()): Set<String> {
        val result = HashSet<String>()
        for (form in forms) collectInto(form, except, result)

        return result
    }

    private fun collectInto(element: PhelForm, except: List<PhelSymbol>, into: MutableSet<String>) {
        if (element is PhelSymbol && element !in except) into.add(PhelPsiUtils.textWithoutDot(element))

        for (symbol in PsiTreeUtil.findChildrenOfType(element, PhelSymbol::class.java)) {
            if (symbol !in except && !PhelTypeTags.isTypeTag(symbol)) into.add(PhelPsiUtils.textWithoutDot(symbol))
        }
    }
}
