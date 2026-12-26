package org.phellang.indexing

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import org.phellang.indexing.PhpUsageIndex.FileUsages
import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelInteropShorthands.PHP_QUALIFIER
import org.phellang.language.psi.PhelInteropShorthands.STATIC_FIELD_MARK
import org.phellang.language.psi.files.PhelProjectView
import org.phellang.language.psi.references.PhpClassResolver
import org.phellang.language.psi.references.PhpIndexBridge

/** The PHP code that the Phel files of a project use. */
class PhpUsages private constructor(files: Map<VirtualFile, FileUsages>) {

    /** `\App\User` for a class, a function or a constant, and `.getName` or `.-email` for a member of an object. */
    private val names = HashSet<String>()

    /** The classes that have their `create` used, by that name. It may stand in a parent of them. */
    private val classesByMember = HashMap<String, MutableSet<String>>()

    init {
        val importsByNamespace = files.values.filter { it.imports.isNotEmpty() }.associate { it.namespace to it.imports }

        for (file in files.values) {
            // Those of an `in-ns` file are in the `ns` form of another one.
            val imports = file.imports.ifEmpty { importsByNamespace[file.namespace].orEmpty() }
            names += file.imports.values
            file.usages.forEach { add(it, imports) }
        }
    }

    private fun add(usage: String, imports: Map<String, String>) {
        if (usage.startsWith('.')) {
            names += usage
            return
        }
        if (PhelInteropShorthands.isPhpQualified(usage)) {
            PhpClassResolver.phpFqnFromUseEntry(usage.removePrefix(PHP_QUALIFIER).replace('/', '.'))?.let(names::add)
            return
        }

        val classFqn = PhpClassResolver.classFqnIn(usage, imports) ?: return
        names += classFqn
        val member = usage.substringAfterLast('/', "")
        if (member.isNotEmpty()) classesByMember.getOrPut(member, ::HashSet) += classFqn
    }

    private fun include(declaration: PsiElement): Boolean {
        val fqn = PhpIndexBridge.fqnOf(declaration) ?: return false
        // Of a member it is `\App\User.create` or `\App\User.$count`.
        val member = fqn.substringAfter('.', "").ifEmpty { return fqn in names }
        if (!PhpIndexBridge.isPublic(declaration)) return false

        val field = member.removePrefix(STATIC_FIELD_MARK).takeIf { it != member }
        if ((if (field == null) ".$member" else ".-$field") in names) return true

        // Phel also writes `(set! User/count 1)` for `$count`, and `User/.getName` for a method.
        val users = classesByMember[member].orEmpty() + classesByMember[field ?: ".$member"].orEmpty()

        return fqn.substringBefore('.') in users ||
                users.any { declaration in PhpClassResolver.findMembers(declaration.project, it, member) }
    }

    companion object {
        private val VIEW = PhelProjectView(PhpUsageIndex.NAME, ::PhpUsages)

        /** Whether Phel code uses [declaration], a class, a function or a constant of PHP, or a member of a class. */
        fun isUsed(declaration: PsiElement): Boolean = VIEW.of(declaration.project).include(declaration)

        /** The PHP classes that Phel code uses of [namespace], such as `\App`, and of those in it. An empty one has all. */
        fun findClassesIn(project: Project, namespace: String): List<PsiElement> =
            VIEW.of(project).names.filter { it.startsWith("$namespace\\") }
                .flatMap { PhpIndexBridge.findClassesByFqn(project, it) }
    }
}
