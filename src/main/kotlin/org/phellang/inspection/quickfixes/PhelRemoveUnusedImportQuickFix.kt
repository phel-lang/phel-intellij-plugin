package org.phellang.inspection.quickfixes

import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.openapi.project.Project
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelImportRemoval

class PhelRemoveUnusedImportQuickFix : LocalQuickFix {

    override fun getFamilyName(): String = "Remove unused import"

    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        val symbol = descriptor.psiElement as? PhelSymbol ?: return
        PhelImportRemoval.removeEnclosingImport(symbol)
    }
}
