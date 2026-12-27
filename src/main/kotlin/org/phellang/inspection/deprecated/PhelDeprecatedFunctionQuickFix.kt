package org.phellang.inspection.deprecated

import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.openapi.project.Project
import org.phellang.language.psi.PhelNamespaceImporter
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.PhelQualifiedNames

class PhelDeprecatedFunctionQuickFix(private val replacement: String) : LocalQuickFix {

    override fun getFamilyName(): String = "Replace with suggested alternative"

    override fun getName(): String = "Replace with '$replacement'"

    // Let an exception out: the platform then undoes the rename too, which does not compile without the require.
    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        val symbol = descriptor.psiElement as? PhelSymbol ?: return
        PhelPsiUtils.changeToken(symbol, replacement)

        val file = symbol.containingFile as? PhelFile
        val namespace = PhelQualifiedNames.qualifierOf(replacement)
        if (file != null && namespace != null) {
            PhelNamespaceImporter.ensureNamespaceImported(file, namespace)
        }
    }
}
