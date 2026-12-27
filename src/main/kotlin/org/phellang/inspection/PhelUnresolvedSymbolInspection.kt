package org.phellang.inspection

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.PsiElementVisitor
import org.phellang.inspection.analysis.PhelUnresolvedSymbolFinder
import org.phellang.inspection.quickfixes.PhelCreateFunctionQuickFix
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVisitor

/**
 * Reports a bare symbol that names nothing in scope, which the compiler rejects with `PHEL001 Cannot resolve symbol`.
 * The annotator reports qualified ones (`ns/name`).
 */
class PhelUnresolvedSymbolInspection : LocalInspectionTool() {

    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        return object : PhelVisitor() {
            override fun visitSymbol(o: PhelSymbol) {
                val name = PhelUnresolvedSymbolFinder.unresolvedName(o) ?: return

                // Only a called name is surely a function: any other could also want a `def`.
                val fixes = if (PhelUnresolvedSymbolFinder.isCalled(o)) {
                    arrayOf(PhelCreateFunctionQuickFix(name))
                } else {
                    emptyArray()
                }

                holder.registerProblem(o, "Cannot resolve symbol '$name'", ProblemHighlightType.GENERIC_ERROR_OR_WARNING, *fixes)
            }
        }
    }
}
