package org.phellang.language.psi.references

import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelInteropShorthands.STATIC_FIELD_MARK
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

/** Turns a Phel symbol into the PHP class or member it names. [PhpIndexBridge] does the lookup. */
object PhpClassResolver {
    fun resolveAsPhpClass(symbol: PhelSymbol): List<PsiElement> {
        if (!PhpIndexBridge.isAvailable()) return emptyList()
        val fqn = classFqnOf(symbol) ?: return emptyList()
        return PhpIndexBridge.findClassesByFqn(symbol.project, fqn)
    }

    /**
     * The member that `Foo/create`, `Foo/LIMIT`, `Foo/$count` or `Foo/.area` names, or the constructor for `Foo.`.
     * Empty when it is not found: try [resolveAsPhpClass] then.
     */
    fun resolveAsPhpMember(symbol: PhelSymbol): List<PsiElement> {
        if (!PhpIndexBridge.isAvailable()) return emptyList()

        val classFqn = classFqnOf(symbol) ?: return emptyList()
        val memberName = memberNameIn(symbol) ?: return emptyList()

        return findMembers(symbol.project, classFqn, memberName)
    }

    /** The members of [classFqn], inherited ones included, that Phel calls [name]. */
    fun findMembers(project: Project, classFqn: String, name: String): List<PsiElement> =
        PhpIndexBridge.findClassesByFqn(project, classFqn).flatMap { PhpIndexBridge.findMemberInClass(it, name) }

    /** The public members of [classFqn], inherited ones included, each kind and name once. */
    fun listMembers(project: Project, classFqn: String): List<PhpMemberInfo> {
        if (!PhpIndexBridge.isAvailable()) return emptyList()

        val seen = mutableSetOf<String>()
        return PhpIndexBridge.findClassesByFqn(project, classFqn)
            .flatMap { PhpIndexBridge.collectMembers(it) }
            .filter { seen.add("${it.kind}:${it.name}") }
    }

    /** The full name of the PHP class that [symbol] names or takes a member of, or null when it names none. */
    fun classFqnOf(symbol: PhelSymbol): String? {
        val file = symbol.containingFile as? PhelFile ?: return null
        val text = symbol.text

        classFqnIn(text, PhelNamespaceUtils.buildUseFqnIndex(file))?.let { return it }
        // Outside the clause itself, `phpDocumentor.Reflection` is no class: it needs a `\` in front.
        val isEntry = ('.' in text || '\\' in text) && PhelNamespaceUtils.isUseClassSymbol(symbol)

        return if (isEntry) phpFqnFromUseEntry(text) else null
    }

    /**
     * The full name of the class in [text], on its own or in a spelling of [PhelInteropShorthands]: for `Foo`, `Foo.` and
     * `Foo/method` the one that [useFqnIndex] has for `Foo`, or else `\Foo`. Null for those without a class, such as
     * `.method` and `new`.
     */
    fun classFqnIn(text: String, useFqnIndex: Map<String, String>): String? {
        val className = if ('/' in text) text.substringBeforeLast('/') else text.removeSuffix(".")

        return useFqnIndex[className]
            ?: className.takeIf(PhelInteropShorthands::isInteropClassName)?.let(::phpFqnFromUseEntry)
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
     * The PHP class that [name], a member of a type tag, stands for, read as upstream's `TagResolver` does:
     *
     * * a short tag (`map`): the class Phel backs it with
     * * a bare name (`DateTime`): the class that [useFqnIndex], built from the file's `(:use ...)`, has for it
     * * any other name, dotted, rooted or bare: that class
     *
     * A PHP type (`int`, `null`) names no class.
     */
    fun typeTagFqn(name: String, useFqnIndex: Map<String, String>): String? {
        if (name in PhelTypeTags.PHP_TYPES) return null
        PhelTypeTags.backingClass(name)?.let { return "\\$it" }

        return useFqnIndex[name] ?: phpFqnFromUseEntry(name)
    }

    /** `create` for `Foo/create`, `__construct` for `Foo.`, or null when [symbol] names no member. */
    private fun memberNameIn(symbol: PhelSymbol): String? {
        val text = symbol.text
        if (text.endsWith(".") && text.length > 1) return PhpIndexBridge.CONSTRUCTOR_NAME
        val name = text.substringAfterLast('/', "").ifEmpty { return null }

        return if (isChangedBySet(symbol)) STATIC_FIELD_MARK + name.removePrefix(STATIC_FIELD_MARK) else name
    }

    /** `(set! Foo/count 1)` can only mean the field, so the `$` may be left out. */
    private fun isChangedBySet(symbol: PhelSymbol): Boolean {
        val call = PhelFormWalker.enclosingLists(symbol).firstOrNull() ?: return false

        return PhelFormWalker.headText(call) == "set!" && PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(call).getOrNull(1)) === symbol
    }
}
