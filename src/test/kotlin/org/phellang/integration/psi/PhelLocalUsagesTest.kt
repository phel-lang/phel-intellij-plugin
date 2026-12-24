package org.phellang.integration.psi

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiPolyVariantReference
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol

/** A parameter or a `let` name is used in its own form only, whatever else in the file has the same name. */
class PhelLocalUsagesTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    /** Every `x` of [source], in document order. */
    private fun occurrencesIn(source: String): List<PhelSymbol> {
        val file = myFixture.configureByText("local_usages${fileIndex++}.phel", "(ns app.locals)\n$source\n")

        return PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java).filter { it.text == "x" }
    }

    private fun targetsOf(symbol: PhelSymbol): List<PsiElement?> =
        (symbol.reference as PsiPolyVariantReference).multiResolve(false).map { it.element }

    fun testFindUsagesOfAParameterStaysInItsFunction() {
        val (parameter, use) = occurrencesIn("(defn f [x] x)\n(defn g [x] (inc x))\n(defn h [] x)")

        assertEquals(listOf<PsiElement>(use), ReferencesSearch.search(parameter).findAll().map { it.element })
    }

    fun testAnUnusedParameterHasNoUsages() {
        val (parameter) = occurrencesIn("(defn f [x] 1)\n(defn g [x] x)")

        assertEmpty(targetsOf(parameter))
    }

    fun testAUseLeadsToItsOwnParameterOnly() {
        val (_, _, parameter, use) = occurrencesIn("(defn f [x] x)\n(defn g [x] x)")

        assertEquals(listOf<PsiElement?>(parameter), targetsOf(use))
    }

    fun testALocalHidesADefinitionOfTheSameName() {
        val (definition, parameter, use, free) = occurrencesIn("(def x 1)\n(defn f [x] x)\n(defn g [] x)")

        assertEquals(listOf<PsiElement?>(parameter), targetsOf(use))
        assertEquals(listOf<PsiElement?>(free), targetsOf(definition))
    }

    /** A `letfn` function is called from the ones next to it, outside its own form. */
    fun testAFunctionOfALetfnIsUsedInTheOthers() {
        val (call, function, body) = occurrencesIn("(defn f [] (letfn [(g [] (x)) (x [] 1)] (x)))\n(defn h [] (x))")

        assertSameElements(targetsOf(function), call, body)
    }

    /** `'x` is a name to compare with, whatever `x` holds. */
    fun testAQuotedNameIsNoUseOfALocal() {
        val (parameter, use, quoted, unquoted) = occurrencesIn("(defn f [x] (= x 'x `(a ~x)))")

        assertSameElements(targetsOf(parameter), use, unquoted)
        assertDoesntContain(targetsOf(quoted), parameter)
    }

    /** `u/x` names something in another namespace. */
    fun testAQualifiedNameIsNoUseOfALocal() {
        val (parameter, use) = occurrencesIn("(defn f [x] (u/x x))")

        assertEquals(listOf<PsiElement?>(use), targetsOf(parameter))
    }
}
