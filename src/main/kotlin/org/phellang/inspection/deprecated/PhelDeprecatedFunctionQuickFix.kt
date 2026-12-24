package org.phellang.inspection.deprecated

import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.openapi.project.Project
import org.phellang.language.psi.PhelNamespaceImporter
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelPsiFactory
import org.phellang.language.psi.files.PhelFile

class PhelDeprecatedFunctionQuickFix(private val replacement: String) : LocalQuickFix {

    override fun getFamilyName(): String = "Replace with suggested alternative"

    override fun getName(): String = "Replace with '$replacement'"

    // Let an exception out: the platform then undoes the rename too, which does not compile without the require.
    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        val element = descriptor.psiElement

        // Read before replace() invalidates the element.
        val file = element.containingFile as? PhelFile

        val newElement = PhelPsiFactory.createSymbol(project, replacement)
        element.replace(newElement)

        val namespace = PhelNamespaceNames.extractNamespace(replacement)
        if (file != null && namespace != null) {
            PhelNamespaceImporter.ensureNamespaceImported(file, namespace)
        }
    }
}
