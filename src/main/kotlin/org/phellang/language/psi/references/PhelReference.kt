package org.phellang.language.psi.references

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementResolveResult
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.ResolveResult
import com.intellij.psi.impl.source.resolve.ResolveCache
import com.intellij.util.IncorrectOperationException
import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelStandardLibraryNamespaces.CORE_NAMESPACE
import org.phellang.language.psi.analysis.PhelLocals
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.language.psi.analysis.PhelTypeFunctions
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * The reference of a symbol. A definition leads to its usages, and a usage to every match, because a name can be
 * declared first and defined later, or defined twice.
 */
class PhelReference(element: PhelSymbol) : PsiReferenceBase<PhelSymbol>(element), PsiPolyVariantReference {

    override fun multiResolve(incompleteCode: Boolean): Array<ResolveResult> {
        return ResolveCache.getInstance(myElement.project)
            .resolveWithCaching(this, RESOLVER, /* needToPreventRecursion = */ true, incompleteCode)
    }

    private fun resolveUncached(): Array<ResolveResult> {
        val name = PhelPsiUtils.getName(myElement)
        val targets = when {
            // `^map` names a class, see PhpClassReference, and is no use of a `map`.
            PhelTypeTags.isTypeTag(myElement) -> emptyList()
            PhelSymbolAnalyzer.isDefinition(myElement) -> PhelUsageFinder.findUsages(myElement, name)
            else -> findDefinitions(name)
        }

        return targets.map(::PsiElementResolveResult).toTypedArray()
    }

    /** The first resolver with a result wins, so the order matters. */
    private fun findDefinitions(name: String): List<PsiElement> {
        PhelNamespaceResolver.resolve(myElement)?.let { return it }

        // Only its PHP declaration: a bare class name would match its own usages in this file.
        if (PhelNamespaceUtils.isUseClassSymbol(myElement)) {
            return resolvePhpTargets()
        }

        PhelPsiUtils.getQualifier(myElement)?.let { qualifier ->
            // PHP first: a class must never be taken for a Phel namespace.
            resolvePhpTargets().takeIf { it.isNotEmpty() }?.let { return it }
            return PhelQualifiedSymbolResolver.resolve(myElement, qualifier, name)
        }

        return findUnqualifiedDefinitions(name)
    }

    /**
     * What an unqualified name means, in the compiler's order (`SymbolResolver::resolve`): a local, a definition of the
     * file's own namespace, private ones included, a public one of the namespace that a `:refer` takes the name from,
     * and at last one of `phel.core`.
     */
    private fun findUnqualifiedDefinitions(name: String): List<PsiElement> {
        PhelLocals.of(myElement)?.let { return listOf(it.binder) }

        return PhelDefinitionSearcher.findOwnDefinitions(myElement)
            .ifEmpty { findReferred(name) }
            .ifEmpty { findInCore(name) }
            // The PHP index is asked after these, so that names of Phel do not pay for it.
            .ifEmpty { resolvePhpTargets() }
            .ifEmpty { findUnseen(name) }
    }

    /** What a `(comment ...)` defines, for example, which is the best answer for the other names in it. */
    private fun findUnseen(name: String): List<PsiElement> =
        if (PhelDefinitionSearcher.isDefinedElsewhere(myElement)) emptyList()
        else PhelDefinitionSearcher.findInOwnNamespace(myElement, name)

    private fun findReferred(name: String): List<PsiElement> {
        val file = myElement.containingFile as? PhelFile ?: return emptyList()
        val namespace = PhelNamespaceUtils.findReferSource(file, name) ?: return emptyList()

        return PhelDefinitionSearcher.findInNamespace(myElement, namespace, name, publicOnly = true)
    }

    private fun findInCore(name: String): List<PsiElement> =
        PhelNamespaceFiles.filesOf(myElement.project, CORE_NAMESPACE)
            .flatMap { PhelDefinitionFinder.collectDefinitionsIn(it, name) }

    /** The member when there is one, else the class: `Foo.` leads to `__construct`. */
    private fun resolvePhpTargets(): List<PsiElement> {
        val members = PhpClassResolver.resolveAsPhpMember(myElement)
        if (members.isNotEmpty()) return members

        return PhpClassResolver.resolveAsPhpClass(myElement)
    }

    override fun resolve(): PsiElement? {
        // The platform renames what this leads to, or finds its usages. With null it takes the definition itself.
        if (PhelSymbolAnalyzer.isDefinition(myElement)) return null

        return multiResolve(false).firstOrNull()?.element
    }

    /** The class of `App.Foo` belongs to [PhpClassReference]. With a second reference to it a rename changes it twice. */
    override fun isReferenceTo(element: PsiElement): Boolean =
        multiResolve(false).any { element == it.element } && element !in PhpClassResolver.resolveAsPhpClass(myElement)

    @Throws(IncorrectOperationException::class)
    override fun handleElementRename(newElementName: String): PsiElement {
        val name = PhelPsiUtils.getName(myElement)
        val mark = PhelInteropShorthands.memberMark(name)
        // A definition of Phel can have such a name as well.
        if (mark.isNotEmpty() && PhpClassResolver.classFqnOf(myElement) != null && resolve() !is PhelSymbol) {
            return myElement.setName(mark + newElementName)
        }

        return myElement.setName(PhelTypeFunctions.renamed(name, newElementName, ::resolve))
    }

    // bindToElement stays as it is in PsiReferenceBase: it throws, which tells the platform that a move is not
    // supported.

    /**
     * The name without its qualifier: the `join` of `str/join`. The dot of `(Person. "a")` belongs to it, as the platform
     * finds nothing for a caret behind the range.
     */
    override fun calculateDefaultRangeInElement(): TextRange =
        TextRange(PhelPsiUtils.nameStart(myElement), myElement.textLength)

    private companion object {
        /** Without state, so one is enough: [ResolveCache] keys on the reference. */
        private val RESOLVER = ResolveCache.PolyVariantResolver<PhelReference> { reference, _ ->
            reference.resolveUncached()
        }
    }
}
