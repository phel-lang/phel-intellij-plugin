package org.phellang.inspection

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.analysis.PhelUnusedImportFinder
import org.phellang.inspection.quickfixes.PhelRemoveUnusedImportQuickFix
import org.phellang.language.psi.PhelRequireClauseAnalyzer
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVisitor
import org.phellang.language.psi.files.PhelFile

/** Reports a `(:require ...)` whose namespace is never used in the file. */
class PhelUnusedImportInspection : LocalInspectionTool() {

    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        return object : PhelVisitor() {
            override fun visitSymbol(o: PhelSymbol) {
                if (!isRequiredNamespace(o)) return
                if (!PhelUnusedImportFinder.isUnusedImport(o)) return

                holder.registerProblem(
                    o,
                    "Unused import",
                    ProblemHighlightType.LIKE_UNUSED_SYMBOL,
                    PhelRemoveUnusedImportQuickFix(),
                )
            }
        }
    }

    /**
     * Whether a `(:require ...)` form requires [symbol]. False for the name of the `ns` form itself, for a form after
     * `#_`, and for the alias in `:as my.walk`.
     */
    private fun isRequiredNamespace(symbol: PhelSymbol): Boolean {
        val file = symbol.containingFile as? PhelFile ?: return false
        val declaration = PhelNamespaceForm.findNamespaceDeclaration(file) ?: return false

        return PhelNamespaceForm.findRequireForms(declaration)
            .filter { PsiTreeUtil.isAncestor(it, symbol, false) }
            .any { form -> PhelRequireClauseAnalyzer.specsIn(form).any { it.namespaceSymbol === symbol } }
    }
}
