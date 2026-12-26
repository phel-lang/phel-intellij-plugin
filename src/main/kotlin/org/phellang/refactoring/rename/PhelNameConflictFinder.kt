package org.phellang.refactoring.rename

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiPolyVariantReference
import org.phellang.language.psi.PhelDefinitionKind
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceForm
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelRequireClauseAnalyzer
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelUseClauseAnalyzer
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelLocals
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.language.psi.analysis.PhelTopLevelForm
import org.phellang.language.psi.analysis.PhelTypeFunctions
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.files.filesSpelling
import org.phellang.language.psi.navigation.nounOf
import org.phellang.language.psi.references.PhelDefinitionFinder
import org.phellang.language.psi.references.PhelDefinitionSearcher
import org.phellang.language.psi.references.PhelUsageFinder
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.registry.PhelFunctionRegistry

/**
 * The places that a new name for a local or a definition would break, or give another meaning.
 *
 * A name that leads nowhere is none: the rename may be there to give it a meaning.
 */
internal class PhelNameConflictFinder(private val renamed: PhelSymbol, private val newName: String) {

    private val noun = nounOf(renamed) ?: "definition"

    /** [uses] are those of a definition. The uses of a local are all in the form around it. */
    fun find(uses: List<PhelSymbol>): List<PhelRenameConflict> {
        if (newName == PhelPsiUtils.getName(renamed)) return emptyList()

        return if (PhelSymbolAnalyzer.isLocalBinding(renamed)) conflictsOfLocal() else conflictsOfDefinition(uses)
    }

    private fun conflictsOfLocal(): List<PhelRenameConflict> {
        val symbols = PhelTopLevelForm.around(renamed)?.symbols.orEmpty()

        return conflictsInForms(symbols.filter { PhelLocals.of(it)?.binder === renamed }.associateWith { newName })
    }

    private fun conflictsOfDefinition(uses: List<PhelSymbol>): List<PhelRenameConflict> {
        val bareUses = uses.filter { PhelPsiUtils.getQualifier(it) == null }
        val byNamespace = (listOf(renamed) + bareUses).groupBy { symbol ->
            (symbol.containingFile as? PhelFile)?.let(PhelNamespaceForm::declaredNamespace) ?: symbol.containingFile
        }

        return byNamespace.values.flatMap(::conflictsInNamespace) +
                conflictsInForms(bareUses.associateWith { newNameOf(it.text) })
    }

    /** `->User` for the `->Person` that a `(defrecord Person ...)` defines too. */
    private fun newNameOf(name: String): String = PhelTypeFunctions.renamed(name, newName) { renamed }

    /** [known] are the symbols of one namespace that mean the definition without a qualifier. */
    private fun conflictsInNamespace(known: List<PhelSymbol>): List<PhelRenameConflict> {
        val file = known.first().containingFile as? PhelFile ?: return emptyList()
        val isOwn = renamed in known
        val names = if (isOwn) definedNames() else known.map(PhelPsiUtils::textWithoutDot).distinct()

        return names.flatMap { name ->
            namingsOf(newNameOf(name), file).ifEmpty {
                // A `:refer` counts in the whole file, a definition from its place on.
                usesOfCore(newNameOf(name), file).filter { !isOwn || isDefinedBefore(it, name) }.map(::hiddenBy)
            }
        }
    }

    private fun definedNames(): List<String> = PhelDefinitionFinder.definitionAround(renamed)
        ?.let(PhelDefinitionFinder::definitionsIn).orEmpty()
        .filter { it.second === renamed }
        .map { it.first }

    private fun isDefinedBefore(symbol: PhelSymbol, name: String): Boolean =
        PhelDefinitionSearcher.findInOwnNamespace(symbol, name)
            .any { PhelDefinitionFinder.isLive(it) && PhelDefinitionSearcher.isReadBefore(it, symbol) }

    /** Where the namespace of [file] gives [name] to something else already. */
    private fun namingsOf(name: String, file: PhelFile): List<PhelRenameConflict> {
        val nsDeclaration = PhelNamespaceUtils.environmentDeclaration(file)
        val definitions = PhelNamespaceFiles.filesSharingNamespaceOf(file)
            .flatMap { PhelDefinitionFinder.collectDefinitionsIn(it, name) }
            .filter { it !== renamed && PhelDefinitionFinder.isLive(it) && !isOnlyDeclared(it) }
        val referring = PhelRequireClauseAnalyzer.specsOf(nsDeclaration)
            .flatMap { spec -> spec.referredSymbols.filter { it.text == name }.map { it to spec.namespace } }
        val importing = PhelUseClauseAnalyzer.imports(nsDeclaration).filter { it.shortName == name }

        return definitions.map { PhelRenameConflict(it, "The name ${emphasized(name)} is already defined here") } +
                referring.map { (symbol, source) ->
                    PhelRenameConflict(symbol, "The name ${emphasized(name)} is already referred from ${emphasized(source)}")
                } +
                importing.map {
                    PhelRenameConflict(it.nameSource, "The name ${emphasized(name)} already stands for the class ${emphasized(it.className)}")
                }
    }

    /** `(declare f)` announces the definition, and is none. */
    private fun isOnlyDeclared(name: PsiElement): Boolean =
        name is PhelSymbol && PhelPsiUtils.getDefiningKeyword(name) in PhelDefinitionKind.DECLARATION.keywords

    /** The symbols that mean the [name] of `phel.core` in the files that share the namespace of [file]. */
    private fun usesOfCore(name: String, file: PhelFile): List<PhelSymbol> {
        if (PhelFunctionRegistry.getFunction(name) == null) return emptyList()

        return filesSpelling(file.project, PhelNamespaceFiles.filesSharingNamespaceOf(file).asSequence(), name)
            .flatMap { PhelUsageFinder.symbolsNamed(it, name) }
            .filter { PhelPsiUtils.textWithoutDot(it) == name && meansCore(it) && isUse(it) }
            .toList()
    }

    private fun isUse(symbol: PhelSymbol): Boolean =
        PhelLocals.of(symbol) == null &&
                !PhelFormWalker.isDefinedName(symbol) && !PhelParameterAnalyzer.isMethodName(symbol) &&
                !PhelFormWalker.isQuotedData(symbol) && !isReadByTheCompiler(symbol, symbol.text) &&
                // The `count` of a `(:refer-clojure :only [count])`.
                PhelFormWalker.enclosingLists(symbol).none { PhelFormWalker.headText(it) == PhelNamespaceForm.NS }

    private fun meansCore(symbol: PhelSymbol): Boolean {
        val file = symbol.containingFile as? PhelFile ?: return false

        return PhelDefinitionSearcher.isDefinedElsewhere(symbol) &&
                !PhelNamespaceUtils.coreNameFilter(file).hides(PhelPsiUtils.textWithoutDot(symbol))
    }

    /** [newNames] are the symbols that the rename changes, with what they become. */
    private fun conflictsInForms(newNames: Map<PhelSymbol, String>): List<PhelRenameConflict> {
        val specialForms = newNames.filter { (symbol, name) -> isReadByTheCompiler(symbol, name) }

        return specialForms.map { (symbol, name) ->
            PhelRenameConflict(symbol, "This call of ${emphasized(symbol.text)} would be read as the special form ${emphasized(name)}")
        } + newNames.keys.mapNotNull(PhelTopLevelForm::around).distinct().filter { it.mentions(newName) }
            .flatMap { changedLocalsIn(it, newNames) }
    }

    /** The symbols in [form] that would mean a local they do not mean now. */
    private fun changedLocalsIn(form: PhelTopLevelForm, newNames: Map<PhelSymbol, String>): List<PhelRenameConflict> {
        val localsAfter = form.localsWith(newNames)

        return form.symbols.mapNotNull { symbol ->
            val local = localsAfter[symbol]
            when {
                local == null || local.binder === form.locals[symbol]?.binder -> null
                isReadByTheCompiler(symbol, newNames[symbol] ?: symbol.text) -> null
                symbol in newNames -> PhelRenameConflict(
                    symbol,
                    "This use of ${emphasized(symbol.text)} would mean the ${local.kind.noun} ${emphasized(local.name)}",
                )
                hasMeaning(symbol) -> hiddenBy(symbol)
                else -> null
            }
        }
    }

    private fun hasMeaning(symbol: PhelSymbol): Boolean {
        val file = symbol.containingFile as? PhelFile ?: return false
        if (PhelPsiUtils.textWithoutDot(symbol) in PhelNamespaceUtils.extractUsedClasses(file) || meansCore(symbol)) return true

        return (symbol.reference as? PsiPolyVariantReference)?.multiResolve(false).orEmpty().isNotEmpty()
    }

    /** Whether [symbol], called [name], is the `if` of an `(if x 1 2)`, whatever else has that name. */
    private fun isReadByTheCompiler(symbol: PhelSymbol, name: String): Boolean =
        name in PhelSpecialForms.ALWAYS_SPECIAL && PhelParameterAnalyzer.isCalled(symbol)

    private fun hiddenBy(symbol: PhelSymbol): PhelRenameConflict =
        PhelRenameConflict(symbol, "This ${emphasized(symbol.text)} would mean the renamed $noun")
}
