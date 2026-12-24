package org.phellang.editor.typing

import com.intellij.codeInsight.CodeInsightSettings
import com.intellij.codeInsight.editorActions.TabOutScopesTracker
import com.intellij.codeInsight.editorActions.TypedHandlerDelegate
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.EditorModificationUtilEx
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import org.phellang.editor.matching.PhelEditorTokens
import org.phellang.language.psi.files.PhelFile

/**
 * Closes a typed bracket, and types a closing one that is missing. The platform does the same, but it only counts
 * brackets of one kind: in `#(map | xs)` it takes the last `)` for the one of a typed `(`.
 */
class PhelTypedHandler : TypedHandlerDelegate() {

    override fun beforeCharTyped(c: Char, project: Project, editor: Editor, file: PsiFile, fileType: FileType): Result {
        if (file !is PhelFile || !PhelEditorTokens.isCloserMissingAt(editor, editor.caretModel.offset, c)) return Result.CONTINUE

        // The platform would only move the caret over the bracket that is there.
        EditorModificationUtilEx.insertStringAtCaret(editor, c.toString(), true, true)
        return Result.STOP
    }

    /** Leaves it to [charTyped], or there could be two. */
    override fun beforeClosingParenInserted(c: Char, project: Project, editor: Editor, file: PsiFile): Result =
        if (file is PhelFile) Result.STOP else Result.CONTINUE

    override fun charTyped(c: Char, project: Project, editor: Editor, file: PsiFile): Result {
        if (file !is PhelFile) return Result.CONTINUE
        if (c in "([{" && CodeInsightSettings.getInstance().AUTOINSERT_PAIR_BRACKET) closeBracket(editor)

        // The platform would indent the line again, and undo an alignment made by hand.
        return if (c == '(' || c == '{') Result.STOP else Result.CONTINUE
    }

    private fun closeBracket(editor: Editor) {
        val offset = editor.caretModel.offset
        val closer = PhelEditorTokens.closerToAddAt(editor, offset) ?: return

        editor.document.insertString(offset, closer.toString())
        TabOutScopesTracker.getInstance().registerEmptyScope(editor, offset)
    }
}
