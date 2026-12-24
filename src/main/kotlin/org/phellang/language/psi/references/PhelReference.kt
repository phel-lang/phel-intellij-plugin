package org.phellang.language.psi.references

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementResolveResult
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.ResolveResult
import com.intellij.psi.impl.source.resolve.ResolveCache
import com.intellij.util.IncorrectOperationException
import org.phellang.language.psi.analysis.PhelTypeFunctions
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelTypeTags
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils
import java.util.Collections
import java.util.IdentityHashMap

/**
 * Reference for a Phel symbol, resolving to *every* matching target rather than just one — a name
 * can be a function and a macro, a forward declaration and its definition, or simply redefined.
 *
 * This class owns only the [PsiReferenceBase] contract and the order in which the resolvers are
 * consulted; each way of finding a target lives in its own resolver:
 *
 * * [PhelRequireNamespaceResolver] — the namespace head of a `(:require ...)` spec
 * * [PhpClassResolver]             — PHP interop (`(:use ...)` entries, `Class/method`)
 * * [PhelQualifiedSymbolResolver]  — `ns/name`, including `:as` aliases
 * * [PhelLocalScopeResolver]       — `let` bindings and function parameters
 * * [PhelDefinitionSearcher]       — definitions in this file, then its namespace or the `:refer`'d one
 * * [PhelUsageFinder]              — the reverse direction, when the symbol *is* the definition
 *
 * A type tag (`^map` in `[^map m]`) is none of these: it names a type, so [resolveTypeTag] answers it
 * before anything else is consulted.
 */
class PhelReference(
    element: PhelSymbol,
    /** True: find usages of this definition. False: resolve this usage to its definitions. */
    private val findUsages: Boolean
) : PsiReferenceBase<PhelSymbol>(element, calculateRangeInElement(element)), PsiPolyVariantReference {

    private val symbolName: String? = PhelPsiUtils.getName(element)

    /**
     * Cached, because the chain below is expensive and asked for constantly.
     *
     * Resolving one symbol walks local scope, the current file's definitions, the files of one
     * namespace, `phel.core` and finally the PHP index. While highlighting, only the
     * unresolved-symbol inspection resolves, and only after its cheap checks; go to declaration,
     * rename, Find Usages and Safe Delete resolve on demand, the last three once per candidate
     * through [isReferenceTo].
     *
     * [ResolveCache] is the platform's answer: it keys on the reference, drops on any PSI change,
     * and is what a [PsiPolyVariantReference] is expected to route through.
     */
    override fun multiResolve(incompleteCode: Boolean): Array<ResolveResult> {
        if (symbolName.isNullOrEmpty()) return ResolveResult.EMPTY_ARRAY

        return ResolveCache.getInstance(myElement.project)
            .resolveWithCaching(this, RESOLVER, /* needToPreventRecursion = */ true, incompleteCode)
    }

    private fun resolveUncached(): Array<ResolveResult> {
        val name = symbolName?.takeIf { it.isNotEmpty() } ?: return ResolveResult.EMPTY_ARRAY

        val targets = when {
            PhelTypeTags.isTypeTag(myElement) -> resolveTypeTag()
            findUsages -> PhelUsageFinder.findUsages(myElement, name)
            else -> findDefinitions(name)
        }

        return targets.map(::PsiElementResolveResult).toTypedArray()
    }

    /**
     * The first resolver to produce a target wins, so the order encodes precedence: a require head
     * and a `(:use ...)` class must never fall through to Phel-side name matching, and a qualified
     * symbol must not be matched against local scope.
     */
    private fun findDefinitions(name: String): List<PsiElement> {
        PhelRequireNamespaceResolver.resolve(myElement)
            .takeIf { it.isNotEmpty() }
            ?.let { return it }

        // A PHP class in `(:use ...)` resolves only to its PHP declaration — otherwise a bare class
        // name such as `InvalidArgumentException` false-matches its own usages in this file.
        if (PhelNamespaceUtils.isUseClassSymbol(myElement)) {
            return resolvePhpTargets()
        }

        PhelPsiUtils.getQualifier(myElement)?.let { qualifier ->
            // PHP interop first: a PHP class qualifier must never be matched against a Phel namespace.
            resolvePhpTargets().takeIf { it.isNotEmpty() }?.let { return it }
            return PhelQualifiedSymbolResolver.resolve(myElement, qualifier, name)
        }

        return findUnqualifiedDefinitions(name)
    }

    /**
     * Every scope an unqualified name can be declared in, in the Phel compiler's order
     * (`SymbolResolver::resolveWithoutAlias`), de-duplicated by PSI identity.
     *
     * After locals, a `:refer`'d name is looked up only in the namespace it is referred from, and
     * only among its public definitions; the current namespace is not consulted. Any other name is
     * looked up in this file, then in the other files of this file's namespace, private definitions
     * included. Neither ever reaches a namespace the file does not refer from.
     */
    private fun findUnqualifiedDefinitions(name: String): List<PsiElement> {
        val seen = Collections.newSetFromMap(IdentityHashMap<PsiElement, Boolean>())
        val results = mutableListOf<PsiElement>()

        fun addAll(elements: List<PsiElement>) = elements.forEach { if (seen.add(it)) results.add(it) }

        val referredFrom = referSourceOf(name)

        addAll(listOfNotNull(PhelLocalScopeResolver.resolve(myElement, name)))
        if (referredFrom == null) addAll(PhelDefinitionSearcher.findInCurrentFile(myElement, name))
        myElement.containingFile?.let { addAll(PhelLocalScopeResolver.findAllParametersIn(it, name)) }
        addAll(findInNamespaces(name, referredFrom))

        // The standard library is only consulted when nothing else matched, as in the compiler: a
        // definition in this namespace shadows `phel.core`'s, and one in an unrelated namespace never
        // reaches this far.
        if (results.isEmpty()) {
            addAll(
                PhelNamespaceFiles.filesOf(myElement.project, CORE_NAMESPACE)
                    .flatMap { PhelDefinitionFinder.collectDefinitionsIn(it, name) }
            )
        }

        // PHP interop is the last fall-through: a no-op when the PHP plugin isn't installed, and kept
        // off the hot path for ordinary Phel symbols.
        if (results.isEmpty()) {
            addAll(resolvePhpTargets())
        }

        return results
    }

    /** The namespace [name] is `:refer`'d from in this file's `(ns ...)`, or null when it is not referred. */
    private fun referSourceOf(name: String): String? =
        (myElement.containingFile as? PhelFile)?.let { PhelNamespaceUtils.findReferSource(it, name) }

    /**
     * Definitions of [name] in other files: the public ones of the namespace it is referred from, or
     * else every one in the other files of this file's own namespace.
     */
    private fun findInNamespaces(name: String, referredFrom: String?): List<PsiElement> {
        if (referredFrom != null) {
            return PhelDefinitionSearcher.findInNamespace(myElement, referredFrom, name, publicOnly = true)
        }

        val file = myElement.containingFile as? PhelFile ?: return emptyList()
        val namespace = PhelNamespaceFiles.declaredNamespace(file) ?: return emptyList()
        return PhelDefinitionSearcher.findInNamespace(myElement, namespace, name, publicOnly = false)
    }

    /**
     * A type tag resolves to PHP only, to the classes [PhpClassResolver.typeTagFqns] reads from it: `^map` to the
     * interface Phel backs it with, `^DateTime` through the file's `(:use ...)` table, `^Foo.Bar` as written. It
     * never reaches a Phel scope, so `^map` is not a use of `phel\core/map` or of a local named `map`, and renaming
     * either leaves it alone. It is checked ahead of [findUsages] too, so a tag is never taken for a definition.
     */
    private fun resolveTypeTag(): List<PsiElement> {
        if (!PhpIndexBridge.isAvailable()) return emptyList()

        val file = myElement.containingFile as? PhelFile ?: return emptyList()
        val useFqnIndex = PhelNamespaceUtils.buildUseFqnIndex(file)

        return PhpClassResolver.typeTagFqns(myElement.text, useFqnIndex)
            .flatMap { PhpIndexBridge.findClassesByFqn(myElement.project, it) }
    }

    /** Prefer the specific member (`Class.` -> `__construct`) so go-to-def lands on the precise node. */
    private fun resolvePhpTargets(): List<PsiElement> {
        val members = PhpClassResolver.resolveAsPhpMember(myElement)
        if (members.isNotEmpty()) return members

        return PhpClassResolver.resolveAsPhpClass(myElement)
    }

    override fun resolve(): PsiElement? {
        val results = multiResolve(false)

        // Several usages of one definition: returning null makes the platform show its own chooser
        // rather than silently jumping to the first.
        if (findUsages && results.size > 1) return null

        return results.firstOrNull()?.element
    }

    override fun isReferenceTo(element: PsiElement): Boolean =
        multiResolve(false).any { element == it.element }

    override fun getVariants(): Array<Any?> {
        val name = symbolName ?: return emptyArray()
        if (PhelTypeTags.isTypeTag(myElement)) return emptyArray()

        val variants = mutableListOf<PsiElement>()
        variants += listOfNotNull(PhelLocalScopeResolver.resolve(myElement, name))
        variants += PhelDefinitionSearcher.findInCurrentFile(myElement, name)

        if (variants.size < MAX_PROJECT_VARIANTS) {
            variants += findInNamespaces(name, referSourceOf(name))
        }

        return variants.toTypedArray()
    }

    @Throws(IncorrectOperationException::class)
    override fun handleElementRename(newElementName: String): PsiElement {
        val currentText = myElement.text ?: return myElement

        // A qualified symbol renames only its name part: `str/join` -> `str/<new>`.
        val slashIndex = currentText.lastIndexOf('/')
        val newName = PhelTypeFunctions.renamed(currentText.substring(slashIndex + 1), resolve(), newElementName)

        return myElement.setName(currentText.take(slashIndex + 1) + newName)
    }

    // No bindToElement override on purpose. Re-pointing a Phel symbol at a moved target is not
    // implemented, and PsiReferenceBase already answers that by throwing IncorrectOperationException
    // — the platform's contract for "not supported", and what PhelLoadReference next door does.
    // Returning myElement unchanged instead reported success and re-pointed nothing, so a Move left
    // references aimed at the old target with no error anywhere.

    companion object {
        /**
         * Stateless and shared: [ResolveCache] keys on the reference, so one resolver instance serves
         * every [PhelReference] rather than each holding its own.
         */
        private val RESOLVER = ResolveCache.PolyVariantResolver<PhelReference> { reference, _ ->
            reference.resolveUncached()
        }

        /** Project-wide variants are only collected while the list is still short enough to be useful. */
        private const val MAX_PROJECT_VARIANTS = 20

        private const val CORE_NAMESPACE = "phel.core"

        /** A qualified symbol references only the part after the `/`; an unqualified one, all of it. */
        private fun calculateRangeInElement(element: PhelSymbol): TextRange {
            val text = element.text ?: return TextRange.EMPTY_RANGE

            val slashIndex = text.lastIndexOf('/')
            if (slashIndex >= 0 && slashIndex < text.length - 1) {
                return TextRange.from(slashIndex + 1, text.length - slashIndex - 1)
            }

            return TextRange.from(0, text.length)
        }
    }
}
