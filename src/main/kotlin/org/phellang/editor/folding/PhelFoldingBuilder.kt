package org.phellang.editor.folding

import com.intellij.lang.ASTNode
import com.intellij.lang.folding.FoldingBuilder
import com.intellij.lang.folding.FoldingDescriptor
import com.intellij.openapi.editor.Document
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.DumbAware
import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelMap
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelTypes
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.utils.PhelPsiUtils

/** Folds the lists that take several lines, and the vectors and maps that do so outside of a list. */
class PhelFoldingBuilder : FoldingBuilder, DumbAware {

    override fun buildFoldRegions(node: ASTNode, document: Document): Array<FoldingDescriptor> {
        val folds = mutableListOf<FoldingDescriptor>()
        addFolds(node.psi, document, isInList = false, folds)

        return folds.toTypedArray()
    }

    private fun addFolds(parent: PsiElement, document: Document, isInList: Boolean, folds: MutableList<FoldingDescriptor>) {
        ProgressManager.checkCanceled()

        for (element in parent.children) {
            val range = element.textRange
            // Nothing inside can take several lines either, which spares the walk most of the file.
            if (document.getLineNumber(range.startOffset) == document.getLineNumber(range.endOffset)) continue

            val placeholder = placeholderOf(element, isInList)
            if (placeholder != null && range.length >= MIN_LENGTH) {
                folds += FoldingDescriptor(element.node, range, null, placeholder)
            }
            addFolds(element, document, isInList || element is PhelList, folds)
        }
    }

    /** Null for what does not fold. */
    private fun placeholderOf(element: PsiElement, isInList: Boolean): String? = when {
        element is PhelList -> listPlaceholder(PhelPsiUtils.activeForms(element))
        isInList -> null
        element is PhelVec -> "[...]"
        element is PhelMap -> element.node.findChildByType(PhelTypes.NS_MAP_PREFIX)?.text.orEmpty() + "{...}"
        else -> null
    }

    /** `(defn total...`, `(let...`, `([x y]...` for one of several arities, or `(...)` when nothing tells more. */
    private fun listPlaceholder(forms: List<PhelForm>): String {
        val first = forms.firstOrNull()
        val head = (first as? PhelVec ?: PhelPsiUtils.asSymbol(first))?.text
        if (head == null || '\n' in head) return "(...)"
        val name = if (head in PhelSpecialForms.NAME_DECLARING) PhelPsiUtils.asSymbol(forms.getOrNull(1))?.text else null

        return if (name == null) "($head..." else "($head $name..."
    }

    /** Never asked: each fold has its own. */
    override fun getPlaceholderText(node: ASTNode): String? = null

    override fun isCollapsedByDefault(node: ASTNode): Boolean = false

    private companion object {
        const val MIN_LENGTH = 15
    }
}
