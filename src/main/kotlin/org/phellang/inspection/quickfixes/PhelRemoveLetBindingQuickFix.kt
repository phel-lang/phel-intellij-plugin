package org.phellang.inspection.quickfixes

import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.openapi.project.Project
import org.phellang.inspection.analysis.PhelRemovableBinding
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.utils.PhelFormRemoval

/** Deletes a binding and its value. Offered only where [PhelRemovableBinding] finds the two. */
class PhelRemoveLetBindingQuickFix : LocalQuickFix {
    override fun getFamilyName(): String = "Remove unused let binding"

    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        val (name, value) = (descriptor.psiElement as? PhelSymbol)?.let(PhelRemovableBinding::pairOf) ?: return

        PhelFormRemoval.remove(name, value)
    }
}
