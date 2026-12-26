package org.phellang.refactoring

import com.intellij.codeInsight.TargetElementUtil
import com.intellij.ide.DataManager
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.actionSystem.PlatformCoreDataKeys
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import com.intellij.psi.PsiNameIdentifierOwner
import com.intellij.refactoring.rename.inplace.MemberInplaceRenameHandler
import com.intellij.refactoring.rename.inplace.MemberInplaceRenamer
import org.phellang.language.psi.PhelSymbol
import org.phellang.refactoring.rename.PhelInplaceRenamer

/** Renames in the editor. For what it leaves out, the platform opens its dialog. */
class PhelInplaceRenameHandler : MemberInplaceRenameHandler() {

    override fun isAvailable(element: PsiElement?, editor: Editor, file: PsiFile): Boolean =
        PhelInplaceRenamer.atCaret(editor) != null ||
                element is PhelSymbol &&
                editor.settings.isVariableInplaceRenameEnabled &&
                // The platform changes files of the project only. In a scratch file the typed name would be undone.
                listOf(element, file).all(PsiManager.getInstance(element.project)::isInProject) &&
                isNameAtCaret(element, editor, file)

    /** False on the `util` of `util/run`, where the name of the namespace is `app.util`. */
    private fun isNameAtCaret(symbol: PhelSymbol, editor: Editor, file: PsiFile): Boolean {
        val offset = TargetElementUtil.adjustOffset(file, editor.document, editor.caretModel.offset)
        val form = file.findElementAt(offset)?.parent ?: return false

        return form === symbol ||
                form.references.any { it.isReferenceTo(symbol) && symbol.name.orEmpty() in it.canonicalText }
    }

    /**
     * Opens the dialog when the user presses the key again. The platform would look for the typed name, which may lead
     * nowhere, or to another definition.
     */
    override fun invoke(project: Project, editor: Editor, file: PsiFile, dataContext: DataContext) {
        val running = PhelInplaceRenamer.atCaret(editor) ?: return super.invoke(project, editor, file, dataContext)
        val typedName = running.typedName
        running.stopIntroduce(editor)

        val renamed = running.substituted ?: return
        val context = SimpleDataContext.builder()
            .setParent(DataManager.getInstance().getDataContext(editor.contentComponent))
            .add(PlatformCoreDataKeys.PSI_ELEMENT_ARRAY, arrayOf(renamed))
            .build()
        performDialogRename(renamed, editor, context, typedName)
    }

    override fun createMemberRenamer(
        element: PsiElement,
        elementToRename: PsiNameIdentifierOwner,
        editor: Editor,
    ): MemberInplaceRenamer = PhelInplaceRenamer(elementToRename, element, editor)
}
