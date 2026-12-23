package org.phellang.language.psi

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Reads the `(:use ...)` clauses of a file's `(ns ...)` form. Phel's `:use` brings PHP *classes*
 * (not Phel namespaces) into scope under their short name or the one `:as` gives: after
 * `(:use Doctrine.ORM.EntityManager DateTime :as Date)` one writes `EntityManager/create` and `(Date. ...)`.
 * A `\` between the parts of a name is the older spelling of the dot.
 *
 * Pure computation: [PhelNamespaceUtils] owns the per-file caching and delegates here.
 */
internal object PhelUseClauseAnalyzer {
    /** One class of a `:use` clause. [nameSource] is what gives it its [shortName]: the alias, or the class itself. */
    class Import(val classSymbol: PhelSymbol, val shortName: String, val nameSource: PhelSymbol) {
        val className: String = classSymbol.text
    }

    /** The names the classes of the file's `(:use ...)` clauses are written with. */
    fun computeUsedClasses(file: PhelFile): Set<String> = imports(file).mapTo(mutableSetOf()) { it.shortName }

    /** `Phel.Compiler.CompilerFacade` -> `CompilerFacade`. Null when [text] has no class name. */
    fun extractShortClassName(text: String): String? = text.split('.', '\\').last().ifEmpty { null }

    /**
     * The file's `(:use ...)` entries indexed as short class name -> fully-qualified name, the way PHP
     * writes it (`Foo.Bar` -> `\Foo\Bar`).
     *
     * First entry wins on a duplicate short name: that case is already broken, and first-wins
     * keeps this agreeing with go-to-definition.
     */
    fun buildUseFqnIndex(file: PhelFile): Map<String, String> {
        val index = mutableMapOf<String, String>()
        for (import in imports(file)) {
            index.putIfAbsent(import.shortName, "\\" + import.className.removePrefix("\\").replace('.', '\\'))
        }
        return index
    }

    /**
     * True when [symbol] is one of the names in a `(:use ...)` clause, not the `:use`
     * keyword itself. Wires go-to-definition from the imported class name to its PHP declaration.
     */
    fun isUseClassSymbol(symbol: PhelSymbol): Boolean {
        val clause = PsiTreeUtil.getParentOfType(symbol, PhelList::class.java) ?: return false
        val forms = clause.forms
        if (forms.isEmpty()) return false

        if (PhelPsiUtils.asKeyword(forms[0])?.text != ":use") return false

        return forms.drop(1).any { it === symbol || PsiTreeUtil.isAncestor(it, symbol, false) }
    }

    private fun imports(file: PhelFile): List<Import> {
        // The namespace's, which for an `in-ns` file is in another file.
        val nsDeclaration = PhelNamespaceUtils.environmentDeclaration(file) ?: return emptyList()

        return PhelNamespaceUtils.findUseForms(nsDeclaration).flatMap(::importsOf)
    }

    fun importsOf(clause: PhelList): List<Import> {
        val forms = PhelPsiUtils.activeForms(clause)

        return forms.indices.mapNotNull { index ->
            if (isAliasKeyword(forms.getOrNull(index - 1))) return@mapNotNull null
            val classSymbol = PhelPsiUtils.asSymbol(forms[index]) ?: return@mapNotNull null
            val alias = PhelPsiUtils.asSymbol(forms.getOrNull(index + 2)?.takeIf { isAliasKeyword(forms[index + 1]) })

            Import(classSymbol, alias?.text ?: extractShortClassName(classSymbol.text) ?: return@mapNotNull null, alias ?: classSymbol)
        }
    }

    private fun isAliasKeyword(form: PhelForm?): Boolean = PhelPsiUtils.asKeyword(form)?.text == ":as"
}
