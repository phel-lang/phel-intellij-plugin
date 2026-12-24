package org.phellang.editor.enter

import com.intellij.codeInsight.CodeInsightSettings
import com.intellij.codeInsight.editorActions.enter.EnterHandlerDelegate
import com.intellij.codeInsight.editorActions.enter.EnterHandlerDelegateAdapter
import com.intellij.codeInsight.highlighting.BraceMatchingUtil
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.actionSystem.EditorActionHandler
import com.intellij.openapi.util.Ref
import com.intellij.psi.PsiFile
import com.intellij.util.DocumentUtil
import org.phellang.editor.matching.PhelEditorTokens
import org.phellang.language.infrastructure.PhelFileType
import org.phellang.language.psi.files.PhelFile

/** Enter behind a `(` that nothing closes adds the `)`, on a line of its own. */
class PhelEnterHandlerDelegate : EnterHandlerDelegateAdapter() {

    override fun preprocessEnter(
        file: PsiFile,
        editor: Editor,
        caretOffset: Ref<Int>,
        caretAdvance: Ref<Int>,
        dataContext: DataContext,
        originalHandler: EditorActionHandler?
    ): EnterHandlerDelegate.Result {
        if (file is PhelFile && CodeInsightSettings.getInstance().INSERT_BRACE_ON_ENTER) {
            addMissingParenthesis(editor, caretOffset.get())
        }

        return EnterHandlerDelegate.Result.Continue
    }

    private fun addMissingParenthesis(editor: Editor, offset: Int) {
        if (!endsWithAnOpenParenthesis(editor, offset)) return

        editor.document.insertString(offset, "\n${DocumentUtil.getIndent(editor.document, offset)})")
    }

    private fun endsWithAnOpenParenthesis(editor: Editor, offset: Int): Boolean {
        val document = editor.document
        val line = document.getLineNumber(offset)
        if (document.charsSequence.subSequence(offset, document.getLineEndOffset(line)).isNotBlank()) return false

        val token = PhelEditorTokens.lastCodeTokenBefore(editor, offset) ?: return false
        return token.start >= document.getLineStartOffset(line) &&
                PhelEditorTokens.closerOf(token.tokenType) == ')' &&
                !BraceMatchingUtil.matchBrace(document.charsSequence, PhelFileType.INSTANCE, token, true)
    }
}
