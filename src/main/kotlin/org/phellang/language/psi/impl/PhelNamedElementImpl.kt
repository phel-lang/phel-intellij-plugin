package org.phellang.language.psi.impl

import com.intellij.lang.ASTNode
import com.intellij.navigation.ItemPresentation
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReference
import com.intellij.util.IncorrectOperationException
import org.jetbrains.annotations.NonNls
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.navigation.PhelItemPresentation
import org.phellang.language.psi.references.PhelQualifierReference
import org.phellang.language.psi.references.PhelReference
import org.phellang.language.psi.references.PhpClassReference
import org.phellang.language.psi.utils.PhelPsiUtils

/** Base class of the generated `PhelSymbolImpl`: the name of a symbol, its references, and how a rename changes it. */
abstract class PhelNamedElementImpl(node: ASTNode) : PhelSFormImpl(node), PhelSymbol {

    /** `ResolveCache` finds a result only with the instance that it was asked with, and does not keep that alive. */
    @Volatile
    private var keptReference: PhelReference? = null

    override fun getName(): String = PhelPsiUtils.getName(this)

    /** Changes no more than [getName] answers: the `id` of `{:keys [user/id]}`, and the `Person` of `(Person. 1)`. */
    @Throws(IncorrectOperationException::class)
    override fun setName(name: @NonNls String): PsiElement {
        val nameRange = TextRange.from(PhelPsiUtils.nameStart(this), getName().length)
        PhelPsiUtils.changeToken(this, nameRange.replace(text, name))

        return this
    }

    override fun getNameIdentifier(): PsiElement = this

    override fun getReference(): PsiReference = keptReference ?: PhelReference(this).also { keptReference = it }

    override fun getReferences(): Array<PsiReference> {
        val classes = PhpClassReference.allIn(this)
        // Every other reference would come before those of the classes, and lead nowhere.
        if (PhelTypeTags.isTypeTag(this)) return classes.toTypedArray()

        return (listOfNotNull(reference, PhelQualifierReference.of(this)) + classes).toTypedArray()
    }

    override fun subtreeChanged() {
        keptReference = null
        super.subtreeChanged()
    }

    override fun getTextOffset(): Int = PhelPsiUtils.getNameTextOffset(this)

    override fun getPresentation(): ItemPresentation = PhelItemPresentation(this)
}
