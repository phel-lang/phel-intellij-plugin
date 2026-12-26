package org.phellang.inspection

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.PsiFile
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.PsiSearchScopeUtil
import org.phellang.inspection.analysis.PhelUnknownPhpImportFinder
import org.phellang.inspection.quickfixes.PhelChangePhpImportQuickFix
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelVisitor
import org.phellang.language.psi.files.PhelFile

/**
 * Reports a class in `(:use ...)` that PHP does not have, which stops Phel with `PHEL001 Cannot import unknown PHP
 * symbol`. The annotator reports the namespaces in `(:require ...)`.
 */
class PhelUnknownPhpImportInspection : LocalInspectionTool() {

    /** For a file from elsewhere it is not known which classes it has. */
    override fun isAvailableForFile(file: PsiFile): Boolean =
        PsiSearchScopeUtil.isInScope(GlobalSearchScope.projectScope(file.project), file)

    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        return object : PhelVisitor() {
            override fun visitList(list: PhelList) {
                if (list !== PhelNamespaceForm.findNamespaceDeclaration(list.containingFile as PhelFile)) return

                for (symbol in PhelUnknownPhpImportFinder.unknownClassesIn(list)) {
                    val meant = PhelUnknownPhpImportFinder.suggestionFor(symbol)
                    holder.registerProblem(
                        symbol,
                        "PHP class '${symbol.text}' does not exist" + if (meant == null) "" else ". Did you mean '$meant'?",
                        ProblemHighlightType.WARNING,
                        *listOfNotNull(meant?.let(::PhelChangePhpImportQuickFix)).toTypedArray(),
                    )
                }
            }
        }
    }
}
