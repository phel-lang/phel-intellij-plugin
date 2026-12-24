package org.phellang.editor.structure

import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.util.treeView.smartTree.SortableTreeElement
import com.intellij.ide.util.treeView.smartTree.TreeElement
import com.intellij.navigation.ItemPresentation
import com.intellij.psi.NavigatablePsiElement
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import javax.swing.Icon

class PhelStructureViewElement(private val element: NavigatablePsiElement) :
    StructureViewTreeElement, SortableTreeElement {

    override fun getValue(): NavigatablePsiElement = element

    override fun navigate(requestFocus: Boolean) = element.navigate(requestFocus)

    override fun canNavigate(): Boolean = element.canNavigate()

    override fun canNavigateToSource(): Boolean = element.canNavigateToSource()

    override fun getAlphaSortKey(): String = presentationText() ?: ""

    override fun getPresentation(): ItemPresentation = object : ItemPresentation {
        override fun getPresentableText(): String? = presentationText()
        override fun getIcon(unused: Boolean): Icon? = presentationIcon()
    }

    override fun getChildren(): Array<TreeElement> {
        val container = element as? PhelFile ?: return TreeElement.EMPTY_ARRAY
        return PhelPsiUtils.activeForms(container)
            .filterIsInstance<PhelList>()
            .filter { PhelStructuralFormRecognizer.iconOf(it) != null && !PhelFormWalker.isInQuoteContext(it) }
            // PhelList declares only PsiElement, but its implementation is navigable. A hard cast, so that a change
            // to that fails here instead of dropping nodes from the tree.
            .map { PhelStructureViewElement(it as NavigatablePsiElement) }
            .toTypedArray()
    }

    private fun presentationText(): String? = when (element) {
        is PhelFile -> element.name
        is PhelList -> PhelStructuralFormRecognizer.labelOf(element)
        else -> null
    }

    private fun presentationIcon(): Icon? = when (element) {
        is PhelFile -> element.fileType.icon
        is PhelList -> PhelStructuralFormRecognizer.iconOf(element)
        else -> null
    }
}
