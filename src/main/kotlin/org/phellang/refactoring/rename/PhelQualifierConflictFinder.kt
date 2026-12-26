package org.phellang.refactoring.rename

import org.phellang.language.psi.PhelInteropShorthands
import org.phellang.language.psi.PhelNamespaceFiles
import org.phellang.language.psi.PhelNamespaceNames
import org.phellang.language.psi.PhelNamespaceUtils
import org.phellang.language.psi.PhelRequireClauseAnalyzer
import org.phellang.language.psi.PhelRequireClauseAnalyzer.Spec
import org.phellang.language.psi.PhelStandardLibraryNamespaces
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.analysis.PhelSymbolAnalyzer
import org.phellang.language.psi.analysis.PhelTopLevelForm
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.files.filesSpelling
import org.phellang.language.psi.references.PhelNamespaceResolver
import org.phellang.language.psi.utils.PhelPsiUtils

/** The places that a new name for an alias or a namespace would break, or give another meaning. */
internal class PhelQualifierConflictFinder(private val renamed: PhelSymbol, private val newName: String) {

    private val newLastPart = PhelNamespaceNames.extractShortNamespace(newName)

    fun find(uses: List<PhelSymbol>): List<PhelRenameConflict> {
        val file = renamed.containingFile as? PhelFile ?: return emptyList()
        val aliased = specsOf(file).firstOrNull { it.aliasSymbol === renamed }
        val conflicts = if (aliased == null) conflictsOfNamespace() else conflictsOfAlias(aliased, newName, file, "alias")

        return conflicts + uses.filter(::wouldGoToPhp)
            .map { PhelRenameConflict(it, "This ${emphasized(it.text)} would go to PHP") }
    }

    private fun wouldGoToPhp(use: PhelSymbol): Boolean {
        val qualifier = PhelPsiUtils.getQualifier(use) ?: return false
        val newQualifier = if (isSameNamespace(qualifier, renamed.text)) newName else newLastPart

        return goesToPhp(use, newQualifier) && !goesToPhp(use, qualifier)
    }

    /** `php/run` always does, `(Util/run 1)` calls a method of the class `Util`: also when a namespace has that alias. */
    private fun goesToPhp(use: PhelSymbol, qualifier: String): Boolean = when {
        qualifier == PhelNamespaceNames.PHP_INTEROP_QUALIFIER -> !PhelFormWalker.isQuotedData(use)
        else -> PhelInteropShorthands.isInteropClassName(qualifier) && PhelParameterAnalyzer.isCalled(use)
    }

    private fun conflictsOfNamespace(): List<PhelRenameConflict> {
        val project = renamed.project
        if (isSameNamespace(renamed.text, newName)) return emptyList()

        val declarations = PhelNamespaceResolver.declarationsOf(project, newName).ifEmpty {
            if (PhelStandardLibraryNamespaces.isStandardLibrary(newName)) listOf(renamed) else emptyList()
        }

        return declarations.map { PhelRenameConflict(it, "The namespace ${emphasized(newName)} already exists") } +
                PhelNamespaceFiles.importersOf(project, renamed.text).flatMap { file ->
                    specsOf(file).filter { it.alias == null && isSameNamespace(it.namespace, renamed.text) }
                        .flatMap { conflictsOfAlias(it, newLastPart, file, "namespace") }
                }
    }

    /** [spec] is one of the requires of [file], and [newAlias] what calls would have before the `/` for it. */
    private fun conflictsOfAlias(spec: Spec, newAlias: String, file: PhelFile, noun: String): List<PhelRenameConflict> {
        if (newAlias == nameOf(spec)) return emptyList()

        val others = specsOf(file).filter { nameOf(it) == newAlias && !isSameNamespace(it.namespace, spec.namespace) }
        if (others.isNotEmpty()) {
            return others.map {
                PhelRenameConflict(it.aliasSymbol ?: it.namespaceSymbol, "The alias ${emphasized(newAlias)} already names ${emphasized(it.namespace)}")
            }
        }

        // Without a require, a qualifier is the full name of a namespace.
        if (isSameNamespace(newAlias, spec.namespace)) return emptyList()
        if (!PhelNamespaceFiles.isDeclaredInProject(file.project, newAlias)) return emptyList()

        return symbolsWithQualifier(newAlias, file)
            .filterNot { PhelSymbolAnalyzer.isDefinition(it) || PhelFormWalker.isQuotedData(it) }
            .map { PhelRenameConflict(it, "This ${emphasized(newAlias)} would mean the renamed $noun") }
            .toList()
    }

    private fun symbolsWithQualifier(qualifier: String, file: PhelFile): Sequence<PhelSymbol> =
        filesSpelling(file.project, PhelNamespaceFiles.filesSharingNamespaceOf(file).asSequence(), qualifier)
            .flatMap(PhelTopLevelForm::allIn)
            .flatMap(PhelTopLevelForm::symbols)
            .filter { PhelPsiUtils.getQualifier(it) == qualifier }

    private fun specsOf(file: PhelFile): List<Spec> =
        PhelRequireClauseAnalyzer.specsOf(PhelNamespaceUtils.environmentDeclaration(file))

    private fun nameOf(spec: Spec): String = spec.alias ?: spec.defaultAlias

    private fun isSameNamespace(one: String, other: String): Boolean =
        PhelStandardLibraryNamespaces.declaredNameOf(one) == PhelStandardLibraryNamespaces.declaredNameOf(other)
}
