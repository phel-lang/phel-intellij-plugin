package org.phellang.language.psi.mixins

import com.intellij.lang.ASTNode
import com.intellij.psi.PsiReference
import com.intellij.psi.impl.source.resolve.reference.ReferenceProvidersRegistry
import org.phellang.language.psi.PhelLiteral
import org.phellang.language.psi.impl.PhelSFormImpl

abstract class PhelLiteralMixin(node: ASTNode) : PhelSFormImpl(node), PhelLiteral {

    /**
     * Asks the registered reference contributors, such as `PhelFilePathReferenceContributor`.
     * The generated base class does not, so without this a string would have no reference to follow.
     */
    override fun getReferences(): Array<PsiReference> =
        ReferenceProvidersRegistry.getReferencesFromProviders(this)
}
