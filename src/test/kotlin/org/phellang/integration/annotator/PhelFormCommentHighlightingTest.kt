package org.phellang.integration.annotator

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.annotator.analyzers.PhelCommentAnalyzer
import org.phellang.core.highlighting.PhelAnnotationConstants.COMMENTED_OUT_FORM
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol

/** `#_` discards the next form, whatever it is: an operator symbol or a `"#_"` string is no exception. */
class PhelFormCommentHighlightingTest : PhelIntegrationTestCase() {

    fun testPlainSymbolIsDiscarded() = assertDiscarded("(list #_alpha beta)", "alpha")

    fun testStackedDiscardsDropTwoForms() =
        assertDiscarded("(list #_#_alpha beta gamma)", "alpha", "beta")

    fun testCompoundFormDiscardsEverythingInside() =
        assertDiscarded("(list #_(alpha beta) gamma)", "alpha", "beta")

    fun testVectorFormIsDiscarded() = assertDiscarded("(list #_[alpha] beta)", "alpha")

    fun testMapFormIsDiscarded() = assertDiscarded("(list #_{:a alpha} beta)", "alpha")

    fun testSetFormIsDiscarded() = assertDiscarded("(list #_#{alpha} beta)", "alpha")

    fun testAnonFnFormIsDiscarded() = assertDiscarded("(list #_#(+ alpha) beta)", "+", "alpha")

    /** `+` is not a word, yet it is the form that is discarded. */
    fun testOperatorSymbolIsDiscarded() = assertDiscarded("(list #_+ beta)", "+")

    fun testFormCommentInsideStringDiscardsNothing() = assertDiscarded("(list \"#_\" beta)")

    fun testQuotedFormIsDiscarded() = assertDiscarded("(list #_'alpha beta)", "alpha")

    /** Metadata binds to the form it annotates, so `#_` drops both together. */
    fun testMetadataAnnotatedFormIsDiscarded() =
        assertDiscarded("(list #_^{:m 1} alpha beta)", "alpha")

    fun testTopLevelDiscardOutsideAnyList() = assertDiscarded("#_alpha beta", "alpha")

    fun testDiscardInsideVectorContainer() = assertDiscarded("[#_alpha beta]", "alpha")

    fun testDiscardInsideMapContainer() = assertDiscarded("{#_alpha beta :k v}", "alpha")

    fun testNestedDiscardInsideDiscardedForm() =
        assertDiscarded("(list #_(a #_b c) d)", "a", "b", "c")

    fun testAFormIsPaintedOnceAndNotForEachElementInIt() {
        myFixture.configureByText("a.phel", "#_(defn alpha [x] {:a (inc x) :b [1 2 3]})\n(list #_#_beta \"b\" gamma)")

        val painted = myFixture.doHighlighting().filter { it.forcedTextAttributesKey == COMMENTED_OUT_FORM }

        assertSameElements(painted.map { it.text }, "(defn alpha [x] {:a (inc x) :b [1 2 3]})", "beta", "\"b\"")
    }

    fun testFileWithoutAnyDiscardGreysNothing() = assertDiscarded("(list alpha beta)")

    private fun assertDiscarded(source: String, vararg expected: String) {
        val file = myFixture.configureByText("a.phel", source)
        val symbols = PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java)

        val analyzerVerdict = symbols
            .filter { PhelCommentAnalyzer.discardedFormAround(it) != null }
            .map { it.text }
        assertEquals("analyzer verdict for `$source`", expected.toList(), analyzerVerdict)

        val greyed = myFixture.doHighlighting()
            .filter { it.forcedTextAttributesKey == COMMENTED_OUT_FORM }
            .map { it.startOffset..it.endOffset }
        val greyedSymbols = symbols
            .filter { symbol -> greyed.any { symbol.textRange.startOffset in it && symbol.textRange.endOffset in it } }
            .map { it.text }
        assertEquals("annotator highlighting for `$source`", expected.toList(), greyedSymbols)
    }
}
