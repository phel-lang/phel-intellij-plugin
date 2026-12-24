package org.phellang.inspection

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.PsiFile
import org.phellang.inspection.analysis.PhelUnusedPrivateDefinitionFinder
import org.phellang.language.psi.PhelVisitor
import org.phellang.language.psi.files.PhelFile

/** Reports a private top-level definition that nothing in its namespace references. */
class PhelUnusedPrivateDefinitionInspection : LocalInspectionTool() {

    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        return object : PhelVisitor() {
            override fun visitFile(file: PsiFile) {
                for (name in PhelUnusedPrivateDefinitionFinder.unusedPrivateDefinitionsIn(file as? PhelFile ?: return)) {
                    // No quick fix: a macro may still build the name, which this inspection does not see.
                    holder.registerProblem(
                        name,
                        "Private definition '${name.text}' is never used.",
                        ProblemHighlightType.LIKE_UNUSED_SYMBOL,
                    )
                }
            }
        }
    }
}
