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

    /** The full name of the PHP class that [symbol] names, or null when it names none. */
    private fun computeTargetFqn(symbol: PhelSymbol): String? {
        val file = symbol.containingFile as? PhelFile ?: return null
        val useFqnIndex = PhelNamespaceUtils.buildUseFqnIndex(file)
        val text = symbol.text

        // An entry of the clause itself.
        if (PhelNamespaceUtils.isUseClassSymbol(symbol)) return useFqnIndex[text] ?: phpFqnFromUseEntry(text)

        return classFqnIn(text, useFqnIndex)
    }

    /**
     * The full name of the class in [text], a spelling of [PhelInteropShorthands]: for `Foo.` and `Foo/method` the one
     * that [useFqnIndex] has for `Foo`, or else `\Foo`. Null for those without a class, such as `.method` and `new`.
     */
    fun classFqnIn(text: String, useFqnIndex: Map<String, String>): String? {
        if (!PhelInteropShorthands.isInteropShorthand(text, useFqnIndex.keys)) return null

        val className = when {
            text.endsWith('.') -> text.dropLast(1)
            '/' in text -> text.substringBeforeLast('/')
            text.startsWith('\\') -> text
            else -> return null
        }

        return if (className.startsWith('\\')) className else useFqnIndex[className] ?: phpFqnFromUseEntry(className)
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

        return useFqnIndex[name]
    }

    /** `method` for `Foo/method`, `__construct` for `Foo.`, or null when [text] names no member. */
    private fun extractMemberName(text: String): String? {
        if (text.endsWith(".") && text.length > 1) return PhpIndexBridge.CONSTRUCTOR_NAME
        if (!text.contains("/")) return null
        val tail = text.substringAfterLast('/')
        return tail.ifEmpty { null }
    }
}
