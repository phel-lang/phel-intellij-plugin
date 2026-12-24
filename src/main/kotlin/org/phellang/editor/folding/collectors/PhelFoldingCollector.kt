package org.phellang.editor.folding.collectors

import com.intellij.lang.ASTNode
import com.intellij.lang.folding.FoldingDescriptor
import com.intellij.openapi.editor.Document
import com.intellij.psi.PsiElement
import org.phellang.editor.folding.validators.PhelFoldingValidator
import org.phellang.editor.folding.placeholders.PhelPlaceholderGenerator
import org.phellang.language.psi.*

class PhelFoldingCollector {
    fun collectFoldingDescriptors(node: ASTNode, document: Document): List<FoldingDescriptor> {
        val descriptors = mutableListOf<FoldingDescriptor>()
        collectFoldingDescriptorsRecursive(node, document, descriptors)
        return descriptors
    }

    private fun collectFoldingDescriptorsRecursive(
        node: ASTNode, document: Document, descriptors: MutableList<FoldingDescriptor>
    ) {
        val psi = node.psi

        when (psi) {
            // PhelFoldingConflictResolver drops the vectors and maps inside a list.
            is PhelList -> addFold(psi, document, descriptors) { PhelPlaceholderGenerator.generateListPlaceholder(psi) }
            is PhelVec -> addFold(psi, document, descriptors) { "[...]" }
            is PhelMap -> addFold(psi, document, descriptors) { node.findChildByType(PhelTypes.NS_MAP_PREFIX)?.text.orEmpty() + "{...}" }
        }

        for (child in node.getChildren(null)) {
            collectFoldingDescriptorsRecursive(child, document, descriptors)
        }
    }

    /** [placeholder] is a lambda, so that none is built for a range that cannot be folded. */
    private fun addFold(
        element: PsiElement, document: Document, descriptors: MutableList<FoldingDescriptor>, placeholder: () -> String
    ) {
        val range = element.textRange
        if (!PhelFoldingValidator.isValidFoldingRange(range, document)) return

        descriptors.add(FoldingDescriptor(element.node, range, null, placeholder()))
    }
}
