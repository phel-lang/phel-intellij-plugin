package org.phellang.inspection

import com.intellij.codeInspection.reference.EntryPoint
import com.intellij.codeInspection.reference.RefElement
import com.intellij.psi.PsiElement
import org.jdom.Element
import org.phellang.indexing.PhpUsages

/** Keeps PhpStorm from marking PHP code as unused when Phel code uses it. */
class PhelPhpEntryPoint : EntryPoint() {

    override fun getDisplayName(): String = "PHP code used in Phel"

    override fun isEntryPoint(refElement: RefElement, psiElement: PsiElement): Boolean = isEntryPoint(psiElement)

    override fun isEntryPoint(psiElement: PsiElement): Boolean = PhpUsages.isUsed(psiElement)

    // The settings of the PHP inspection show no entry points, so there is nothing to turn off or to keep.
    override fun isSelected(): Boolean = true

    override fun setSelected(selected: Boolean) = Unit

    override fun readExternal(element: Element) = Unit

    override fun writeExternal(element: Element) = Unit
}
