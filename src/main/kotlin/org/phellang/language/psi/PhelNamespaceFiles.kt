package org.phellang.language.psi

import com.intellij.openapi.project.DumbService
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectRootModificationTracker
import com.intellij.openapi.util.Key
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.PsiManager
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import org.jetbrains.annotations.TestOnly
import org.phellang.language.infrastructure.PhelLanguage
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.files.phelFiles
import org.phellang.language.psi.utils.cachedPerPsi

/**
 * The files of each namespace, and the files that require it.
 *
 * The compiler only looks into a namespace it knows: the current one, a `:refer`'d one, or the one a qualifier names
 * (`SymbolResolver::resolveWithoutAlias`). So a name is resolved in the files of one namespace, never in all files.
 *
 * The answers come from one snapshot of the project, see [dependencies] for when it is rebuilt. It holds
 * [VirtualFile]s and no PSI.
 */
internal object PhelNamespaceFiles {

    private val OWN_IMPORTS_KEY: Key<CachedValue<List<PhelRequireClauseAnalyzer.RequireImport>>> =
        Key.create("phel.namespace.ownImports")
    private val SNAPSHOT_KEY: Key<CachedValue<Snapshot>> = Key.create("phel.namespaceFiles")

    /** Whether [namespace], in either spelling, is in the standard library or has files. */
    fun namespaceExists(project: Project, namespace: String): Boolean =
        PhelStandardLibraryNamespaces.isStandardLibrary(namespace) || filesOf(project, namespace).isNotEmpty()

    /** Whether a file of the project declares [namespace], in either spelling. */
    fun isDeclaredInProject(project: Project, namespace: String): Boolean =
        declaredNameOf(project, namespace) in snapshot(project).filesByNamespace

    /**
     * [namespace] as its files declare it. The compiler reads `clojure.x` as `phel.x` only when Phel has that namespace
     * (`NsSymbol::remapClojureNamespace`), so a project can have a `clojure.x` of its own.
     */
    private fun declaredNameOf(project: Project, namespace: String): String {
        val written = PhelNamespaceNames.normalizeNamespace(namespace)
        val isOwn = !PhelStandardLibraryNamespaces.isStandardLibrary(written) &&
            written in snapshot(project).filesByNamespace

        return if (isOwn) written else PhelStandardLibraryNamespaces.declaredNameOf(written)
    }

    /** The first project namespace whose last part is [shortNamespace], with dots, or null. */
    fun findByShortName(project: Project, shortNamespace: String): String? =
        snapshot(project).filesByNamespace.keys
            .firstOrNull { PhelNamespaceNames.extractShortNamespace(it) == shortNamespace }

    /**
     * The project files that declare [namespace], then, for a `phel.*` one, its files under `vendor/`.
     * Those are found by path, so a project that excludes `vendor/` still has them.
     */
    fun filesOf(project: Project, namespace: String): List<PhelFile> {
        val declaredName = declaredNameOf(project, namespace)
        val inProject = toPhelFiles(project, snapshot(project).filesByNamespace[declaredName].orEmpty())
        if (!PhelStandardLibraryNamespaces.isPhelNamespace(declaredName)) return inProject

        // The folder of `phel.schema` also holds `phel.schema.coercer`, so a file counts only when it declares this
        // namespace.
        val inVendor = toPhelFiles(project, PhelVendorUtils.findStandardLibraryFiles(project, declaredName))
            .filter { PhelNamespaceForm.declaredNamespace(it) == declaredName }

        return (inProject + inVendor).distinct()
    }

    /** The files of every namespace whose last part is [shortNamespace]. */
    fun filesWithShortNamespace(project: Project, shortNamespace: String): List<PhelFile> {
        val files = snapshot(project).filesByNamespace
            .filterKeys { PhelNamespaceNames.extractShortNamespace(it) == shortNamespace }
            .values
            .flatten()

        return toPhelFiles(project, files)
    }

    fun importersOf(project: Project, namespace: String): List<PhelFile> {
        val normalized = PhelNamespaceNames.normalizeNamespace(namespace)
        return toPhelFiles(project, snapshot(project).importersByNamespace[normalized].orEmpty())
    }

    /** A new instance after each rebuild. */
    @TestOnly
    fun snapshotForTest(project: Project): Any = snapshot(project)

    private class Snapshot(
        val filesByNamespace: Map<String, List<VirtualFile>>,
        val importersByNamespace: Map<String, List<VirtualFile>>,
    )

    private fun snapshot(project: Project): Snapshot =
        CachedValuesManager.getManager(project).getCachedValue(project, SNAPSHOT_KEY, {
            CachedValueProvider.Result.create(buildSnapshot(project), *dependencies(project))
        }, false)

    /**
     * What a value read from the snapshot, or from another Phel file, depends on.
     * Dumb mode is part of it, because the file name index can be incomplete while indexing runs.
     */
    fun dependencies(project: Project): Array<Any> = arrayOf(
        PsiModificationTracker.getInstance(project).forLanguage(PhelLanguage),
        VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS,
        ProjectRootModificationTracker.getInstance(project),
        DumbService.getInstance(project).modificationTracker,
    )

    private fun buildSnapshot(project: Project): Snapshot {
        val filesByNamespace = LinkedHashMap<String, MutableList<VirtualFile>>()
        val importersByNamespace = LinkedHashMap<String, MutableList<VirtualFile>>()

        for (file in phelFiles(project, GlobalSearchScope.projectScope(project))) {
            val virtualFile = file.viewProvider.virtualFile
            PhelNamespaceForm.declaredNamespace(file)?.let { filesByNamespace.getOrPut(it) { mutableListOf() } += virtualFile }

            // Its own requires: the environment of an `in-ns` file is found through this very snapshot.
            ownImports(file)
                .map { PhelNamespaceNames.normalizeNamespace(it.fullNamespace) }
                .distinct()
                .forEach { importersByNamespace.getOrPut(it) { mutableListOf() } += virtualFile }
        }

        return Snapshot(filesByNamespace, importersByNamespace)
    }

    private fun ownImports(file: PhelFile): List<PhelRequireClauseAnalyzer.RequireImport> =
        cachedPerPsi(file, OWN_IMPORTS_KEY) {
            PhelRequireClauseAnalyzer.imports(PhelNamespaceForm.findNamespaceDeclaration(file))
        }

    private fun toPhelFiles(project: Project, files: List<VirtualFile>): List<PhelFile> {
        val psiManager = PsiManager.getInstance(project)
        return files.mapNotNull { if (it.isValid) psiManager.findFile(it) as? PhelFile else null }
    }
}
