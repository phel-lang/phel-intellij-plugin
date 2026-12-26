package org.phellang.refactoring

import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.DumbService
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.ThrowableComputable
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.refactoring.RefactoringHelper
import com.intellij.usageView.UsageInfo
import com.intellij.util.ThrowableRunnable
import org.phellang.indexing.PhpUsages
import org.phellang.language.psi.references.PhpIndexBridge
import org.phellang.refactoring.move.OutdatedClassName
import org.phellang.refactoring.move.PhpClassUses

/**
 * Changes the full names in Phel code when PHP classes get another namespace. The PHP plugin does so in PHP code only,
 * but all its ways to do it, a move of classes or of a namespace and a rename of a namespace, ask the helpers.
 */
internal class PhelPhpClassMoveHelper : RefactoringHelper<List<PhpClassUses>> {

    override fun prepareOperation(usages: Array<UsageInfo>, elements: List<PsiElement>): List<PhpClassUses> {
        val places = usages.mapNotNull { it.element }
        val project = (elements + places).firstOrNull()?.project ?: return emptyList()
        if (DumbService.isDumb(project)) return emptyList()

        return (findMovingClasses(project, places) + findClassesOfRenamed(project, elements))
            .distinct()
            .map(::PhpClassUses)
            .filterNot { it.isEmpty() }
    }

    /** The [places] of a move are the uses of the classes and also what it changes to give them another namespace. */
    private fun findMovingClasses(project: Project, places: List<PsiElement>): List<PsiElement> {
        val files = places.filter(PhpIndexBridge::decidesOnClassName).mapTo(HashSet()) { it.containingFile }
        if (files.isEmpty()) return emptyList()

        return PhpUsages.findClassesIn(project, "").filter { it.containingFile in files }
    }

    /** A rename of a namespace does not tell which files it changes. */
    private fun findClassesOfRenamed(project: Project, elements: List<PsiElement>): List<PsiElement> =
        elements.filter(PhpIndexBridge::isNamespace)
            .mapNotNull(PhpIndexBridge::fqnOf)
            .flatMap { PhpUsages.findClassesIn(project, it) }

    override fun performOperation(project: Project, operationData: List<PhpClassUses>) {
        if (operationData.isEmpty()) return

        PsiDocumentManager.getInstance(project).commitAllDocuments()
        val outdated = findOutdated(project, operationData)
        if (outdated.isEmpty()) return

        WriteCommandAction.writeCommandAction(project, outdated.map { it.file }.distinct())
            .run(ThrowableRunnable<RuntimeException> { outdated.forEach(OutdatedClassName::update) })
    }

    private fun findOutdated(project: Project, uses: List<PhpClassUses>): List<OutdatedClassName> {
        val search = ThrowableComputable<List<OutdatedClassName>, RuntimeException> {
            uses.flatMap(PhpClassUses::findOutdated)
        }

        return ProgressManager.getInstance().runProcessWithProgressSynchronously(
            ThrowableComputable<List<OutdatedClassName>, RuntimeException> { ReadAction.compute(search) },
            "Updating Phel Code", /* canBeCanceled = */ false, project,
        )
    }
}
