package org.phellang.editor.paredit.surround

import com.intellij.lang.surroundWith.Surrounder
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement

/** Wraps one or more selected forms in a bracket pair. */
class PhelBracketSurrounder(
    private val open: String,
    private val close: String,
    private val templateDescription: String,
) : Surrounder {

    override fun getTemplateDescription(): String = templateDescription

    override fun isApplicable(elements: Array<out PsiElement>): Boolean = elements.isNotEmpty()

    override fun surroundElements(
        project: Project,
        editor: Editor,
        elements: Array<out PsiElement>,
    ): TextRange? {
        if (elements.isEmpty()) return null

        val start = elements.first().textRange.startOffset
        val end = elements.last().textRange.endOffset

        // The end first: inserting at the start would move it.
        editor.document.insertString(end, close)
        editor.document.insertString(start, open)

        // The caret goes behind the opening bracket, where the head of the form is typed.
        return TextRange.from(start + open.length, 0)
    }
}
