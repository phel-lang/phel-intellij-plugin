package org.phellang.language.psi.mixins

import com.intellij.lang.ASTNode
import com.intellij.psi.impl.source.tree.CompositeElement
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelMetadata
import org.phellang.language.psi.PhelPForm
import org.phellang.language.psi.PhelReaderMacro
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

    override fun getReaderMacros(): List<PhelReaderMacro> =
        if (startsWithPrefix()) super.getReaderMacros() else emptyList()

    override fun getMetas(): List<PhelMetadata> =
        if (startsWithPrefix()) super.getMetas() else emptyList()

    /** Prefixes stand before the bracket, so a container without them shows it with its first child. */
    private fun startsWithPrefix(): Boolean = node.firstChildNode is CompositeElement
}
