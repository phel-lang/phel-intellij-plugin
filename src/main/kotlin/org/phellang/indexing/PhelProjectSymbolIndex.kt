package org.phellang.indexing

import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.PsiManager
import com.intellij.psi.search.GlobalSearchScope
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.files.phelFiles
import org.phellang.registry.PhelProjectSymbol
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.files.PhelFile
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

@Service(Service.Level.PROJECT)
class PhelProjectSymbolIndex(private val project: Project) : Disposable {
    /** Keyed by the full name, with dots: `app.util` and `lib.util` are two namespaces. */
    private val symbolsByNamespace = ConcurrentHashMap<String, List<PhelProjectSymbol>>()

    private val symbolsByName = ConcurrentHashMap<String, List<PhelProjectSymbol>>()

    /** Keyed by path. */
    private val symbolsByFile = ConcurrentHashMap<String, List<PhelProjectSymbol>>()

    /** True once a scan of the whole project has finished. */
    @Volatile
    private var indexBuilt = false

    /** Lets only one thread scan the project at a time. */
    private val buildInProgress = AtomicBoolean(false)

    init {
        // Saved files and changes from outside.
        val connection = project.messageBus.connect(this)
        connection.subscribe(VirtualFileManager.VFS_CHANGES, PhelFileChangeListener(project))

        // Live edits.
        PsiManager.getInstance(project).addPsiTreeChangeListener(PhelPsiChangeListener(project), this)
    }

    override fun dispose() = clear()

    /** Leaves [indexBuilt] alone: otherwise the next read would scan the project and fill the index again. */
    fun clear() {
        symbolsByNamespace.clear()
        symbolsByName.clear()
        symbolsByFile.clear()
    }

    fun findByName(name: String): List<PhelProjectSymbol> {
        ensureIndexBuilt()
        return symbolsByName[name] ?: emptyList()
    }

    /** The public definitions of [namespace], a full name in either separator (`app.web`, `app\web`). */
    fun symbolsInNamespace(namespace: String): List<PhelProjectSymbol> {
        ensureIndexBuilt()
        return symbolsByNamespace[namespaceKey(namespace)] ?: emptyList()
    }

    fun getAllSymbols(): List<PhelProjectSymbol> {
        ensureIndexBuilt()
        return symbolsByNamespace.values.flatten()
    }

    fun findInNamespace(namespace: String, name: String): PhelProjectSymbol? =
        symbolsInNamespace(namespace).find { it.name == name }

    /**
     * The definition `qualifier/name` reaches from [file]: in the namespace a require gives the qualifier, else in the
     * one it spells. Failing both, in a namespace with that short name, the file's own first, although the compiler
     * would not resolve such a qualifier.
     */
    fun findQualified(file: PhelFile, qualifier: String, name: String): PhelProjectSymbol? {
        PhelNamespaceUtils.importedNamespaceFor(file, qualifier)?.let { return findInNamespace(it, name) }
        findInNamespace(qualifier, name)?.let { return it }

        val ownNamespace = PhelNamespaceForm.fileNamespace(file)?.let(::namespaceKey)
        val byShortName = findByName(name).filter { it.shortNamespace == qualifier }

        return byShortName.find { namespaceKey(it.namespace) == ownNamespace } ?: byShortName.firstOrNull()
    }

    private fun namespaceKey(namespace: String): String = PhelNamespaceNames.normalizeNamespace(namespace)

    /** Held while the entries of a file are swapped or removed. */
    private val refreshLock = Any()

    /**
     * Replaces the entries of [psiFile] by what its PSI holds. The scan only reads PSI and needs no lock. The swap
     * does: two threads refreshing one file could both read the same old entries and both add theirs.
     */
    fun refreshFileFromPsi(psiFile: PhelFile) {
        val virtualFile = psiFile.virtualFile ?: return
        val filePath = virtualFile.path

        val newSymbols = PhelProjectSymbolScanner.scanFile(psiFile)

        synchronized(refreshLock) {
            val oldSymbols = symbolsByFile[filePath] ?: emptyList()
            for (symbol in oldSymbols) {
                removeFromMap(symbolsByNamespace, namespaceKey(symbol.namespace), filePath)
                removeFromMap(symbolsByName, symbol.name, filePath)
            }

            symbolsByFile[filePath] = newSymbols
            for (symbol in newSymbols) {
                addToMap(symbolsByNamespace, namespaceKey(symbol.namespace), symbol)
                addToMap(symbolsByName, symbol.name, symbol)
            }
        }
    }

    private fun addToMap(
        map: ConcurrentHashMap<String, List<PhelProjectSymbol>>,
        key: String,
        symbol: PhelProjectSymbol,
    ) {
        // Atomic, so that concurrent updates lose no entry.
        map.compute(key) { _, existing -> (existing ?: emptyList()) + symbol }
    }

    private fun removeFromMap(
        map: ConcurrentHashMap<String, List<PhelProjectSymbol>>,
        key: String,
        filePath: String,
    ) {
        // Null removes the key.
        map.computeIfPresent(key) { _, current ->
            current.filterNot { it.file.path == filePath }.ifEmpty { null }
        }
    }

    /**
     * Under [refreshLock]: a refresh of the same path could otherwise leave symbols in the maps by name and namespace
     * that no entry by file points to, and nothing would ever remove them.
     */
    fun removeFile(file: VirtualFile) {
        synchronized(refreshLock) {
            val oldSymbols = symbolsByFile.remove(file.path) ?: return
            for (symbol in oldSymbols) {
                removeFromMap(symbolsByNamespace, namespaceKey(symbol.namespace), file.path)
                removeFromMap(symbolsByName, symbol.name, file.path)
            }
        }
    }

    private fun ensureIndexBuilt() {
        if (indexBuilt) return

        // No monitor across the read action: it can deadlock with the EDT's write action. A caller that finds a scan
        // running gets what is indexed so far.
        if (!buildInProgress.compareAndSet(false, true)) return
        try {
            // Stays false after a cancelled scan or a disposed project, so that the next call scans again.
            if (buildIndex()) {
                indexBuilt = true
            }
        } finally {
            buildInProgress.set(false)
        }
    }

    /** False when the project is disposed. A cancelled scan throws. */
    private fun buildIndex(): Boolean {
        var completed = false
        ApplicationManager.getApplication().runReadAction {
            if (project.isDisposed) return@runReadAction
            indexFiles(phelFiles(project, GlobalSearchScope.projectScope(project)).asIterable())
            completed = true
        }
        return completed
    }

    /**
     * The caller must hold read access. Can be cancelled before each file, and started again: scanning a file twice
     * replaces its entries.
     */
    internal fun indexFiles(files: Iterable<PhelFile>) {
        for (file in files) {
            ProgressManager.checkCanceled()
            refreshFileFromPsi(file)
        }
    }

    companion object {
        fun getInstance(project: Project): PhelProjectSymbolIndex {
            return project.getService(PhelProjectSymbolIndex::class.java)
        }
    }
}
