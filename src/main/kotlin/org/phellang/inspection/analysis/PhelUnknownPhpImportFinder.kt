package org.phellang.inspection.analysis

import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.PsiSearchScopeUtil
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelUseClauseAnalyzer
import org.phellang.language.psi.analysis.PhelReadForms
import org.phellang.language.psi.references.PhpIndexBridge

/** The classes that the `(:use ...)` of an `ns` form imports although PHP does not have them. */
internal object PhelUnknownPhpImportFinder {

    fun unknownClassesIn(nsDeclaration: PhelList): List<PhelSymbol> =
        PhelUseClauseAnalyzer.imports(nsDeclaration)
            .filter { !mayBeOfPhel(it.fqn) && PhpIndexBridge.hasClassOrConstant(nsDeclaration.project, it.fqn) == false }
            .map { it.classSymbol }
            .filter(PhelReadForms::isRead)

    /**
     * Phel makes the class `\my_app\model\User` of a `defrecord` in `my-app.model`, perhaps in a library. Its own
     * classes, such as `\Phel\Lang\Symbol`, are unknown here when it is installed outside the project.
     */
    private fun mayBeOfPhel(fqn: String): Boolean =
        fqn.lastIndexOf('\\') > 0 && fqn[1].isLowerCase() || "$fqn\\".startsWith("\\Phel\\")

    /**
     * The only class with the short name of [symbol], as an import names it. One of the project goes before those of
     * libraries and of PHP's extensions, such as `Couchbase\User`.
     */
    fun suggestionFor(symbol: PhelSymbol): String? {
        val shortName = PhelUseClauseAnalyzer.extractShortClassName(symbol.text) ?: return null
        val classes = PhpIndexBridge.findClassesByName(symbol.project, shortName)
        val project = GlobalSearchScope.projectScope(symbol.project)

        return classes.filter { PsiSearchScopeUtil.isInScope(project, it) }.ifEmpty { classes }
            .mapNotNull(PhpIndexBridge::fqnOf)
            .distinct()
            .singleOrNull()
            ?.removePrefix("\\")
            ?.replace('\\', '.')
    }
}
