package org.phellang.inspection.quickfixes

import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.openapi.project.Project
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.utils.PhelPsiUtils

/** Writes [className] for the class of a `(:use ...)`. */
class PhelChangePhpImportQuickFix(private val className: String) : LocalQuickFix {

    override fun getFamilyName(): String = "Change PHP import"

    override fun getName(): String = "Change to '$className'"

    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        PhelPsiUtils.changeToken(descriptor.psiElement as PhelSymbol, className)
    }
}
