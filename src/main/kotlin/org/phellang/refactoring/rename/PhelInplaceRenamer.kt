package org.phellang.refactoring.rename

import com.intellij.codeInsight.template.impl.TemplateManagerImpl
import com.intellij.injected.editor.DocumentWindow
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiNamedElement
import com.intellij.psi.PsiReference
import com.intellij.refactoring.RefactoringActionHandler
import com.intellij.refactoring.rename.inplace.MemberInplaceRenamer
import com.intellij.refactoring.rename.inplace.VariableInplaceRenameHandler
import com.intellij.refactoring.rename.inplace.VariableInplaceRenamer
import org.phellang.language.psi.references.PhpClassReference

/**
 * Changes only the name in a symbol: the `id` of `{:keys [user/id]}` and the `Person` of `->Person`. The platform
 * takes the whole symbol, and at the end it puts the old name in the place of all that it took.
 */
internal class PhelInplaceRenamer(
    element: PsiNamedElement,
    substituted: PsiElement?,
    editor: Editor,
    initialName: String? = element.name,
    oldName: String? = element.name,
) : MemberInplaceRenamer(element, substituted, editor, initialName, oldName) {

    val typedName: String? get() = typedRange()?.let(myEditor.document::getText)

    /** Where the user types. The platform counts from the start of the file, also in a code block of a Markdown file. */
    private fun typedRange(): TextRange? {
        val range = TemplateManagerImpl.getTemplateState(myEditor)?.currentVariableRange ?: return null
        val block = myEditor.document as? DocumentWindow ?: return range

        return TextRange(block.hostToInjected(range.startOffset), block.hostToInjected(range.endOffset))
    }

    /** The alias of a `(:use App.Foo :as AppFoo)` stays, although it contains the name. */
    override fun acceptReference(reference: PsiReference): Boolean =
        (reference as? PhpClassReference)?.isAlias != true && super.acceptReference(reference)

    override fun getRangeToRename(element: PsiElement): TextRange =
        nameIn(element, TextRange(0, element.textLength))

    override fun getRangeToRename(reference: PsiReference): TextRange =
        nameIn(reference.element, reference.rangeInElement)

    private fun nameIn(element: PsiElement, range: TextRange): TextRange {
        val name = myOldName.orEmpty()
        val start = range.substring(element.text).lastIndexOf(name)

        return if (start < 0) range else TextRange.from(range.startOffset + start, name.length)
    }

    /** The caret may stand beside the name, as in `us|er/id`. The platform ends the rename when you type there. */
    override fun restoreCaretOffset(offset: Int): Int {
        val caret = super.restoreCaretOffset(offset)
        val name = typedRange() ?: return caret

        return caret.coerceIn(name.startOffset, name.endOffset)
    }

    /** Leaves out the options that the platform shows beside the name: they do something for a file only. */
    override fun afterTemplateStart() = Unit

    override fun startsOnTheSameElements(
        editor: Editor,
        handler: RefactoringActionHandler,
        element: Array<out PsiElement>,
    ): Boolean =
        handler is VariableInplaceRenameHandler && atCaret(editor) === this ||
                super.startsOnTheSameElements(editor, handler, element)

    override fun createInplaceRenamerToRestart(
        variable: PsiNamedElement,
        editor: Editor,
        initialName: String,
    ): VariableInplaceRenamer = PhelInplaceRenamer(variable, substituted, editor, initialName, myOldName)

    companion object {
        /**
         * The rename that runs in [editor], while the caret is in the name. The platform also keeps one that it turned
         * down, which has no mark.
         */
        fun atCaret(editor: Editor): PhelInplaceRenamer? = (getActiveInplaceRenamer(editor) as? PhelInplaceRenamer)
            ?.takeIf { it.myMarkAction != null && it.typedRange()?.containsOffset(editor.caretModel.offset) == true }
    }
}
