package org.phellang.editor.format

import com.intellij.formatting.FormattingContext
import com.intellij.formatting.FormattingModel
import com.intellij.formatting.FormattingModelBuilder
import com.intellij.formatting.FormattingModelProvider
import com.intellij.formatting.Indent
import org.phellang.editor.format.blocks.PhelBlock
import org.phellang.editor.format.blocks.PhelFormattingRules

/** The built-in formatter, for a project without a `phel` binary. With one, [PhelExternalFormatter] is used. */
class PhelFormattingModelBuilder : FormattingModelBuilder {

    override fun createModel(formattingContext: FormattingContext): FormattingModel {
        val settings = formattingContext.codeStyleSettings
        val file = formattingContext.containingFile

        val root = PhelBlock(
            node = file.node,
            wrap = null,
            alignment = null,
            indent = Indent.getNoneIndent(),
            rules = PhelFormattingRules.from(settings),
        )

        return FormattingModelProvider.createFormattingModelForPsiFile(file, root, settings)
    }
}
