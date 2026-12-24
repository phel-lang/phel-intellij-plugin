package org.phellang.indexing

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.indexing.scanner.PhelSignatureBuilder
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelStandardLibraryFunctions
import org.phellang.language.psi.PhelStandardLibraryNamespaces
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
 * The arities a call is checked against: those of the definition the compiler would call, never of one with the same
 * name in another namespace.
 */
object PhelArityResolver {

    private const val COMMENT = "comment"

    /**
     * The arities to read the arguments of a call to [head] against, one by one. Null when they are not plain
     * positional ones, as in a special form, when PHP takes them, or when a local of that name is what is called.
     */
    fun positionalArities(head: PhelSymbol): List<PhelArity>? {
        val name = head.text
        if (name in PhelSpecialForms.VARIADIC_HEADS || PhelInteropShorthands.isInteropCall(name)) return null
        if (PhelLocalBindingScope.resolvesToLocalBinding(head, name)) return null

        return resolve(head, name)
    }

    /**
     * Null when [name], as [head] spells it, is unknown or its definition declares no parameters. The caller has to
     * rule out locals first.
     */
    fun resolve(head: PhelSymbol, name: String): List<PhelArity>? {
        // `/` itself is the division function.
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

    /** `u/count` is the `count` of the namespace `u` stands for, never one of another namespace. */
    private fun qualifiedArities(head: PhelSymbol, file: PhelFile, qualifier: String, name: String): List<PhelArity>? {
        // The registry first: the index may hold a vendored copy, and hover shows the registry's signature.
        PhelStandardLibraryFunctions.namedBy(head)?.let { return it.arities.ifEmpty { null } }

        return PhelProjectSymbolIndex.getInstance(head.project).findQualified(file, qualifier, name)?.let(::aritiesOf)
    }

    /**
     * A bare name, in the compiler's order (`SymbolResolver::resolve`): the current namespace, private definitions
     * included; then the namespace it is `:refer`'d from; then `phel.core`. A definition found decides, even one
     * without parameters: it shadows core's.
     */
    private fun unqualifiedArities(head: PhelSymbol, file: PhelFile, name: String): List<PhelArity>? {
        // The namespace's other files are read only when this one has no definition.
        val definitions = PhelDefinitionSearcher.findInCurrentFile(head, name).filter(::isLive)
            .ifEmpty { namespaceDefinitions(head, file, name).filter(::isLive) }
            .ifEmpty { referredDefinitions(head, file, name).filter(::isLive) }
        if (definitions.isNotEmpty()) return definitions.firstNotNullOfOrNull { aritiesOfDefinition(it, name) }

        val function = PhelStandardLibraryFunctions.namedBy(head) ?: return registryArities(name)
        return function.arities.ifEmpty { null }
    }

    private fun referredDefinitions(head: PhelSymbol, file: PhelFile, name: String): List<PsiElement> {
        val namespace = PhelNamespaceUtils.findReferSource(file, name) ?: return emptyList()
        if (PhelStandardLibraryNamespaces.isStandardLibrary(namespace)) return emptyList()

        return PhelDefinitionSearcher.findInNamespace(head, namespace, name, publicOnly = true)
    }

    private fun namespaceDefinitions(head: PhelSymbol, file: PhelFile, name: String): List<PsiElement> {
        val namespace = PhelNamespaceForm.declaredNamespace(file) ?: return emptyList()
        return PhelDefinitionSearcher.findInNamespace(head, namespace, name, publicOnly = false)
    }

    /**
     * Whether the compiler sees the definition [nameSymbol] names. The definition finder also returns those it does
     * not see: a form after `#_`, the body of a `(comment ...)`, a quoted form, and the `~name` of a template.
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
     * The arities of [name], which [nameSymbol] defines, or null for one that declares no parameters (`def`,
     * `declare`, `defmulti`).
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
