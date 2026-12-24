package org.phellang.indexing

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import org.phellang.indexing.PhelDefinitionIndex.FileDefinitions
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceNames.normalizeNamespace
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.files.PhelProjectView

/** The public definitions of all files of a project. */
class PhelProjectSymbols private constructor(files: Map<VirtualFile, FileDefinitions>) {

    private val all: List<PhelProjectSymbol> = files.flatMap { (file, content) ->
        content.definitions.map { PhelProjectSymbol(it, content.namespace, file) }
    }

    private val byName: Map<String, List<PhelProjectSymbol>> = all.groupBy { it.name }

    /** Keyed by the full name, with dots: `app.util` and `lib.util` are two namespaces. */
    val byNamespace: Map<String, List<PhelProjectSymbol>> = all.groupBy { normalizeNamespace(it.namespace) }

    val names: Set<String> get() = byName.keys

    fun findByName(name: String): List<PhelProjectSymbol> = byName[name].orEmpty()

    /** [namespace] is a full name in either separator: `app.web` or `app\web`. */
    fun symbolsInNamespace(namespace: String): List<PhelProjectSymbol> =
        byNamespace[normalizeNamespace(namespace)].orEmpty()

    fun findInNamespace(namespace: String, name: String): PhelProjectSymbol? {
        val wanted = normalizeNamespace(namespace)

        // A second definition replaces the first, and `core.phel` loads `core/seq-fns.phel`, which comes behind it here.
        return findByName(name).findLast { normalizeNamespace(it.namespace) == wanted }
    }

    /**
     * The definition `qualifier/name` reaches from [file]: in the namespace a require gives the qualifier, else in the
     * one it spells. Failing both, in a namespace with that short name, the file's own first, although the compiler
     * would not resolve such a qualifier.
     */
    fun findQualified(file: PhelFile, qualifier: String, name: String): PhelProjectSymbol? {
        PhelNamespaceUtils.importedNamespaceFor(file, qualifier)?.let { return findInNamespace(it, name) }
        findInNamespace(qualifier, name)?.let { return it }

        val ownNamespace = PhelNamespaceForm.fileNamespace(file)?.let(::normalizeNamespace)
        val byShortName = findByName(name).filter { it.shortNamespace == qualifier }

        return byShortName.find { normalizeNamespace(it.namespace) == ownNamespace } ?: byShortName.firstOrNull()
    }

    companion object {
        private val VIEW = PhelProjectView(PhelDefinitionIndex.NAME, ::PhelProjectSymbols)

        fun of(project: Project): PhelProjectSymbols = VIEW.of(project)
    }
}
