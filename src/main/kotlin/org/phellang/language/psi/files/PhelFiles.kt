package org.phellang.language.psi.files

import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.DumbService
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectRootModificationTracker
import com.intellij.openapi.util.ModificationTracker
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.PsiManager
import com.intellij.psi.search.FileTypeIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.PsiModificationTracker
import org.phellang.language.infrastructure.PhelFileType
import org.phellang.language.infrastructure.PhelLanguage

/** The Phel files in [scope], each one read only when it is asked for. */
internal fun phelFiles(project: Project, scope: GlobalSearchScope): Sequence<PhelFile> {
    val psiManager = PsiManager.getInstance(project)

    return FileTypeIndex.getFiles(PhelFileType.INSTANCE, scope).asSequence()
        .onEach { ProgressManager.checkCanceled() }
        .mapNotNull { psiManager.findFile(it) as? PhelFile }
}

/**
 * The changes that a value read from the Phel files of [project] depends on. Those of a file that is no part of the
 * project, such as a copy that completion works on, are not among them.
 */
internal fun phelFileChanges(project: Project): List<ModificationTracker> = listOf(
    PsiModificationTracker.getInstance(project).forLanguage(PhelLanguage),
    VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS,
    ProjectRootModificationTracker.getInstance(project),
    // The indexes grow while the IDE reads the project.
    DumbService.getInstance(project).modificationTracker,
)
