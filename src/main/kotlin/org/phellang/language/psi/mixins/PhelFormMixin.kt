package org.phellang.language.psi.mixins

import com.intellij.extapi.psi.ASTWrapperPsiElement
import com.intellij.lang.ASTNode
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.analysis.PhelTopLevelForm

abstract class PhelFormMixin(node: ASTNode) : ASTWrapperPsiElement(node), PhelForm {

    override fun subtreeChanged() {
        PhelTopLevelForm.forget(this)
        super.subtreeChanged()
    }

    override fun toString(): String {
        return text
    }
}
