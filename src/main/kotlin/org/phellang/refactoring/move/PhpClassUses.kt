package org.phellang.refactoring.move

import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.SmartPointerManager
import com.intellij.psi.SmartPsiElementPointer
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.searches.ReferencesSearch
import org.phellang.language.infrastructure.PhelFileType
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.references.PhpClassReference
import org.phellang.language.psi.references.PhpIndexBridge

/** The Phel code that writes the full name of [phpClass], found before a refactoring that may change this name. */
internal class PhpClassUses(phpClass: PsiElement) {
    private val project: Project = phpClass.project
    private val fqn: String = PhpIndexBridge.fqnOf(phpClass).orEmpty()
    private val declaration: SmartPsiElementPointer<PsiElement> = SmartPointerManager.createPointer(phpClass)
    private val namesakes: Set<String?> = findNamesakes().mapTo(HashSet(), PhpIndexBridge::fqnOf)
    private val symbols: List<SmartPsiElementPointer<PhelSymbol>> = findFullNames(phpClass)

    fun isEmpty(): Boolean = symbols.isEmpty()

    /** Empty when the class has kept its name. */
    fun findOutdated(): List<OutdatedClassName> {
        val movedClass = findMovedClass() ?: return emptyList()

        return symbols.mapNotNull { it.element }
            .flatMap(PhpClassReference::allIn)
            .filter { it.isFullName && it.fqn == fqn }
            .map { OutdatedClassName(it, movedClass) }
    }

    private fun findMovedClass(): PsiElement? {
        declaration.element?.takeIf { PhpIndexBridge.fqnOf(it) != fqn }?.let { return it }
        if (PhpIndexBridge.findClassesByFqn(project, fqn).isNotEmpty()) return null

        // To give a class a file of its own, PHP deletes it and writes a new one.
        return findNamesakes().singleOrNull { PhpIndexBridge.fqnOf(it) !in namesakes }
    }

    private fun findNamesakes(): List<PsiElement> =
        PhpIndexBridge.findClassesByName(project, fqn.substringAfterLast('\\'))

    private fun findFullNames(phpClass: PsiElement): List<SmartPsiElementPointer<PhelSymbol>> {
        val phelFiles = GlobalSearchScope.getScopeRestrictedByFileTypes(
            GlobalSearchScope.projectScope(project), PhelFileType.INSTANCE,
        )

        return ReferencesSearch.search(phpClass, phelFiles)
            .filterIsInstance<PhpClassReference>()
            .filter { it.isFullName }
            .map { it.element }
            .distinct()
            .map(SmartPointerManager::createPointer)
    }
}
