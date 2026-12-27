package org.phellang.actions

import com.intellij.ide.actions.CreateFileAction
import com.intellij.ide.actions.CreateFileFromTemplateAction
import com.intellij.ide.actions.CreateFileFromTemplateDialog
import com.intellij.ide.fileTemplates.FileTemplate
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDirectory
import com.intellij.psi.PsiFile
import org.phellang.actions.namespace.PhelNamespaceGenerator
import org.phellang.language.infrastructure.PhelIcons

class CreatePhelFileAction : CreateFileFromTemplateAction("Phel File", "Create new Phel file", PhelIcons.FILE),
    DumbAware {

    private val namespaceGenerator = PhelNamespaceGenerator()

    override fun getActionName(directory: PsiDirectory?, newName: String, templateName: String?): String =
        "Create Phel File $newName"

    override fun buildDialog(project: Project, directory: PsiDirectory, builder: CreateFileFromTemplateDialog.Builder) {
        builder.setTitle("New Phel File").addKind("Phel file", PhelIcons.FILE, "Phel File.phel")
    }

    override fun createFileFromTemplate(name: String, template: FileTemplate, dir: PsiDirectory): PsiFile? {
        // The name `admin/user` makes the folder `admin`, which is part of the namespace too.
        val target = CreateFileAction.MkDirs(name, dir)
        val namespace = namespaceGenerator.generateNamespace(target.directory, target.newName)

        return createFileFromTemplate(
            target.newName, template, target.directory,
            /* defaultTemplateProperty = */ null, /* openFile = */ true, /* liveTemplateDefaultValues = */ emptyMap(),
            mapOf("NAMESPACE" to namespace),
        )
    }
}
