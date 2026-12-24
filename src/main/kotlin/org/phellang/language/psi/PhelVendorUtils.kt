package org.phellang.language.psi

import com.intellij.openapi.project.DumbService
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectRootModificationTracker
import com.intellij.openapi.util.Key
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.search.FilenameIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager

object PhelVendorUtils {

    private const val PHEL_VENDOR_PATH = "phel-lang/phel-lang/src/phel"

    private val PHEL_LIBRARY_FOLDER_KEY: Key<CachedValue<VirtualFile?>> = Key.create("phel.vendor.libraryFolder")

    fun findVendorFolder(project: Project): VirtualFile? {
        val composerFiles =
            FilenameIndex.getVirtualFilesByName("composer.json", GlobalSearchScope.projectScope(project))

        for (composerFile in composerFiles) {
            val projectRoot = composerFile.parent ?: continue
            val vendorFolder = projectRoot.findChild("vendor")
            if (vendorFolder != null && vendorFolder.isDirectory) {
                return vendorFolder
            }
        }

        val basePath = project.basePath ?: return null
        val projectRoot = LocalFileSystem.getInstance().findFileByPath(basePath)
        return projectRoot?.findChild("vendor")
    }

    /**
     * The standard library's folder under the project's `vendor/`, or null.
     *
     * Cached, because resolving any standard library name asks for it. Only a file that is created, deleted, moved or
     * renamed, or a change of the project's roots, can change the answer.
     */
    fun findPhelLibraryFolder(project: Project): VirtualFile? =
        CachedValuesManager.getManager(project).getCachedValue(project, PHEL_LIBRARY_FOLDER_KEY, {
            CachedValueProvider.Result.create(
                computePhelLibraryFolder(project),
                VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS,
                ProjectRootModificationTracker.getInstance(project),
                // Its `composer.json` lookup can run during indexing; leaving dumb mode recomputes it.
                DumbService.getInstance(project).modificationTracker,
            )
        }, false)?.takeIf { it.isValid }

    private fun computePhelLibraryFolder(project: Project): VirtualFile? {
        val vendorFolder = findVendorFolder(project) ?: return null
        val phelFolder = vendorFolder.findFileByRelativePath(PHEL_VENDOR_PATH)
        return if (phelFolder != null && phelFolder.isDirectory) phelFolder else null
    }

    /**
     * The files under `vendor/` that can hold [namespace]: for `phel.core`, `core.phel` and every file in `core/`.
     *
     * A folder can hold sub-namespaces as well, so the caller has to check what each file declares.
     */
    fun findStandardLibraryFiles(project: Project, namespace: String): List<VirtualFile> {
        val phelFolder = findPhelLibraryFolder(project) ?: return emptyList()
        val normalized = namespace.replace('\\', '.').removePrefix("phel.")

        val results = mutableListOf<VirtualFile>()

        if (normalized.contains('.')) {
            // phel.schema.coercer is in schema/coercer.phel.
            val relPath = normalized.replace('.', '/') + ".phel"
            phelFolder.findFileByRelativePath(relPath)?.let { results.add(it) }
            return results
        }

        phelFolder.findChild("$normalized.phel")?.let { results.add(it) }

        phelFolder.findChild(normalized)?.takeIf { it.isDirectory }?.children
            ?.filter { !it.isDirectory && it.name.endsWith(".phel") }
            ?.forEach { results.add(it) }

        return results
    }
}
