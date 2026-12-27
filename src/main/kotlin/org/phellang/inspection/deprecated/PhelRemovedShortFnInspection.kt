package org.phellang.inspection.deprecated

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelHashFn
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVisitor
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelPipeShortFn

/**
 * Flags the `|(...)` short function Phel 0.50 removed (phel-lang #2827). Phel now reads `|` as an ordinary symbol
 * and the list after it as a call. The fix writes `#` for `|`, and `%`, `%1` and `%&` for `$`, `$1` and `$&`.
 */
class PhelRemovedShortFnInspection : LocalInspectionTool() {

    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        return object : PhelVisitor() {
            override fun visitSymbol(symbol: PhelSymbol) {
                val body = PhelPipeShortFn.bodyOf(symbol) ?: return
                if (PhelFormWalker.isQuotedData(symbol)) return

                // No fix for a body with a `#(...)`: Phel rejects one in another.
                val fixes = if (PsiTreeUtil.findChildOfType(body, PhelHashFn::class.java) == null) {
                    arrayOf<LocalQuickFix>(ConvertToHashFnQuickFix())
                } else {
                    emptyArray()
                }

                holder.registerProblem(
                    symbol,
                    "'|(...)' short functions were removed in Phel 0.50; write #(...) with % placeholders",
                    ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
                    *fixes,
                )
            }
        }
    }

    private class ConvertToHashFnQuickFix : LocalQuickFix {

        override fun getFamilyName(): String = "Convert to #(...)"

        override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
            val marker = descriptor.psiElement as? PhelSymbol ?: return
            val body = PhelPipeShortFn.bodyOf(marker) ?: return
            val documentManager = PsiDocumentManager.getInstance(project)
            val document = marker.containingFile.fileDocument

            // Last offset first, so that a replacement does not move the ranges still to come.
            val edits = PhelPipeShortFn.placeholdersOf(body).map { it.textRange to "%" + it.text.drop(1) } +
                    (marker.textRange to "#")
            documentManager.doPostponedOperationsAndUnblockDocument(document)
            for ((range, replacement) in edits.sortedByDescending { it.first.startOffset }) {
                document.replaceString(range.startOffset, range.endOffset, replacement)
            }
            documentManager.commitDocument(document)
        }
    }
}
