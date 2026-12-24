package org.phellang.language.psi.files

import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.DumbService
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectRootModificationTracker
import com.intellij.openapi.util.ModificationTracker
import com.intellij.openapi.util.text.StringUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.PsiManager
import com.intellij.psi.search.FileTypeIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.PsiSearchHelper
import com.intellij.psi.search.UsageSearchContext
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
 * Those of [files] whose text has the symbol name [name]. The word index of the IDE rules out most of the others, so
 * that their text is not even loaded. It does not know the files outside the project, such as those of an excluded
 * `vendor/`.
 */
internal fun filesSpelling(project: Project, files: Sequence<PhelFile>, name: String): Sequence<PhelFile> {
    val indexed = GlobalSearchScope.projectScope(project)
    val hasIndexedWords = hasIndexedWords(name)
    val withWords by lazy(LazyThreadSafetyMode.NONE) { filesWithWordsOf(name, project, indexed) }

    return files
        .filter { !hasIndexedWords || it.virtualFile !in indexed || it.virtualFile in withWords }
        // Without copying the text.
        .filter { StringUtil.contains(it.viewProvider.contents, name) }
}

/** Whether the index is sure to have the words of [name]: `+` has none, and one with an emoji is split differently. */
private fun hasIndexedWords(name: String): Boolean = name.any(Char::isLetterOrDigit) && name.all { it in '!'..'~' }

private fun filesWithWordsOf(name: String, project: Project, scope: GlobalSearchScope): Set<VirtualFile> {
    val files = HashSet<VirtualFile>()
    PsiSearchHelper.getInstance(project).processCandidateFilesForText(scope, UsageSearchContext.IN_CODE, true, name) {
        files += it
        true
    }

    return files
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
