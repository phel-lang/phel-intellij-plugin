package org.phellang.language.psi.references

import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.files.PhelFile

/** Turns a Phel symbol into the PHP class or member it names. [PhpIndexBridge] does the lookup. */
object PhpClassResolver {
    fun resolveAsPhpClass(symbol: PhelSymbol): List<PsiElement> {
        if (!PhpIndexBridge.isAvailable()) return emptyList()
        val fqn = computeTargetFqn(symbol) ?: return emptyList()
        return PhpIndexBridge.findClassesByFqn(symbol.project, fqn)
    }

    /**
     * The member that `Foo/method` or `Foo/CONST` names, or the constructor for `Foo.`.
     * Empty when it is not found: try [resolveAsPhpClass] then.
     */
    fun resolveAsPhpMember(symbol: PhelSymbol): List<PsiElement> {
        if (!PhpIndexBridge.isAvailable()) return emptyList()

        val text = symbol.text
        val classFqn = computeTargetFqn(symbol) ?: return emptyList()
        val memberName = extractMemberName(text) ?: return emptyList()

        return PhpIndexBridge.findClassesByFqn(symbol.project, classFqn)
            .flatMap { PhpIndexBridge.findMemberInClass(it, memberName) }
    }

    /** The public members of [classFqn], inherited ones included, each kind and name once. */
    fun listMembers(project: Project, classFqn: String): List<PhpMemberInfo> {
        if (!PhpIndexBridge.isAvailable()) return emptyList()

        val seen = mutableSetOf<String>()
        return PhpIndexBridge.findClassesByFqn(project, classFqn)
            .flatMap { PhpIndexBridge.collectMembers(it) }
            .filter { seen.add("${it.kind}:${it.name}") }
    }

    /**
     * The full name of the PHP class that [symbol] names, or null when it is no PHP interop.
     *
     * `\Foo\Bar` is one already. The `Foo` of `Foo.` and `Foo/method` is the class that `(:use ...)` imports under that
     * name, or else `\Foo`.
     */
    private fun computeTargetFqn(symbol: PhelSymbol): String? {
        val text = symbol.text
        val file = symbol.containingFile as? PhelFile ?: return null

        // An entry of the clause itself.
        if (PhelNamespaceUtils.isUseClassSymbol(symbol)) return findUseFqn(file, text) ?: phpFqnFromUseEntry(text)

        if (text.startsWith("\\") && !text.contains("/")) return text

        if (!PhelInteropShorthands.isInteropShorthand(symbol)) return null

        val rawQualifier = when {
            text.endsWith(".") -> text.dropLast(1)
            text.contains("/") -> text.substringBeforeLast('/')
            else -> text
        }
        if (rawQualifier.isEmpty()) return null

        if (rawQualifier.startsWith("\\")) return rawQualifier

        val useFqn = findUseFqn(file, rawQualifier)
        if (useFqn != null) return useFqn

        return phpFqnFromUseEntry(rawQualifier)
    }

    /**
     * The full name PHP has for a class of a `(:use ...)` clause, or null for a blank [text]:
     * `\Foo\Bar` for `Foo.Bar`, for the older `Foo\Bar`, and for `\Foo\Bar`.
     */
    fun phpFqnFromUseEntry(text: String): String? {
        val body = text.trim().trimStart('\\').replace('.', '\\')
        if (body.isEmpty()) return null
        return "\\$body"
    }

    /**
     * The PHP classes that a type tag names, read as upstream's `TagResolver` does. Each member of a union or
     * intersection is one of these:
     *
     * * a short tag (`map`): the class Phel backs it with
     * * a dotted or rooted name: that class
     * * a bare name (`DateTime`): the class that [useFqnIndex], built from the file's `(:use ...)`, has for it
     *
     * A PHP type (`int`, `null`) names no class. Neither does a bare name that nothing imports: Phel emits it as
     * written.
     */
    fun typeTagFqns(tag: String, useFqnIndex: Map<String, String>): List<String> =
        PhelTypeTags.members(tag).mapNotNull { typeTagMemberFqn(it.name, useFqnIndex) }.distinct()

    private fun typeTagMemberFqn(name: String, useFqnIndex: Map<String, String>): String? {
        if (name in PhelTypeTags.PHP_TYPES) return null
        PhelTypeTags.backingClass(name)?.let { return "\\$it" }
        if (name.startsWith('\\') || '.' in name) return phpFqnFromUseEntry(name)

        return useFqnIndex[name]?.let(::phpFqnFromUseEntry)
    }

    /** `method` for `Foo/method`, `__construct` for `Foo.`, or null when [text] names no member. */
    private fun extractMemberName(text: String): String? {
        if (text.endsWith(".") && text.length > 1) return PhpIndexBridge.CONSTRUCTOR_NAME
        if (!text.contains("/")) return null
        val tail = text.substringAfterLast('/')
        return tail.ifEmpty { null }
    }

    private fun findUseFqn(file: PhelFile, shortName: String): String? =
        PhelNamespaceUtils.buildUseFqnIndex(file)[shortName]
}
