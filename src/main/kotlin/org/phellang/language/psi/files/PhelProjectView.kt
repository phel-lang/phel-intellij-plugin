package org.phellang.language.psi.files

import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectRootModificationTracker
import com.intellij.openapi.util.Key
import com.intellij.openapi.util.ModificationTracker
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.search.FileTypeIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.CachedValueProvider.Result
import com.intellij.psi.util.CachedValuesManager
import com.intellij.util.indexing.FileBasedIndex
import com.intellij.util.indexing.ID
import org.phellang.language.infrastructure.PhelFileType

/**
 * What a [PhelFileIndex] knows about the files of a project, put in the shape that [build] gives it. The files come
 * ordered by path. A view is built again only when the index has changed: typing in the body of a function keeps it.
 */
internal class PhelProjectView<V : Any, T : Any>(
    private val index: ID<Int, V>,
    private val build: (Map<VirtualFile, V>) -> T,
) {

    private val current: Key<CachedValue<T>> = Key.create("${index.name}.current")
    private val built: Key<CachedValue<T>> = Key.create("${index.name}.built")

    /** Throws `IndexNotReadyException` while the IDE indexes, as every question to an index does. */
    fun of(project: Project): T {
        val caches = CachedValuesManager.getManager(project)

        // Every name in a file asks, and asking the index whether it has changed takes longer than comparing counters.
        return caches.getCachedValue(project, current, {
            val view = caches.getCachedValue(project, built, {
                Result.create(build(valuesIn(project)), changesIn(project))
            }, false)

            Result.create(view, phelFileChanges(project))
        }, false)
    }

    private fun valuesIn(project: Project): Map<VirtualFile, V> {
        val files = FileTypeIndex.getFiles(PhelFileType.INSTANCE, GlobalSearchScope.projectScope(project))
        val values = LinkedHashMap<VirtualFile, V>()

        for ((_, file) in files.map { it.path to it }.sortedBy { it.first }) {
            FileBasedIndex.getInstance().getSingleEntryIndexData(index, file, project)?.let { values[file] = it }
        }

        return values
    }

    private fun changesIn(project: Project): List<ModificationTracker> = listOf(
        ModificationTracker { FileBasedIndex.getInstance().getIndexModificationStamp(index, project) },
        VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS,
        ProjectRootModificationTracker.getInstance(project),
    )
}
