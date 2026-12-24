package org.phellang.editor.templates

import com.intellij.codeInsight.template.TemplateActionContext
import com.intellij.codeInsight.template.TemplateContextType
import org.phellang.language.psi.files.PhelFile

/** Offers the bundled live templates in Phel files only. */
class PhelTemplateContextType : TemplateContextType("Phel") {

    override fun isInContext(templateActionContext: TemplateActionContext): Boolean =
        templateActionContext.file is PhelFile
}
