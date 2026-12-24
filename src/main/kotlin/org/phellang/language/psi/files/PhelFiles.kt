package org.phellang.language.psi.files

import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiManager
import com.intellij.psi.search.FilenameIndex
import com.intellij.psi.search.GlobalSearchScope

/** The Phel files in [scope], each one read only when it is asked for. */
internal fun phelFiles(project: Project, scope: GlobalSearchScope): Sequence<PhelFile> {
    val psiManager = PsiManager.getInstance(project)

    return FilenameIndex.getAllFilesByExt(project, "phel", scope).asSequence()
        .onEach { ProgressManager.checkCanceled() }
        .filter { it.isValid }
        .mapNotNull { psiManager.findFile(it) as? PhelFile }
}
