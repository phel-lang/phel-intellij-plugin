package org.phellang.integration.annotator

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import org.phellang.core.highlighting.PhelAnnotationConstants.COMMENTED_OUT_FORM
import org.phellang.integration.PhelIntegrationTestCase

/** `#_` discards the form behind it, which is grey as a whole. */
class PhelFormCommentHighlightingTest : PhelIntegrationTestCase() {

    private fun highlightsIn(source: String): List<HighlightInfo> {
        myFixture.configureByText("a.phel", source)

        return myFixture.doHighlighting().filter { it.forcedTextAttributesKey != null }
    }

    /** The code between `«` and `»` is grey, and nothing else. */
    private fun assertGrey(marked: String) {
        val code = marked.replace("«", "").replace("»", "")
        val grey = highlightsIn(code).filter { it.forcedTextAttributesKey == COMMENTED_OUT_FORM }
            .flatMap { it.startOffset until it.endOffset }.toSet()

        val shown = code.indices.joinToString("") { offset ->
            val opening = if (offset in grey && offset - 1 !in grey) "«" else ""
            val closing = if (offset in grey && offset + 1 !in grey) "»" else ""
            opening + code[offset] + closing
        }
        assertEquals(marked, shown)
    }

    fun testTheFormBehindItIsGreyWhateverItIs() {
        for (form in listOf("alpha", "+", "\"b\"", "(alpha beta)", "[alpha]", "{:a alpha}", "#{alpha}", "#(+ alpha)", "'alpha", "^{:m 1} alpha")) {
            assertGrey("(list #_«$form» gamma)")
        }
    }

    fun testItWorksInEveryContainerAndOutsideOfOne() {
        assertGrey("#_«alpha» beta")
        assertGrey("[#_«alpha» beta]")
        assertGrey("{#_«alpha» beta :k v}")
    }

    fun testTwoInARowDiscardTwoForms() = assertGrey("(list #_#_«alpha» «beta» gamma)")

    fun testOneInsideADiscardedForm() = assertGrey("(list #_«(a #_b c)» d)")

    /** No name in it has a color of its own. Painting each one grey would look the same and cost more. */
    fun testAFormIsPaintedOnce() {
        val source = "#_(defn alpha [x] {:a (inc x) :b [1 2 3]})\n[#_#_beta \"b\" 1]"

        assertSameElements(highlightsIn(source).map { it.text }, "(defn alpha [x] {:a (inc x) :b [1 2 3]})", "beta", "\"b\"")
    }

    fun testNothingElseIsGrey() {
        assertGrey("(list alpha beta)")
        assertGrey("(list \"#_\" beta)")
    }
}
