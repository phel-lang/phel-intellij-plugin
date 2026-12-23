package org.phellang.inspection.quickfixes

import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDocumentManager

/** Writes [type] where a tag says [unknown]: `^?long` becomes `^?int`. */
class PhelReplaceTypeTagQuickFix(private val unknown: String, private val type: String) : LocalQuickFix {

    override fun getFamilyName(): String = "Replace type tag"

    override fun getName(): String = "Replace with '$type'"

    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        val tag = descriptor.psiElement
        val replacement = tag.text.replace(Regex("(?<![\\w-])${Regex.escape(unknown)}(?![\\w-])"), type)
        val document = tag.containingFile.fileDocument
        val range = tag.textRange

        document.replaceString(range.startOffset, range.endOffset, replacement)
        PsiDocumentManager.getInstance(project).commitDocument(document)
    }
}
