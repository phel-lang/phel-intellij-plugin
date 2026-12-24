package org.phellang.language.psi

import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.DumbService
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectRootModificationTracker
import com.intellij.openapi.util.Key
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.PsiManager
import com.intellij.psi.search.FilenameIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import org.jetbrains.annotations.TestOnly
import org.phellang.language.infrastructure.PhelLanguage
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi
import java.util.Optional

/**
 * Which files make up each namespace, and which files require it.
 *
 * Cross-file resolution follows the Phel compiler, which only ever looks into a known namespace: the
 * current one, a `:refer`'d one, or the one a qualifier names (`SymbolResolver::resolveWithoutAlias`).
 * So it needs "the files of namespace N", never a sweep over every project file. One project-wide
 * snapshot answers that, built from each file's cached namespace and `(:require ...)` clauses.
 *
 * The snapshot is rebuilt only when a Phel file's PSI changes or a file is created, deleted, moved or
 * renamed. Editing any other kind of file leaves it alone. It holds [VirtualFile]s rather than PSI,
 * and every lookup maps back to live PSI.
 *
 * It does not use `PhelProjectSymbolIndex`: that index holds public top-level definitions only and
 * refreshes asynchronously; and `indexing` sits above `language`.
 */
internal object PhelNamespaceFiles {

    private val DECLARED_NAMESPACE_KEY: Key<CachedValue<Optional<String>>> = Key.create("phel.declaredNamespace")
    private val SNAPSHOT_KEY: Key<CachedValue<Snapshot>> = Key.create("phel.namespaceFiles")

    private const val NS = "ns"
    private const val IN_NS = "in-ns"

    /**
     * The namespace [file] belongs to, normalized to dots: the name in its first top-level `(ns X)` or
     * `(in-ns X)`, else null.
     *
     * `in-ns` is how one namespace spans several files (`phel.core` opens each bucket file under `core/` with
     * `(in-ns phel.core)`), so such a file joins the namespace it names.
     */
    fun declaredNamespace(file: PhelFile): String? =
        cachedPerPsi(file, DECLARED_NAMESPACE_KEY) { Optional.ofNullable(computeDeclaredNamespace(file)) }.orElse(null)

    /** Whether [namespace], in either spelling, is one the plugin lists for the standard library or has files. */
    fun namespaceExists(project: Project, namespace: String): Boolean =
        PhelProjectNamespaceFinder.isStandardLibrary(namespace) || filesOf(project, namespace).isNotEmpty()

    /** Whether a file of the project declares [namespace], in either spelling. */
    fun isDeclaredInProject(project: Project, namespace: String): Boolean =
        declaredNameOf(project, namespace) in snapshot(project).filesByNamespace

    /**
     * [namespace] as its files declare it. A project may have a `clojure.*` namespace of its own: the compiler
     * puts Phel's in the place of such a name only when there is one (`NsSymbol::remapClojureNamespace`).
     */
    private fun declaredNameOf(project: Project, namespace: String): String {
        val written = PhelNamespaceUtils.normalizeNamespace(namespace)
        val isOwn = !PhelProjectNamespaceFinder.isStandardLibrary(written) && written in snapshot(project).filesByNamespace

        return if (isOwn) written else PhelProjectNamespaceFinder.declaredNameOf(written)
    }

    /** The first project namespace whose short name is [shortNamespace], dot-separated, or null. */
    fun findByShortName(project: Project, shortNamespace: String): String? =
        snapshot(project).filesByNamespace.keys
            .firstOrNull { PhelProjectNamespaceFinder.extractShortNamespace(it) == shortNamespace }

    /**
     * The files of [namespace]: every project file that declares it, then, for a `phel.*` namespace, its
     * files under `vendor/`. Those are found by path, so a project that excludes `vendor/` still has them,
     * and so is a namespace the plugin does not list yet; a file both routes reach is listed once.
     */
    fun filesOf(project: Project, namespace: String): List<PhelFile> {
        val declaredName = declaredNameOf(project, namespace)
        val inProject = toPhelFiles(project, snapshot(project).filesByNamespace[declaredName].orEmpty())
        if (!PhelProjectNamespaceFinder.isPhelNamespace(declaredName)) return inProject

        // A stdlib folder holds sub-namespaces too (`schema/coercer.phel` is `phel.schema.coercer`), so a
        // vendor file counts only when it declares this namespace; `core/` buckets do, with `in-ns`.
        val inVendor = toPhelFiles(project, PhelVendorUtils.findStandardLibraryFiles(project, declaredName))
            .filter { declaredNamespace(it) == declaredName }

        return (inProject + inVendor).distinct()
    }

    /** The files whose namespace ends in [shortNamespace], for a qualifier the file never required. */
    fun filesWithShortNamespace(project: Project, shortNamespace: String): List<PhelFile> {
        val files = snapshot(project).filesByNamespace
            .filterKeys { PhelProjectNamespaceFinder.extractShortNamespace(it) == shortNamespace }
            .values
            .flatten()

        return toPhelFiles(project, files)
    }

    /** The files whose `(:require ...)` imports [namespace], with or without `:as` or `:refer`. */
    fun importersOf(project: Project, namespace: String): List<PhelFile> {
        val normalized = PhelNamespaceUtils.normalizeNamespace(namespace)
        return toPhelFiles(project, snapshot(project).importersByNamespace[normalized].orEmpty())
    }

    /** The current snapshot, so a test can tell whether an edit rebuilt it. */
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
     * What a value read from the snapshot, or from another Phel file, must be dropped on: any Phel PSI
     * change, a file created, deleted, moved or renamed, a root change, and entering or leaving dumb
     * mode (the file name index answers from the VFS during indexing, so a snapshot built then may be
     * partial).
     */
    fun dependencies(project: Project): Array<Any> = arrayOf(
        PsiModificationTracker.getInstance(project).forLanguage(PhelLanguage),
        VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS,
        ProjectRootModificationTracker.getInstance(project),
        DumbService.getInstance(project).modificationTracker,
    )

    private fun buildSnapshot(project: Project): Snapshot {
        val psiManager = PsiManager.getInstance(project)
        val filesByNamespace = LinkedHashMap<String, MutableList<VirtualFile>>()
        val importersByNamespace = LinkedHashMap<String, MutableList<VirtualFile>>()

        for (virtualFile in FilenameIndex.getAllFilesByExt(project, "phel", GlobalSearchScope.projectScope(project))) {
            ProgressManager.checkCanceled()
            val file = psiManager.findFile(virtualFile) as? PhelFile ?: continue

            declaredNamespace(file)?.let { filesByNamespace.getOrPut(it) { mutableListOf() } += virtualFile }

            // Its own requires: an `in-ns` file's environment is found through this very snapshot.
            PhelNamespaceUtils.extractOwnImports(file)
                .map { PhelNamespaceUtils.normalizeNamespace(it.fullNamespace) }
                .distinct()
                .forEach { importersByNamespace.getOrPut(it) { mutableListOf() } += virtualFile }
        }

        return Snapshot(filesByNamespace, importersByNamespace)
    }

    private fun toPhelFiles(project: Project, files: List<VirtualFile>): List<PhelFile> {
        val psiManager = PsiManager.getInstance(project)
        return files.mapNotNull { if (it.isValid) psiManager.findFile(it) as? PhelFile else null }
    }

    /**
     * The name in the first top-level `(ns X)` or `(in-ns X)`. Top-level and not `#_`-discarded, as the
     * compiler reads it: a `(ns ~n)` in a macro template or a discarded `#_(ns old)` is not this file's.
     */
    private fun computeDeclaredNamespace(file: PhelFile): String? {
        val declared = PhelPsiUtils.activeForms(file)
            .filterIsInstance<PhelList>()
            .firstNotNullOfOrNull(::namespaceDeclaredBy)
            ?: return null

        return PhelNamespaceUtils.normalizeNamespace(declared)
    }

    /**
     * `X` for `(ns X ...)`, `(in-ns X)` or `(in-ns "X")`, else null. A name that is a list, vector,
     * map or keyword is no name: `(ns (:require a.b))`, typed before the name, declares nothing.
     */
    private fun namespaceDeclaredBy(list: PhelList): String? {
        val forms = PhelPsiUtils.activeForms(list)
        val head = PhelPsiUtils.asSymbol(forms.firstOrNull())?.text
        if (head != NS && head != IN_NS) return null

        val nameForm = forms.getOrNull(1) ?: return null
        if (head == IN_NS) stringLiteralOf(nameForm)?.let { return it }
        if (nameForm is PhelList || nameForm is PhelVec || nameForm is PhelMap || nameForm is PhelKeyword) return null

        return PhelPsiUtils.asSymbol(nameForm)?.text
    }

    /** The contents of a double-quoted string literal, otherwise null. */
    private fun stringLiteralOf(form: PhelForm): String? {
        val text = (form as? PhelLiteral)?.text ?: return null
        if (text.length < 2 || !text.startsWith("\"") || !text.endsWith("\"")) return null

        return text.substring(1, text.length - 1)
    }
}
