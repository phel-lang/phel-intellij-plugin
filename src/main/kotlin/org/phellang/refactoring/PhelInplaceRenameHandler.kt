package org.phellang.refactoring

import com.intellij.codeInsight.TargetElementUtil
import com.intellij.ide.DataManager
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.actionSystem.PlatformCoreDataKeys
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import com.intellij.psi.PsiNameIdentifierOwner
import com.intellij.psi.PsiNamedElement
import com.intellij.refactoring.rename.PsiElementRenameHandler
import com.intellij.refactoring.rename.inplace.MemberInplaceRenameHandler
import com.intellij.refactoring.rename.inplace.MemberInplaceRenamer
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.references.PhpClassReference
import org.phellang.language.psi.references.PhpIndexBridge
import org.phellang.refactoring.rename.PhelInplaceRenamer

/** Renames in the editor. For what it leaves out, the platform opens its dialog. */
class PhelInplaceRenameHandler : MemberInplaceRenameHandler() {

    /**
     * True for each use of a PHP class or method, as the rename in the editor of the PHP plugin fails in Phel code. It
     * takes the dot of `Foo/.area` for a part of the name.
     */
    override fun isAvailable(element: PsiElement?, editor: Editor, file: PsiFile): Boolean {
        if (PhelInplaceRenamer.atCaret(editor) != null) return true
        if (element == null || !editor.settings.isVariableInplaceRenameEnabled) return false
        if (element is PhelSymbol) return canRenameInEditor(element, editor, file)

        return file is PhelFile && formAtCaret(editor, file)?.references.orEmpty()
            .any { (it is PhpClassReference || PhpIndexBridge.isMethod(element)) && it.isReferenceTo(element) }
    }

    private fun canRenameInEditor(element: PsiElement, editor: Editor, file: PsiFile): Boolean =
        // The platform changes files of the project only. In a scratch file the typed name would be undone.
        listOf(element, file).all(PsiManager.getInstance(element.project)::isInProject) &&
                isNameAtCaret(element, editor, file)

    /** False on the `util` of `util/run`, where the name of the namespace is `app.util`. */
    private fun isNameAtCaret(element: PsiElement, editor: Editor, file: PsiFile): Boolean {
        val form = formAtCaret(editor, file) ?: return false
        val name = (element as? PsiNamedElement)?.name ?: return false

        return form === element || form.references.any {
            it.isReferenceTo(element) && it.absoluteRange.containsOffset(editor.caretModel.offset) &&
                    name in it.canonicalText && (it as? PhpClassReference)?.isAlias != true
        }
    }

    private fun formAtCaret(editor: Editor, file: PsiFile): PsiElement? =
        file.findElementAt(TargetElementUtil.adjustOffset(file, editor.document, editor.caretModel.offset))?.parent

    override fun invoke(project: Project, editor: Editor, file: PsiFile, dataContext: DataContext) {
        val running = PhelInplaceRenamer.atCaret(editor)
        val element = PsiElementRenameHandler.getElement(dataContext)

        when {
            running != null -> goOnInDialog(running, editor)
            element != null && !canRenameInEditor(element, editor, file) ->
                performDialogRename(element, editor, dataContext, null)

            else -> super.invoke(project, editor, file, dataContext)
        }
        // The element is a new one now. Full Line Code Completion asks for it next, without the lock to look for it.
        dataContext.getData(CommonDataKeys.PSI_ELEMENT)
    }

    /**
     * For a user who presses the key again. The platform would look for the typed name, which may lead nowhere, or to
     * another definition.
     */
    private fun goOnInDialog(running: PhelInplaceRenamer, editor: Editor) {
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
