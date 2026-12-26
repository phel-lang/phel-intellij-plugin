package org.phellang.refactoring

import com.intellij.openapi.util.Key
import com.intellij.psi.PsiElement
import com.intellij.refactoring.rename.RenamePsiElementProcessor
import com.intellij.usageView.UsageInfo
import com.intellij.util.containers.MultiMap
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelReadForms
import org.phellang.language.psi.references.PhelNamespaceResolver
import org.phellang.refactoring.rename.PhelNameConflictFinder
import org.phellang.refactoring.rename.PhelQualifierConflictFinder
import org.phellang.refactoring.rename.PhelRenameConflict

/** Lets the IDE ask before a rename that would break code, or change what it means. */
class PhelRenameProcessor : RenamePsiElementProcessor() {

    override fun canProcessElement(element: PsiElement): Boolean = element is PhelSymbol

    /**
     * Runs in the background, so the search is here. A conflict that is added to [result] would be reported after the
     * rename as a use that kept its name, so [findExistingNameConflicts] passes them on instead.
     */
    override fun findCollisions(
        element: PsiElement,
        newName: String,
        allRenames: Map<out PsiElement, String>,
        result: MutableList<UsageInfo>,
    ) {
        if (element !is PhelSymbol) return

        val uses = result.mapNotNull { it.element as? PhelSymbol }
        val conflicts = if (PhelNamespaceResolver.namesNamespace(element)) {
            PhelQualifierConflictFinder(element, newName).find(uses)
        } else {
            PhelNameConflictFinder(element, newName).find(uses)
        }
        element.putUserData(CONFLICTS, conflicts.filter { isCompiled(it.place) })
    }

    override fun findExistingNameConflicts(element: PsiElement, newName: String, conflicts: MultiMap<PsiElement, String>) {
        val found = element.getUserData(CONFLICTS).orEmpty()
        element.putUserData(CONFLICTS, null)

        for (conflict in found) conflicts.putValue(conflict.place, conflict.reason)
    }

    private fun isCompiled(place: PsiElement): Boolean = PhelReadForms.isRead(place) && !PhelFormWalker.isInComment(place)

    private companion object {
        val CONFLICTS: Key<List<PhelRenameConflict>> = Key.create("phel.renameConflicts")
    }
}
