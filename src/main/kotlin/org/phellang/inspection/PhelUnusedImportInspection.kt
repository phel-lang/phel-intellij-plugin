package org.phellang.inspection

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.PsiFile
import org.phellang.inspection.quickfixes.PhelRemoveUnusedImportQuickFix
import org.phellang.language.psi.PhelVisitor
import org.phellang.language.psi.analysis.PhelUnusedImportFinder
import org.phellang.language.psi.files.PhelFile

/** Reports a `(:require ...)` whose namespace is never used in the file. */
class PhelUnusedImportInspection : LocalInspectionTool() {

    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        return object : PhelVisitor() {
            override fun visitFile(file: PsiFile) {
                for (import in PhelUnusedImportFinder.unusedImportsIn(file as? PhelFile ?: return)) {
                    holder.registerProblem(
                        import,
                        "Unused import",
                        ProblemHighlightType.LIKE_UNUSED_SYMBOL,
                        PhelRemoveUnusedImportQuickFix(),
                    )
                }
            }
        }
    }
}
