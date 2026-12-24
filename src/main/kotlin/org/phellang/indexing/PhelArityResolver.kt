package org.phellang.indexing

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.indexing.scanner.PhelSignatureBuilder
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelProjectNamespaceFinder
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelStandardLibraryFunctions
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelLocalBindingScope
import org.phellang.language.psi.analysis.PhelTypeFunctions
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.references.PhelDefinitionSearcher
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.registry.PhelArity
import org.phellang.registry.PhelFunctionRegistry
import org.phellang.registry.PhelProjectSymbol
import org.phellang.registry.SymbolType

/**
 * Resolves the call arities for a function name, used by both the arity-mismatch inspection
 * and the parameter-hint provider. Standard-library functions come from the generated
 * registry; project-defined functions come from their definitions.
 *
 * The arities are always those of the definition the compiler would call, never a same-named one
 * elsewhere: checking a call against another namespace's function reports the wrong thing.
 */
object PhelArityResolver {

    private const val COMMENT = "comment"

    /**
     * The arities to read the arguments of a call to [head] against, one by one. Null when they are not plain
     * positional ones, as in a special form, when PHP takes them, or when a local of that name is what is called.
     */
    fun positionalArities(head: PhelSymbol): List<PhelArity>? {
        val name = head.text ?: return null
        if (name in PhelSpecialForms.VARIADIC_HEADS || PhelInteropShorthands.isInteropCall(name)) return null
        if (PhelLocalBindingScope.resolvesToLocalBinding(head, name)) return null

        return resolve(head, name)?.takeIf { it.isNotEmpty() }
    }

    /**
     * Arities for [name], the call head [head] spells, or null when the name is unknown or its
     * definition declares no parameters. Locals are ruled out by the callers.
     */
    fun resolve(head: PhelSymbol, name: String): List<PhelArity>? {
        // A slash in front separates nothing: `/` is the division function.
        val slash = name.lastIndexOf('/')
        val shortName = if (slash > 0) name.substring(slash + 1) else name
        val qualifier = if (slash > 0) name.substring(0, slash) else null

        val file = head.containingFile as? PhelFile ?: return if (qualifier == null) registryArities(shortName) else null

        return if (qualifier != null) {
            qualifiedArities(head, file, qualifier, shortName)
        } else {
            unqualifiedArities(head, file, shortName)
        }
    }

    /**
     * `qualifier/name` is checked against the namespace the qualifier names and nowhere else: a userland
     * `u/count` binds to the `count` of the namespace `u` stands for, never to the stdlib's `count` or to
     * another namespace's. Unless the qualifier names a required project namespace, the stdlib's by its
     * registry name first (`string/join`; core functions are registered bare); else the project's
     * definition there.
     */
    private fun qualifiedArities(head: PhelSymbol, file: PhelFile, qualifier: String, name: String): List<PhelArity>? {
        // The registry first for the stdlib: a vendored copy in the index, `phel.core`'s `in-ns`
        // buckets say, must not change what completion and hover show for the same function.
        PhelStandardLibraryFunctions.namedBy(head)?.let { return it.arities.ifEmpty { null } }

        return PhelProjectSymbolIndex.getInstance(head.project).findQualified(file, qualifier, name)?.let(::aritiesOf)
    }

    /**
     * A bare name, in the compiler's order (`SymbolResolver::resolve`): the current namespace, this file
     * first and private definitions included; then the namespace it is `:refer`'d from; then `phel.core`.
     * A definition found decides, even one that declares no parameters: it shadows core's. Only a
     * definition the compiler sees counts, see [isLive].
     */
    private fun unqualifiedArities(head: PhelSymbol, file: PhelFile, name: String): List<PhelArity>? {
        // This file's own definition is enough; the namespace's other files are read only without one.
        val definitions = PhelDefinitionSearcher.findInCurrentFile(head, name).filter(::isLive)
            .ifEmpty { namespaceDefinitions(head, file, name).filter(::isLive) }
            .ifEmpty { referredDefinitions(head, file, name).filter(::isLive) }
        if (definitions.isNotEmpty()) return definitions.firstNotNullOfOrNull { aritiesOfDefinition(it, name) }

        val function = PhelStandardLibraryFunctions.namedBy(head) ?: return registryArities(name)
        return function.arities.ifEmpty { null }
    }

    /** The project's definitions of [name] in the namespace that a `:refer` of [file] takes it from. */
    private fun referredDefinitions(head: PhelSymbol, file: PhelFile, name: String): List<PsiElement> {
        val namespace = PhelNamespaceUtils.findReferSource(file, name) ?: return emptyList()
        if (PhelProjectNamespaceFinder.isStandardLibrary(namespace)) return emptyList()

        return PhelDefinitionSearcher.findInNamespace(head, namespace, name, publicOnly = true)
    }

    /** The definitions of [name] in the other files of [file]'s namespace. */
    private fun namespaceDefinitions(head: PhelSymbol, file: PhelFile, name: String): List<PsiElement> {
        val namespace = PhelNamespaceForm.declaredNamespace(file) ?: return emptyList()
        return PhelDefinitionSearcher.findInNamespace(head, namespace, name, publicOnly = false)
    }

    /**
     * Whether the compiler ever sees the definition [nameSymbol] names. The definition finder also reads
     * ones it never does, which navigation wants: a `#_`-discarded form, the body of a `(comment ...)`,
     * a quoted form or `` ` `` template, and a template's `~name`. A call is checked against neither: an
     * old `(comment (defn helper [a b c] ...))` draft above the real `helper` made every call wrong.
     */
    private fun isLive(nameSymbol: PsiElement): Boolean {
        val list = definitionAround(nameSymbol) ?: return false
        val nameForm = PsiTreeUtil.findFirstParent(nameSymbol) { it.parent is PhelList } as? PhelForm ?: return false

        if (PhelPsiUtils.asSymbol(nameForm) !== nameSymbol || nameForm.readerMacros.isNotEmpty()) return false
        if (PhelPsiUtils.isDiscardedByFormComment(list) || PhelFormWalker.isInQuoteContext(list)) return false

        return PhelFormWalker.enclosingLists(list).none { PhelFormWalker.headText(it) == COMMENT }
    }

    /** The form [nameSymbol] is the name in, or for a method the type it belongs to. */
    private fun definitionAround(nameSymbol: PsiElement): PhelList? {
        val lists = PhelFormWalker.enclosingLists(nameSymbol).take(2).toList()
        val list = lists.firstOrNull() ?: return null
        if (PhelPsiUtils.asSymbol(PhelPsiUtils.activeForms(list).getOrNull(1)) === nameSymbol) return list

        return lists.getOrNull(1)?.takeIf { type -> PhelTypeFunctions.definedBy(type).any { it.declaration === nameSymbol } }
    }

    private fun registryArities(registryName: String): List<PhelArity>? =
        PhelFunctionRegistry.getFunction(registryName)?.arities?.ifEmpty { null }

    private fun aritiesOf(symbol: PhelProjectSymbol): List<PhelArity>? = symbol.arities.ifEmpty { null }

    /**
     * The arities of [name], which [nameSymbol] defines, read the way the index reads them, or null for one
     * that declares no parameters (`def`, `declare`, `defmulti`, ...).
     */
    private fun aritiesOfDefinition(nameSymbol: PsiElement, name: String): List<PhelArity>? {
        val list = definitionAround(nameSymbol) ?: return null
        PhelTypeFunctions.definedBy(list).firstOrNull { it.name == name }?.let { function ->
            return PhelArity.fromParameterLists(PhelSignatureBuilder.parameterListsOf(function))
        }
        val forms = PhelPsiUtils.activeForms(list)
        val keyword = PhelPsiUtils.asSymbol(forms.firstOrNull())?.text ?: return null
        val type = SymbolType.fromKeyword(keyword) ?: return null

        return PhelArity.fromParameterLists(PhelSignatureBuilder.parameterListsOf(type, forms)).ifEmpty { null }
    }
}
