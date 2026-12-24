package org.phellang.annotator

import com.intellij.codeInsight.daemon.ChangeLocalityDetector
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.util.Key
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiManager
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.analysis.PhelFormOutline
import org.phellang.language.psi.files.PhelFile

/**
 * Tells the IDE to highlight only the top-level form that has changed, when no other form can see the change. Without an
 * answer it highlights all open files again.
 *
 * An inspection whose reports depend on the bodies of other forms has to work in `visitFile`, which runs every time.
 */
class PhelChangeLocalityDetector : ChangeLocalityDetector {

    override fun getChangeHighlightingDirtyScopeFor(changedElement: PsiElement): PsiElement? {
        if (!isTopLevelForm(changedElement)) return null
        val outline = changedElement.getUserData(HIGHLIGHTED_OUTLINE) ?: return null
        if (PhelFormOutline.of(changedElement as PhelForm) != outline) return null

        return changedElement.takeUnless { hasOpenSibling(it.containingFile as PhelFile) }
    }

    /** True when another file of the namespace is open. What [file] uses decides which names are unused there. */
    private fun hasOpenSibling(file: PhelFile): Boolean {
        val namespace = PhelNamespaceForm.declaredNamespace(file) ?: return false
        val psiManager = PsiManager.getInstance(file.project)

        return FileEditorManager.getInstance(file.project).openFiles
            .mapNotNull { psiManager.findFile(it) as? PhelFile }
            .any { it != file && PhelNamespaceForm.declaredNamespace(it) == namespace }
    }

    companion object {
        /**
         * The outline that the other forms were highlighted with. The one before the last change would not do: the IDE
         * does not ask about every change.
         */
        private val HIGHLIGHTED_OUTLINE: Key<List<String>> = Key.create("phel.highlightedOutline")

        /** To be called for every [element] that is highlighted. */
        fun noteHighlighting(element: PsiElement) {
            if (isTopLevelForm(element)) element.putUserData(HIGHLIGHTED_OUTLINE, PhelFormOutline.of(element as PhelForm))
        }

        private fun isTopLevelForm(element: PsiElement): Boolean = element is PhelForm && element.parent is PhelFile
    }
}
