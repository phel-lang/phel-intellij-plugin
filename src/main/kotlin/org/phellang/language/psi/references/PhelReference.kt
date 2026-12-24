package org.phellang.language.psi.references

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementResolveResult
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.ResolveResult
import com.intellij.psi.impl.source.resolve.ResolveCache
import com.intellij.util.IncorrectOperationException
import org.phellang.language.psi.PhelStandardLibraryNamespaces.CORE_NAMESPACE
import org.phellang.language.psi.analysis.PhelLocals
import org.phellang.language.psi.analysis.PhelTypeFunctions
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * The reference of a symbol. It resolves to every match, because a name can be declared first and defined later, or
 * defined twice.
 */
class PhelReference(
    element: PhelSymbol,
    /** True: lead from this definition to its usages. False: lead from this usage to its definitions. */
    private val findUsages: Boolean
) : PsiReferenceBase<PhelSymbol>(element, calculateRangeInElement(element)), PsiPolyVariantReference {

    private val symbolName: String = PhelPsiUtils.getName(element)

    override fun multiResolve(incompleteCode: Boolean): Array<ResolveResult> {
        return ResolveCache.getInstance(myElement.project)
            .resolveWithCaching(this, RESOLVER, /* needToPreventRecursion = */ true, incompleteCode)
    }

    private fun resolveUncached(): Array<ResolveResult> {
        val targets = when {
            PhelTypeTags.isTypeTag(myElement) -> resolveTypeTag()
            findUsages -> PhelUsageFinder.findUsages(myElement, symbolName)
            else -> findDefinitions(symbolName)
        }

        return targets.map(::PsiElementResolveResult).toTypedArray()
    }

    /** The first resolver with a result wins, so the order matters. */
    private fun findDefinitions(name: String): List<PsiElement> {
        PhelNamespaceResolver.resolve(myElement)
            .takeIf { it.isNotEmpty() }
            ?.let { return it }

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
            .ifEmpty { findUnseen(name) }
            // The PHP index is asked last, so that names of Phel do not pay for it.
            .ifEmpty { resolvePhpTargets() }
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

    /**
     * A type tag names PHP classes, see [PhpClassResolver.typeTagFqns], and never something of Phel: `^map` is no use
     * of `phel.core/map` or of a local `map`, so renaming those leaves it alone.
     */
    private fun resolveTypeTag(): List<PsiElement> {
        if (!PhpIndexBridge.isAvailable()) return emptyList()

        val file = myElement.containingFile as? PhelFile ?: return emptyList()
        val useFqnIndex = PhelNamespaceUtils.buildUseFqnIndex(file)

        return PhpClassResolver.typeTagFqns(myElement.text, useFqnIndex)
            .flatMap { PhpIndexBridge.findClassesByFqn(myElement.project, it) }
    }

    /** The member when there is one, else the class: `Foo.` leads to `__construct`. */
    private fun resolvePhpTargets(): List<PsiElement> {
        val members = PhpClassResolver.resolveAsPhpMember(myElement)
        if (members.isNotEmpty()) return members

        return PhpClassResolver.resolveAsPhpClass(myElement)
    }

    override fun resolve(): PsiElement? {
        val results = multiResolve(false)

        // With null the platform lets the user choose among the usages, and does not jump to the first.
        if (findUsages && results.size > 1) return null

        return results.firstOrNull()?.element
    }

    override fun isReferenceTo(element: PsiElement): Boolean =
        multiResolve(false).any { element == it.element }

    @Throws(IncorrectOperationException::class)
    override fun handleElementRename(newElementName: String): PsiElement {
        val currentText = myElement.text

        // Only the name part changes: `str/join` becomes `str/<new>`.
        val slashIndex = currentText.lastIndexOf('/')
        val newName = PhelTypeFunctions.renamed(currentText.substring(slashIndex + 1), resolve(), newElementName)

        return myElement.setName(currentText.take(slashIndex + 1) + newName)
    }

    // bindToElement stays as it is in PsiReferenceBase: it throws, which tells the platform that a move is not
    // supported.

    companion object {
        /** Without state, so one is enough: [ResolveCache] keys on the reference. */
        private val RESOLVER = ResolveCache.PolyVariantResolver<PhelReference> { reference, _ ->
            reference.resolveUncached()
        }

        /** A qualified symbol references only the part after the `/`; an unqualified one, all of it. */
        private fun calculateRangeInElement(element: PhelSymbol): TextRange {
            val text = element.text

            val slashIndex = text.lastIndexOf('/')
            if (slashIndex >= 0 && slashIndex < text.length - 1) {
                return TextRange.from(slashIndex + 1, text.length - slashIndex - 1)
            }

            return TextRange.from(0, text.length)
        }
    }
}
