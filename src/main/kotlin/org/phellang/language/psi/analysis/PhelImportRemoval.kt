package org.phellang.language.psi.analysis

import com.intellij.psi.PsiComment
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelRequireClauseAnalyzer
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypes
import org.phellang.language.psi.utils.PhelFormRemoval

/**
 * Runs inside the write action that the platform opens for a quick fix. Opening one here would take away the preview.
 */
object PhelImportRemoval {

    /**
     * Removes the spec that requires [symbol], or the whole `(:require ...)` when it holds nothing else, not even a
     * comment or a `#_`-discarded form. Does nothing when [symbol] is not the namespace of a spec.
     */
    fun removeEnclosingImport(symbol: PhelSymbol) {
        val clause = PsiTreeUtil.getParentOfType(symbol, PhelList::class.java) ?: return
        val spec = PhelRequireClauseAnalyzer.specsIn(clause).firstOrNull { it.namespaceSymbol === symbol } ?: return

        val isOnlySpec = clause.forms.drop(1).all { it in spec.forms } &&
                PsiTreeUtil.findChildOfType(clause, PsiComment::class.java) == null
        val clauseForm = clause.parent.takeIf { it.node?.elementType == PhelTypes.FORM } ?: clause

        // A clause in a reader conditional is the value of its branch, which cannot go alone.
        if (isOnlySpec && clauseForm.parent is PhelList) {
            PhelFormRemoval.remove(clauseForm, clauseForm)
        } else {
            PhelFormRemoval.remove(spec.forms.first(), spec.forms.last())
        }
    }
}
