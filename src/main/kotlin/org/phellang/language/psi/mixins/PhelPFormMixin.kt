package org.phellang.language.psi.mixins

import com.intellij.lang.ASTNode
import com.intellij.psi.PsiElement
import com.intellij.psi.impl.source.tree.CompositeElement
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelMetadata
import org.phellang.language.psi.PhelPForm
import org.phellang.language.psi.PhelReaderMacro
import org.phellang.language.psi.elements.PhelTokenSets
import org.phellang.language.psi.impl.PhelFormImpl
import org.phellang.language.psi.utils.readActiveForms

abstract class PhelPFormMixin(node: ASTNode) : PhelFormImpl(node), PhelPForm {

    @Volatile
    private var keptForms: List<PhelForm>? = null

    override val activeForms: List<PhelForm>
        get() = keptForms ?: readActiveForms(this).also { keptForms = it }

    override fun subtreeChanged() {
        keptForms = null
        super.subtreeChanged()
    }

    override fun getReaderMacros(): List<PhelReaderMacro> = prefixes()

    override fun getMetas(): List<PhelMetadata> = prefixes()

    /** They stand before the bracket, so the search ends there and does not walk what the container holds. */
    private inline fun <reified T : PsiElement> prefixes(): List<T> {
        if (node.firstChildNode !is CompositeElement) return emptyList()

        return generateSequence(firstChild) { it.nextSibling }
            .takeWhile { it.node.elementType !in PhelTokenSets.OPENING_BRACKETS }
            .filterIsInstance<T>()
            .toList()
    }
}
