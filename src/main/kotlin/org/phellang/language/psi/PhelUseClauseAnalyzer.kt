package org.phellang.language.psi

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.utils.PhelPsiUtils

/**
 * Reads `(:use ...)` clauses, which import PHP classes and no Phel namespaces.
 *
 * After `(:use Doctrine.ORM.EntityManager DateTime :as Date)` one writes `EntityManager/create` and `(Date. ...)`.
 * A `\` is the older spelling of the dot.
 */
internal object PhelUseClauseAnalyzer {
    /**
     * One class of a clause. [nameSource] is the symbol that [shortName] comes from: the alias, or the class itself.
     */
    class Import(val classSymbol: PhelSymbol, val shortName: String, val nameSource: PhelSymbol) {
        val className: String = classSymbol.text

        /** The name PHP has for it: `\Foo\Bar` for `Foo.Bar`. */
        val fqn: String get() = "\\" + className.removePrefix("\\").replace('.', '\\')
    }

    /** `Phel.Compiler.CompilerFacade` -> `CompilerFacade`. Null when [text] has no class name. */
    fun extractShortClassName(text: String): String? = text.split('.', '\\').last().ifEmpty { null }

    /**
     * The name PHP has for each short name: `\Foo\Bar` for the `Bar` of `(:use Foo.Bar)`.
     * Of two classes with one short name the first wins.
     */
    fun buildUseFqnIndex(nsDeclaration: PhelList?): Map<String, String> {
        val index = mutableMapOf<String, String>()
        for (import in imports(nsDeclaration)) {
            index.putIfAbsent(import.shortName, import.fqn)
        }
        return index
    }

    /** True for a symbol in a `(:use ...)` clause. */
    fun isUseClassSymbol(symbol: PhelSymbol): Boolean {
        val clause = PsiTreeUtil.getParentOfType(symbol, PhelList::class.java) ?: return false
        val forms = clause.forms
        if (forms.isEmpty()) return false

        if ((forms[0] as? PhelKeyword)?.text != ":use") return false

        return forms.drop(1).any { it === symbol || PsiTreeUtil.isAncestor(it, symbol, false) }
    }

    /** True for the `App.Foo` of a `(:use App.Foo :as F)`, but not for the `F`. */
    fun isImportedClass(symbol: PhelSymbol): Boolean {
        val clause = PsiTreeUtil.getParentOfType(symbol, PhelList::class.java) ?: return false

        return isUseClassSymbol(symbol) && importsOf(clause).any { it.classSymbol === symbol }
    }

    fun imports(nsDeclaration: PhelList?): List<Import> =
        nsDeclaration?.let(PhelNamespaceForm::findUseForms).orEmpty().flatMap(::importsOf)

    fun importsOf(clause: PhelList): List<Import> {
        val forms = PhelPsiUtils.activeForms(clause)

        return forms.indices.mapNotNull { index ->
            if (isAliasKeyword(forms.getOrNull(index - 1))) return@mapNotNull null
            val classSymbol = PhelPsiUtils.asSymbol(forms[index]) ?: return@mapNotNull null
            val alias = PhelPsiUtils.asSymbol(forms.getOrNull(index + 2)?.takeIf { isAliasKeyword(forms[index + 1]) })

            Import(classSymbol, alias?.text ?: extractShortClassName(classSymbol.text) ?: return@mapNotNull null, alias ?: classSymbol)
        }
    }

    private fun isAliasKeyword(form: PhelForm?): Boolean = (form as? PhelKeyword)?.text == ":as"
}
