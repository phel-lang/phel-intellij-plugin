package org.phellang.integration.editor

import org.phellang.integration.PhelIntegrationTestCase

/**
 * End-to-end coverage of the nine registered paredit actions, driven through the real action system
 * (`performEditorAction`) so registration, the handler and the operation are all exercised. Each
 * case pins the observed before -> after so a regression that silently rewrites the user's source
 * fails loudly. Behaviour was captured from the shipped actions, not assumed.
 */
class PhelPareditActionsTest : PhelIntegrationTestCase() {

    private fun run(actionId: String, before: String, after: String) {
        myFixture.configureByText("a.phel", before)
        myFixture.performEditorAction(actionId)
        myFixture.checkResult(after)
    }

    /** The action finds nothing to do and leaves the source untouched. */
    private fun noOp(actionId: String, source: String) {
        run(actionId, source, source.replace("<caret>", ""))
    }

    // --- Slurp forward ---

    fun testSlurpForwardPullsTheFollowingFormIn() {
        run("Phel.Paredit.SlurpForward", "(x (a<caret>) b)", "(x (a b))")
        run("Phel.Paredit.SlurpForward", "(a<caret>) b", "(a b)")
        run("Phel.Paredit.SlurpForward", "[a {:b<caret>} c]", "[a {:b c}]")
    }

    /** With nothing left to pull in, the form around it takes the next one, closing bracket and all. */
    fun testSlurpForwardAtTheEndOfAFormSlurpsIntoTheOuterOne() {
        run("Phel.Paredit.SlurpForward", "(a (b<caret>)) c", "(a (b) c)")
        run("Phel.Paredit.SlurpForward", "(a [b<caret>]) c", "(a [b] c)")
    }

    /** These brackets come with a form of their own around them, whose siblings are the ones to take. */
    fun testSlurpForwardIntoASetAFunctionAndAReaderConditional() {
        run("Phel.Paredit.SlurpForward", "(f #{a<caret>} b) c", "(f #{a b}) c")
        run("Phel.Paredit.SlurpForward", "(map #(inc<caret>) xs) c", "(map #(inc xs)) c")
        run("Phel.Paredit.SlurpForward", "(f #?(:phel<caret>) 1) c", "(f #?(:phel 1)) c")
        run("Phel.Paredit.SlurpForward", "(f #?@(:phel<caret>) [1]) c", "(f #?@(:phel [1])) c")
    }

    /** `#_` goes on discarding the form it is written before, and nothing else. */
    fun testSlurpForwardPassesOverADiscardedForm() {
        run("Phel.Paredit.SlurpForward", "(a (b<caret>) #_c d)", "(a (b #_c d))")
        run("Phel.Paredit.SlurpForward", "(a (b<caret>) #_#_c d e)", "(a (b #_#_c d e))")
        noOp("Phel.Paredit.SlurpForward", "(a (b<caret>) #_c)")
    }

    fun testSlurpForwardIsANoOpWithNothingToSlurp() {
        noOp("Phel.Paredit.SlurpForward", "(a<caret>)")
        noOp("Phel.Paredit.SlurpForward", "(x (a<caret>))")
    }

    // --- Barf forward ---

    fun testBarfForwardEjectsTheLastFormToTheRight() {
        run("Phel.Paredit.BarfForward", "(a<caret> b)", "(a) b")
    }

    fun testBarfForwardOnANestedForm() {
        run("Phel.Paredit.BarfForward", "(a (b c<caret>))", "(a (b) c)")
    }

    fun testBarfForwardLeavesADiscardedFormDiscarded() {
        run("Phel.Paredit.BarfForward", "(a b<caret> #_c)", "(a) b #_c")
        noOp("Phel.Paredit.BarfForward", "(a<caret> #_#_b c)")
    }

    fun testBarfForwardIsANoOpOnASingleElementForm() {
        noOp("Phel.Paredit.BarfForward", "(a<caret>)")
    }

    fun testBarfForwardIsANoOpOnAnEmptyForm() {
        noOp("Phel.Paredit.BarfForward", "(<caret>)")
    }

    // --- Slurp backward ---

    fun testSlurpBackwardPullsThePrecedingFormIn() {
        run("Phel.Paredit.SlurpBackward", "(a (b<caret>))", "((a b))")
        run("Phel.Paredit.SlurpBackward", "a (b<caret>)", "(a b)")
        run("Phel.Paredit.SlurpBackward", "(f a '(b<caret>))", "(f '(a b))")
    }

    fun testSlurpBackwardAtTheStartOfAFormSlurpsIntoTheOuterOne() {
        run("Phel.Paredit.SlurpBackward", "a ((b<caret>))", "(a (b))")
        run("Phel.Paredit.SlurpBackward", "a ([b<caret>])", "(a [b])")
    }

    fun testSlurpBackwardIntoASetTakesItsQuoteAlong() {
        run("Phel.Paredit.SlurpBackward", "(f a #{b<caret>})", "(f #{a b})")
        run("Phel.Paredit.SlurpBackward", "(f a '#{b<caret>})", "(f '#{a b})")
    }

    fun testSlurpBackwardPassesOverADiscardedForm() {
        run("Phel.Paredit.SlurpBackward", "(f a #_b (c<caret>))", "(f (a #_b c))")
        noOp("Phel.Paredit.SlurpBackward", "(#_b (c<caret>))")
    }

    fun testSlurpBackwardIsANoOpWithNothingBefore() {
        noOp("Phel.Paredit.SlurpBackward", "((b<caret>))")
    }

    // --- Barf backward ---

    fun testBarfBackwardEjectsTheFirstFormToTheLeft() {
        run("Phel.Paredit.BarfBackward", "(a<caret> b)", "a (b)")
    }

    fun testBarfBackwardOnANestedForm() {
        run("Phel.Paredit.BarfBackward", "(a (b<caret> c))", "(a b (c))")
    }

    fun testBarfBackwardLeavesADiscardedFormDiscarded() {
        run("Phel.Paredit.BarfBackward", "(a<caret> #_b c)", "a #_b (c)")
    }

    // --- Splice ---

    fun testSpliceRemovesTheEnclosingListDelimiters() {
        run("Phel.Paredit.Splice", "(a (b<caret> c) d)", "(a b c d)")
    }

    fun testSpliceRemovesVectorDelimiters() {
        run("Phel.Paredit.Splice", "(a [b<caret> c] d)", "(a b c d)")
    }

    fun testSpliceRemovesMapDelimiters() {
        run("Phel.Paredit.Splice", "(a {b<caret> c} d)", "(a b c d)")
    }

    fun testAPrefixStaysWithItsList() {
        run("Phel.Paredit.Splice", "(f '(a<caret> b))", "(f 'a b)")
        run("Phel.Paredit.Splice", "(f ^:m [a<caret> b])", "(f ^:m a b)")
        run("Phel.Paredit.BarfBackward", "(f '(a<caret> b))", "(f a '(b))")
        run("Phel.Paredit.BarfForward", "(f '(a<caret> b))", "(f '(a) b)")
    }

    fun testTheNamespaceOfAMapMovesWithItsBrace() {
        run("Phel.Paredit.Splice", "(f #:app{:a<caret> 1} y)", "(f :a 1 y)")
        run("Phel.Paredit.BarfBackward", "(f #:app{:a<caret> 1 :b 2})", "(f :a #:app{1 :b 2})")
        run("Phel.Paredit.BarfForward", "(f #:app{:a<caret> 1 :b 2})", "(f #:app{:a 1 :b} 2)")
    }

    fun testSpliceAtTopLevel() {
        run("Phel.Paredit.Splice", "(a<caret> b)", "a b")
    }

    fun testSpliceOnAnEmptyFormRemovesIt() {
        run("Phel.Paredit.Splice", "(<caret>)", "")
    }

    fun testSpliceIsANoOpOutsideAnyForm() {
        noOp("Phel.Paredit.Splice", "a<caret>")
    }

    // --- Raise ---

    fun testRaiseReplacesTheContainerWithTheFormAtCaret() {
        run("Phel.Paredit.Raise", "(a (b<caret>) c)", "(b)")
    }

    fun testRaiseFromInsideAVector() {
        run("Phel.Paredit.Raise", "[a (b<caret>) c]", "(b)")
    }

    /** Only the brackets right around the form go. */
    fun testRaiseKeepsTheFormsFurtherOut() {
        run("Phel.Paredit.Raise", "(x (a ba<caret>r) c)", "(x bar c)")
        run("Phel.Paredit.Raise", "(x '#{a ba<caret>r} c)", "(x bar c)")
        run("Phel.Paredit.Raise", "(a ba<caret>r)", "bar")
    }

    fun testRaiseKeepsThePrefixOfTheForm() {
        run("Phel.Paredit.Raise", "(f (g @coun<caret>ter))", "(f @counter)")
        run("Phel.Paredit.Raise", "(f (g '^:m na<caret>me x))", "(f '^:m name)")
        run("Phel.Paredit.Raise", "(f [g ~na<caret>me])", "(f ~name)")
    }

    fun testRaiseTakesTheWholeOfAQualifiedName() {
        run("Phel.Paredit.Raise", "(f (g st<caret>r/join))", "(f str/join)")
        run("Phel.Paredit.Raise", "(f (g @st<caret>r/join))", "(f @str/join)")
    }

    fun testRaiseIsANoOpOnATopLevelForm() {
        noOp("Phel.Paredit.Raise", "(a<caret>)")
    }

    /** Without the `#_` it would start to run. */
    fun testRaiseLeavesADiscardedFormWhereItIs() {
        noOp("Phel.Paredit.Raise", "(f (g #_(x<caret>) y))")
        noOp("Phel.Paredit.Raise", "(f (g #_ @coun<caret>ter y))")
        run("Phel.Paredit.Raise", "(f #_(g na<caret>me y))", "(f #_name)")
    }

    // --- Wrap ---

    fun testWrapParenWrapsTheFormAtCaret() {
        run("Phel.Paredit.WrapParen", "foo<caret>", "(foo)")
    }

    fun testWrapParenWrapsTheWholeOfAQualifiedName() {
        run("Phel.Paredit.WrapParen", "st<caret>r/join", "(str/join)")
    }

    fun testWrapParenWrapsAWholeList() {
        run("Phel.Paredit.WrapParen", "(a b<caret>)", "((a b))")
    }

    fun testWrapBracketWrapsInSquareBrackets() {
        run("Phel.Paredit.WrapBracket", "foo<caret>", "[foo]")
    }

    fun testWrapBraceWrapsInBraces() {
        run("Phel.Paredit.WrapBrace", "foo<caret>", "{foo}")
    }
}
