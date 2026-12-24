package org.phellang.language.psi.impl

import com.intellij.lang.ASTNode
import com.intellij.navigation.ItemPresentation
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiNameIdentifierOwner
import com.intellij.openapi.util.Key
import com.intellij.psi.PsiReference
import com.intellij.psi.util.CachedValue
import com.intellij.util.IncorrectOperationException
import org.jetbrains.annotations.NonNls
import org.phellang.language.psi.PhelPsiFactory
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.language.psi.navigation.PhelItemPresentation
import org.phellang.language.psi.references.PhelReference
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi

/** Base class of the generated `PhelSymbolImpl`: the name of a symbol, its reference, and how a rename changes it. */
abstract class PhelNamedElementImpl(node: ASTNode) : PhelSFormImpl(node), PsiNameIdentifierOwner {
    override fun getName(): String? =
        if (this is PhelSymbol) PhelPsiUtils.getName(this) else null

    @Throws(IncorrectOperationException::class)
    override fun setName(name: @NonNls String): PsiElement {
        if (this !is PhelSymbol) return this
        // `{:keys [user/id]}` binds `id`, and only that part of it is the name.
        val qualifier = PhelPsiUtils.getQualifier(this)?.takeIf { '/' !in name }
        val newSymbol = PhelPsiFactory.createSymbol(project, if (qualifier == null) name else "$qualifier/$name")
        return this.replace(newSymbol)
    }

    override fun getNameIdentifier(): PsiElement? = this

    /**
     * The same instance until the file changes: `ResolveCache` keys on the reference, so a new one each time would
     * never hit.
     */
    override fun getReference(): PsiReference? {
        if (this !is PhelSymbol) return null

        return cachedPerPsi(this, REFERENCE_KEY) {
            PhelReference(this, findUsages = PhelSymbolAnalyzer.isDefinition(this))
        }
    }

    override fun getTextOffset(): Int =
        if (this is PhelSymbol) PhelPsiUtils.getNameTextOffset(this) else super.getTextOffset()

    override fun getPresentation(): ItemPresentation? =
        if (this is PhelSymbol) PhelItemPresentation(this) else super.getPresentation()

    private companion object {
        val REFERENCE_KEY = Key.create<CachedValue<PhelReference>>("phel.symbol.reference")
    }
}
