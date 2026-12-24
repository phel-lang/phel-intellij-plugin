package org.phellang.editor.smartenter

import com.intellij.codeInsight.editorActions.smartEnter.SmartEnterProcessor
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import com.intellij.psi.TokenType
import org.phellang.editor.matching.PhelEditorTokens
import org.phellang.language.psi.files.PhelFile

/**
 * Complete Current Statement: closes every bracket that is open at the end of the current line, those from earlier
 * lines included. `(defn f [x` becomes `(defn f [x])`.
 */
class PhelSmartEnterProcessor : SmartEnterProcessor() {

    override fun process(project: Project, editor: Editor, psiFile: PsiFile): Boolean {
        if (psiFile !is PhelFile) return false

        val insertAt = endOfCode(editor) ?: return false
        val closers = PhelEditorTokens.missingClosersAt(editor, insertAt)
        if (closers.isEmpty()) return false

        editor.document.insertString(insertAt, closers)
        editor.caretModel.moveToOffset(insertAt + closers.length)

        return true
    }

    /** Where the code of the caret's line ends: before a trailing comment. Null when the line ends inside a string. */
    private fun endOfCode(editor: Editor): Int? {
        val line = editor.document.getLineNumber(editor.caretModel.offset)
        val lineStart = editor.document.getLineStartOffset(line)
        val lineEnd = editor.document.getLineEndOffset(line)
        val token = PhelEditorTokens.lastCodeTokenBefore(editor, lineEnd)

        return when {
            token == null || token.end <= lineStart -> lineStart
            token.end > lineEnd || token.tokenType == TokenType.BAD_CHARACTER -> null
            else -> token.end
        }
    }
}
