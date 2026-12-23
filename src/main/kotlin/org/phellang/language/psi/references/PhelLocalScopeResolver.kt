package org.phellang.language.psi.references

import com.intellij.openapi.util.Key
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.CachedValue
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSpecialForms
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.PhelVec
import org.phellang.language.psi.analysis.PhelDestructuringAnalyzer
import org.phellang.language.psi.analysis.PhelFormWalker
import org.phellang.language.psi.analysis.PhelNamedLocals
import org.phellang.language.psi.analysis.PhelParameterAnalyzer
import org.phellang.language.psi.utils.PhelPsiUtils
import org.phellang.language.psi.utils.cachedPerPsi

/**
 * Resolves a symbol to a binding introduced in an enclosing scope: a `let`-like binding vector, or a
 * function's parameter vector.
 */
internal object PhelLocalScopeResolver {

    private val PARAMETERS_BY_NAME_KEY: Key<CachedValue<Map<String, List<PsiElement>>>> =
        Key.create("phel.parametersByName")

    /** The nearest enclosing binding or parameter that declares [symbolName], or null. */
    fun resolve(symbol: PhelSymbol, symbolName: String): PsiElement? =
        PhelFormWalker.enclosingCalls(symbol).firstNotNullOfOrNull { call ->
            findInLetBindings(call, symbolName) ?: (call as? PhelList)?.let { findInFunction(it, symbol, symbolName) }
        }

    /**
     * Every parameter named [symbolName] anywhere in [file], in document order: polyvariant resolve
     * shows them all.
     *
     * A whole file is answered from [parametersByName], built once per file version: every unqualified
     * resolve asks this of its own file, and walking every list per symbol was most of what a resolve
     * still cost once the definitions were cached.
     */
    fun findAllParametersIn(file: PsiElement, symbolName: String): List<PsiElement> {
        if (file is PsiFile) return parametersByName(file)[symbolName].orEmpty()

        return PsiTreeUtil.findChildrenOfType(file, PhelList::class.java)
            .flatMap { list -> parametersOf(list) }
            .filter { symbolName == it.text }
    }

    private fun parametersByName(file: PsiFile): Map<String, List<PsiElement>> =
        cachedPerPsi(file, PARAMETERS_BY_NAME_KEY) {
            PsiTreeUtil.findChildrenOfType(file, PhelList::class.java)
                .flatMap { list -> parametersOf(list) }
                .groupBy { it.text }
        }

    /**
     * The binding named [symbolName] in [letForm]'s binding vector.
     *
     * Only forms whose second element is a `[name value …]` vector are relevant. `catch` was once
     * listed here but its second element is the exception class, so it never matched; `when-let` was
     * missing, so its bindings failed to resolve. The shared [PhelSpecialForms.LET_LIKE] set fixes both.
     */
    private fun findInLetBindings(letForm: PsiElement, symbolName: String): PsiElement? {
        if (PhelFormWalker.headText(letForm) !in PhelSpecialForms.LET_LIKE) return null

        val bindingsVec = PhelPsiUtils.activeForms(letForm).getOrNull(1) as? PhelVec ?: return null

        // A pattern may destructure, so every name it introduces is a candidate. Reading the first
        // symbol found inside the entry used to resolve only `a` of `[a b]`.
        return PhelDestructuringAnalyzer.letBoundSymbols(bindingsVec)
            .firstOrNull { symbolName == PhelDestructuringAnalyzer.localNameOf(it) }
    }

    /** A parameter hides the function's own name, `(fn x [x] x)`, so the parameters are asked first. */
    private fun findInFunction(list: PhelList, symbol: PhelSymbol, symbolName: String): PsiElement? =
        PhelParameterAnalyzer.parameterVectorsAround(symbol, list)
            .flatMap(PhelDestructuringAnalyzer::parameterSymbols)
            .firstOrNull { symbolName == PhelDestructuringAnalyzer.localNameOf(it) }
            ?: PhelNamedLocals.of(list).firstOrNull { it.text == symbolName }

    /** The parameters a function-defining form declares, in all its arities, destructured ones included. */
    private fun parametersOf(list: PhelList): List<PhelSymbol> {
        if (!PhelParameterAnalyzer.declaresParameters(list)) return emptyList()

        return PhelParameterAnalyzer.parameterVectorsOf(list).flatMap(PhelDestructuringAnalyzer::parameterSymbols)
    }
}
