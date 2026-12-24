package org.phellang.editor.indentation

import com.intellij.application.options.CodeStyle
import com.intellij.formatting.IndentInfo
import com.intellij.lang.Language
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.codeStyle.lineIndent.LineIndentProvider
import org.phellang.editor.matching.PhelEditorTokens
import org.phellang.language.infrastructure.PhelLanguage

/** Indents a line by one level for each bracket that is open before it, as `PhelBlock` does for Reformat Code. */
class PhelLineIndentProvider : LineIndentProvider {

    override fun isSuitableFor(language: Language?): Boolean = language == PhelLanguage

    override fun getLineIndent(project: Project, editor: Editor, language: Language?, offset: Int): String {
        val document = editor.document
        val lineStart = document.getLineStartOffset(document.getLineNumber(offset))
        val level = PhelEditorTokens.missingClosersAt(editor, lineStart).length
        val options = CodeStyle.getIndentOptions(project, document)

        return IndentInfo(0, level * options.INDENT_SIZE, 0).generateNewWhiteSpace(options)
    }
}
