package org.phellang.refactoring.safedelete

import com.intellij.psi.PsiElement
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.refactoring.safeDelete.NonCodeUsageSearchInfo
import com.intellij.refactoring.safeDelete.SafeDeleteProcessorDelegate
import com.intellij.refactoring.safeDelete.usageInfo.SafeDeleteReferenceSimpleDeleteUsageInfo
import com.intellij.usageView.UsageInfo
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Condition
import org.phellang.language.psi.PhelSymbol
import java.util.Collections
import java.util.IdentityHashMap

/** Safe Delete for a top-level definition. It removes the whole form `(defn greet [name] ...)`, not only `greet`. */
class PhelSafeDeleteProcessor : SafeDeleteProcessorDelegate {

    override fun handlesElement(element: PsiElement): Boolean = PhelSafeDeleteTarget.enclosingFormOf(element) != null

    /**
     * Reports what resolves to the definition, and same-named symbols that resolve to nothing ([PhelUnseenUseFinder]).
     * A use inside the form being deleted, such as a recursive call, does not block.
     */
    override fun findUsages(
        element: PsiElement,
        allElementsToDelete: Array<out PsiElement>,
        result: MutableList<in UsageInfo>,
    ): NonCodeUsageSearchInfo {
        // allElementsToDelete holds only the names here: getAdditionalElementsToDelete adds the forms later.
        val deletedForms = allElementsToDelete
            .filter { it.isValid }
            .map { PhelSafeDeleteTarget.enclosingFormOf(it) ?: it }

        // By ancestry: offsets alone would also match a use in another file.
        val insideDeleted = Condition<PsiElement> { candidate ->
            deletedForms.any { PsiTreeUtil.isAncestor(it, candidate, false) }
        }

        val reported = Collections.newSetFromMap(IdentityHashMap<PsiElement, Boolean>())
        ReferencesSearch.search(element).forEach { reference ->
            val usage = reference.element
            reported += usage
            result.add(SafeDeleteReferenceSimpleDeleteUsageInfo(usage, element, insideDeleted.value(usage)))
        }

        (element as? PhelSymbol)?.let { definition ->
            PhelUnseenUseFinder.find(definition, insideDeleted::value)
                .filter { reported.add(it) }
                .forEach { result.add(SafeDeleteReferenceSimpleDeleteUsageInfo(it, element, false)) }
        }

        return NonCodeUsageSearchInfo(insideDeleted, element)
    }

    override fun getElementsToSearch(
        element: PsiElement,
        allElementsToDelete: MutableCollection<out PsiElement>,
    ): MutableCollection<out PsiElement> = mutableListOf(element)

    /** The rest of the form. The platform deletes it, after the usage search and in its own write action. */
    override fun getAdditionalElementsToDelete(
        element: PsiElement,
        allElementsToDelete: MutableCollection<out PsiElement>,
        askUser: Boolean,
    ): MutableCollection<PsiElement>? {
        val form = PhelSafeDeleteTarget.enclosingFormOf(element) ?: return null

        return mutableListOf(form)
    }

    override fun preprocessUsages(project: Project, usages: Array<UsageInfo>): Array<UsageInfo> = usages

    override fun prepareForDeletion(element: PsiElement) = Unit

    override fun isToSearchInComments(element: PsiElement?): Boolean = false

    override fun setToSearchInComments(element: PsiElement?, enabled: Boolean) = Unit

    override fun isToSearchForTextOccurrences(element: PsiElement?): Boolean = false

    override fun setToSearchForTextOccurrences(element: PsiElement?, enabled: Boolean) = Unit
}
