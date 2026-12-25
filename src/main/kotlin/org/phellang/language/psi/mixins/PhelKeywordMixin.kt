package org.phellang.language.psi.mixins

import com.intellij.lang.ASTNode
import com.intellij.psi.PsiReference
import org.phellang.language.psi.PhelKeyword
import org.phellang.language.psi.impl.PhelSFormImpl
import org.phellang.language.psi.references.PhelQualifierReference

abstract class PhelKeywordMixin(node: ASTNode) : PhelSFormImpl(node), PhelKeyword {

    override fun getReference(): PsiReference? = PhelQualifierReference.of(this)
}
