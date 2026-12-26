package org.phellang.language.psi

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiManager
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.files.PhelProjectView
import org.phellang.language.psi.files.PhelTextCache

/**
 * The files of each namespace, and the files that require it.
 *
 * The compiler only looks into a namespace it knows: the current one, a `:refer`'d one, or the one a qualifier names
 * (`SymbolResolver::resolveWithoutAlias`). So a name is resolved in the files of one namespace, never in all files.
 *
 * The answers come from the [PhelNamespaceIndex], so no file is parsed to find the ones that matter.
 */
internal object PhelNamespaceFiles {

    private val VIEW = PhelProjectView(PhelNamespaceIndex.NAME, ::Snapshot)

    /** Of the files under `vendor/`, which are in no index when the project excludes them. */
    private val DECLARED_NAMESPACE = PhelTextCache("phel.vendor.declaredNamespace", PhelNamespaceForm::declaredNamespace)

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
        snapshot(project).namespacesByShortName[shortNamespace]?.first()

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
            .filter { DECLARED_NAMESPACE.of(it) == declaredName }

        return (inProject + inVendor).distinct()
    }

    /** [file] itself and the others of its namespace, which share its definitions and its `(:require ...)`. */
    fun filesSharingNamespaceOf(file: PhelFile): List<PhelFile> {
        val namespace = PhelNamespaceForm.declaredNamespace(file) ?: return listOf(file)

        return (listOf(file) + filesOf(file.project, namespace)).distinct()
    }

    /** The files of every namespace whose last part is [shortNamespace]. */
    fun filesWithShortNamespace(project: Project, shortNamespace: String): List<PhelFile> {
        val snapshot = snapshot(project)
        val namespaces = snapshot.namespacesByShortName[shortNamespace].orEmpty()

        return toPhelFiles(project, namespaces.flatMap(snapshot.filesByNamespace::getValue))
    }

    fun importersOf(project: Project, namespace: String): List<PhelFile> {
        val normalized = PhelNamespaceNames.normalizeNamespace(namespace)
        return toPhelFiles(project, snapshot(project).importersByNamespace[normalized].orEmpty())
    }

    private class Snapshot(headers: Map<VirtualFile, PhelNamespaceIndex.Header>) {
        val filesByNamespace: Map<String, List<VirtualFile>> =
            headers.entries.filter { it.value.namespace != null }.groupBy({ it.value.namespace!! }, { it.key })

        val namespacesByShortName: Map<String, List<String>> =
            filesByNamespace.keys.groupBy(PhelNamespaceNames::extractShortNamespace)

        val importersByNamespace: Map<String, List<VirtualFile>> = headers
            .flatMap { (file, header) -> header.required.map { it to file } }
            .groupBy({ it.first }, { it.second })
    }

    private fun snapshot(project: Project): Snapshot = VIEW.of(project)

    private fun toPhelFiles(project: Project, files: List<VirtualFile>): List<PhelFile> {
        val psiManager = PsiManager.getInstance(project)
        return files.mapNotNull { if (it.isValid) psiManager.findFile(it) as? PhelFile else null }
    }
}
