package org.phellang.inspection

import com.intellij.codeInspection.InspectionSuppressor
import com.intellij.codeInspection.SuppressQuickFix
import com.intellij.psi.PsiElement
import org.phellang.language.psi.analysis.PhelReadForms

/**
 * Keeps the inspections of this plugin off what Phel skips: a form after `#_`, or a branch for another platform. Phel
 * rejects some mistakes there too, and [PhelReaderErrorInspection] knows which.
 */
class PhelUnreadCodeSuppressor : InspectionSuppressor {

    override fun isSuppressedFor(element: PsiElement, toolId: String): Boolean =
        toolId.startsWith("Phel") && toolId != "PhelReaderError" && !PhelReadForms.isRead(element)

    override fun getSuppressActions(element: PsiElement?, toolId: String): Array<SuppressQuickFix> = SuppressQuickFix.EMPTY_ARRAY
}
