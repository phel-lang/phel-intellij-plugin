package org.phellang.editor.smartenter

import com.intellij.codeInsight.editorActions.smartEnter.SmartEnterProcessor
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiFile
import org.phellang.editor.indentation.PhelLineAnalyzer
import org.phellang.language.psi.files.PhelFile

/**
 * Complete Current Statement: closes every bracket that is open at the end of the current line, those from earlier
 * lines included. `(defn f [x` becomes `(defn f [x])`.
 */
class PhelSmartEnterProcessor : SmartEnterProcessor() {

    override fun process(project: Project, editor: Editor, psiFile: PsiFile): Boolean {
        if (psiFile !is PhelFile) return false

        val document = editor.document
        val analyzer = PhelLineAnalyzer(document)

        val line = document.getLineNumber(editor.caretModel.offset)
        val lineStart = document.getLineStartOffset(line)
        val lineEnd = document.getLineEndOffset(line)

        // Before a trailing comment: a bracket behind the `;` would be part of it.
        val insertAt = lineStart + analyzer.activeCodeLength(document.getText(TextRange(lineStart, lineEnd)))

        val open = analyzer.unclosedOpeners(document.getText(TextRange(0, insertAt)))
        if (open.isEmpty()) return false

        val closers = open.reversed().map(::closerFor).joinToString("")
        document.insertString(insertAt, closers)
        editor.caretModel.moveToOffset(insertAt + closers.length)

        return true
    }

    private fun closerFor(opener: Char): Char = when (opener) {
        '[' -> ']'
        '{' -> '}'
        else -> ')'
    }
}
