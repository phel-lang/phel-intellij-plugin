package org.phellang.integration.editor

import com.intellij.codeInsight.CodeInsightSettings
import com.intellij.codeInsight.editorActions.TypedHandlerDelegate
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import org.phellang.integration.PhelIntegrationTestCase

class PhelTypingTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun assertTyping(source: String, typed: Char, expected: String) {
        myFixture.configureByText("typing${fileIndex++}.phel", source)
        myFixture.type(typed)
        val typedText = StringBuilder(myFixture.editor.document.text).insert(myFixture.caretOffset, "<caret>")
        assertEquals(expected, typedText.toString())
    }

    fun testAnOpeningBracketIsClosed() {
        assertTyping("<caret>", '(', "(<caret>)")
        assertTyping("(def a <caret>)", '[', "(def a [<caret>])")
        assertTyping("(def a <caret>)", '{', "(def a {<caret>})")
        assertTyping("(foo <caret> bar)", '(', "(foo (<caret>) bar)")
        assertTyping("(foo <caret>\n  bar)", '(', "(foo (<caret>)\n  bar)")
        assertTyping("(foo <caret>; note\n  bar)", '(', "(foo (<caret>); note\n  bar)")
    }

    /** The plugin's own handler ends the round, so it has to be the last one. */
    fun testTheHandlersOfOtherPluginsSeeATypedBracket() {
        val seen = mutableListOf<Char>()
        val other = object : TypedHandlerDelegate() {
            override fun charTyped(c: Char, project: Project, editor: Editor, file: PsiFile): Result {
                seen += c
                return Result.CONTINUE
            }
        }
        TypedHandlerDelegate.EP_NAME.point.registerExtension(other, testRootDisposable)

        assertTyping("<caret>", '(', "(<caret>)")

        assertEquals(listOf('('), seen)
    }

    fun testTheBracketOfAPrefixedFormIsClosed() {
        assertTyping("(map #<caret> xs)", '(', "(map #(<caret>) xs)")
        assertTyping("(def a #<caret>)", '{', "(def a #{<caret>})")
        assertTyping("(foo #?<caret>)", '(', "(foo #?(<caret>))")
        assertTyping("(foo #?@<caret>)", '(', "(foo #?@(<caret>))")
        assertTyping("(foo '<caret>)", '(', "(foo '(<caret>))")
    }

    fun testABracketInsideAPrefixedFormIsClosed() {
        assertTyping("(map #(foo <caret>) xs)", '(', "(map #(foo (<caret>)) xs)")
        assertTyping("(foo #?(:phel <caret> :clj 1))", '(', "(foo #?(:phel (<caret>) :clj 1))")
        assertTyping("(def a #{1 <caret>})", '{', "(def a #{1 {<caret>}})")
        assertTyping("(def a #{1 <caret>})", '(', "(def a #{1 (<caret>)})")
    }

    fun testABracketThatAnExtraClosingOneWaitedForIsNotClosed() {
        assertTyping("(foo <caret> bar))", '(', "(foo (<caret> bar))")
        assertTyping("(map #(foo <caret> %)) xs)", '(', "(map #(foo (<caret> %)) xs)")
        assertTyping("(def a #{1 <caret> 2}})", '{', "(def a #{1 {<caret> 2}})")
        assertTyping("(foo <caret> bar)) (baz", '(', "(foo (<caret> bar)) (baz")
    }

    fun testABracketIsClosedWhenTheExtraClosingOneIsOfAnotherKind() {
        assertTyping("(foo <caret> bar))", '[', "(foo [<caret>] bar))")
        assertTyping("(foo #(bar <caret> 1]))", '(', "(foo #(bar (<caret>) 1]))")
    }

    fun testABracketInsideAnOpenFormIsClosedOnce() {
        assertTyping("(when <caret> (foo)", '(', "(when (<caret>) (foo)")
        assertTyping("(foo <caret>", '(', "(foo (<caret>)")
        assertTyping("(foo <caret>", '[', "(foo [<caret>]")
        assertTyping("(a\n(b <caret>)", '(', "(a\n(b (<caret>))")
        assertTyping("(foo #(bar <caret>)", '(', "(foo #(bar (<caret>))")
    }

    /** The bracket is meant to go around that form. */
    fun testABracketRightBeforeAFormIsNotClosed() {
        for (form in listOf("foo", "-1", "1", ":a", "\"a\"", "'a", "(a)", "[a]", "#{a}", "\\a", "@a", "^:a b", "#_a")) {
            assertTyping("<caret>$form", '(', "(<caret>$form")
        }
    }

    fun testABracketThatIsNoCodeIsNotClosed() {
        assertTyping("(print \"a <caret> b\")", '(', "(print \"a (<caret> b\")")
        assertTyping("(re-find #\"a<caret>\" s)", '(', "(re-find #\"a(<caret>\" s)")
        assertTyping("; see <caret>", '(', "; see (<caret>")
        assertTyping("(print \\<caret>)", '(', "(print \\(<caret>)")
    }

    fun testAClosingBracketMovesOverTheOneThatIsThere() {
        assertTyping("(foo<caret>)", ')', "(foo)<caret>")
        assertTyping("(foo #(bar<caret>))", ')', "(foo #(bar)<caret>)")
        assertTyping("(foo<caret>))", ')', "(foo)<caret>)")
        assertTyping("#{1<caret>}", '}', "#{1}<caret>")
        assertTyping("(foo [1<caret>])", ']', "(foo [1]<caret>)")
        assertTyping("(foo (bar<caret>))\n(baz", ')', "(foo (bar)<caret>)\n(baz")
    }

    fun testAClosingBracketIsNoReplacementForOneOfAnotherKind() {
        assertTyping("[(a<caret>)", ')', "[(a)<caret>")
        assertTyping("(let [x (f<caret>)\n  x)", ')', "(let [x (f)<caret>\n  x)")
        assertTyping("(foo [(bar<caret>) (baz])", ')', "(foo [(bar)<caret> (baz])")
        assertTyping("(foo #(bar [1<caret>] (baz))", ']', "(foo #(bar [1]<caret> (baz))")
    }

    fun testAMissingClosingBracketIsTyped() {
        assertTyping("(foo (bar<caret>)", ')', "(foo (bar)<caret>)")
        assertTyping("(foo #(bar<caret>)", ')', "(foo #(bar)<caret>)")
        assertTyping("#(foo (bar<caret>)", ')', "#(foo (bar)<caret>)")
        assertTyping("{:a #{1<caret>}", '}', "{:a #{1}<caret>}")
        assertTyping("(let [x (f (g<caret>)]\n  x)", ')', "(let [x (f (g)<caret>)]\n  x)")
        assertTyping("(let [x #(f (g<caret>)]\n  x)", ')', "(let [x #(f (g)<caret>)]\n  x)")
        assertTyping("(foo #(bar<caret>) (baz)", ')', "(foo #(bar)<caret>) (baz)")
        assertTyping("(print \"a<caret>)\")", ')', "(print \"a)<caret>)\")")
    }

    fun testAClosingBracketOfAnotherKindIsTyped() {
        assertTyping("(foo [bar<caret>)", ']', "(foo [bar]<caret>)")
        assertTyping("(foo [bar<caret>]", ')', "(foo [bar)<caret>]")
    }

    /** Arguments are often aligned by hand. */
    fun testAnOpeningBracketLeavesTheLineWhereItIs() {
        assertTyping("(foo a\n     <caret>)", '(', "(foo a\n     (<caret>))")
        assertTyping("(foo a\n     <caret>)", '{', "(foo a\n     {<caret>})")
        assertTyping("(foo a\n     <caret>)", '[', "(foo a\n     [<caret>])")
    }

    fun testAQuoteIsClosed() {
        assertTyping("<caret>", '"', "\"<caret>\"")
        assertTyping("(print <caret>)", '"', "(print \"<caret>\")")
        assertTyping("(print <caret>)\n(print \"b\")", '"', "(print \"<caret>\")\n(print \"b\")")
        assertTyping("(re-find #<caret> s)", '"', "(re-find #\"<caret>\" s)")
        assertTyping("(re-find #<caret> \"b\")", '"', "(re-find #\"<caret>\" \"b\")")
        assertTyping("(print <caret>\"b\")", '"', "(print \"<caret>\"\"b\")")
    }

    fun testAClosingQuoteMovesOverTheOneThatIsThere() {
        assertTyping("(print \"a<caret>\")", '"', "(print \"a\"<caret>)")
        assertTyping("(print \"<caret>\")", '"', "(print \"\"<caret>)")
        assertTyping("(re-find #\"a<caret>\" s)", '"', "(re-find #\"a\"<caret> s)")
    }

    fun testAMissingQuoteIsTypedAlone() {
        assertTyping("(print \"a<caret>)", '"', "(print \"a\"<caret>)")
        assertTyping("(print \"a<caret>)\n(print \"b\")", '"', "(print \"a\"<caret>)\n(print \"b\")")
        assertTyping("(print <caret>a\")", '"', "(print \"<caret>a\")")
        assertTyping("(re-find #\"a<caret> s)", '"', "(re-find #\"a\"<caret> s)")
    }

    fun testAnEscapedQuoteIsTypedAlone() {
        assertTyping("(print \"a \\<caret>\")", '"', "(print \"a \\\"<caret>\")")
        assertTyping("(print \"a \\<caret>\")\n(print \"b\")", '"', "(print \"a \\\"<caret>\")\n(print \"b\")")
    }

    fun testAQuoteThatAnOpenStringWaitedForIsTypedAlone() {
        assertTyping("(print <caret>(a)\")", '"', "(print \"<caret>(a)\")")
        assertTyping("(re-find #<caret>(a)\" s)", '"', "(re-find #\"<caret>(a)\" s)")
    }

    fun testAQuoteThatStartsNoStringIsTypedAlone() {
        assertTyping("; an inch is 1<caret>", '"', "; an inch is 1\"<caret>")
        assertTyping("(print \\<caret>)", '"', "(print \\\"<caret>)")
        assertTyping("(print <caret>a)", '"', "(print \"<caret>a)")
    }

    fun testBackspaceDeletesAnEmptyPair() {
        assertTyping("(foo (<caret>))", '\b', "(foo <caret>)")
        assertTyping("(foo #{<caret>})", '\b', "(foo #<caret>)")
        assertTyping("(foo \"<caret>\")", '\b', "(foo <caret>)")
        assertTyping("(foo #\"<caret>\")", '\b', "(foo #<caret>)")
    }

    private fun tokens(): List<String> = buildList {
        val token = myFixture.editor.highlighter.createIterator(0)
        val code = myFixture.editor.document.charsSequence

        while (!token.atEnd()) {
            add("${token.tokenType} ${code.substring(token.start, token.end)}")
            token.advance()
        }
    }

    /** After a key the editor reads only the last few tokens again, so a half-typed one must not fall into many. */
    fun testTypedCodeHasTheColoursOfOpenedCode() {
        for (code in listOf(
            "#?@(a b)", "#?(a b)", "#(a b)", "#{a b}", "#\"a b\"", "#:app{:a 1}", "#'a", "#_a", "#inst \"a\"", "#my.app/Person a",
            "##Inf", "##-Inf", "~@a", "^:a b", "::a/b", "\"a \\\" b\"", "\\newline", "\\u0041", "\\DateTime", "-1.5e10", "0x1F", "1/2",
            "php/===", "php/@", ".-field", "a#", "true", "; a b",
        )) {
            myFixture.configureByText("typed${fileIndex++}.phel", "(f <caret>\n)")
            myFixture.type(code)
            val typed = tokens()
            myFixture.configureByText("opened${fileIndex++}.phel", myFixture.editor.document.text)

            assertEquals(code, tokens(), typed)
        }
    }

    fun testTheSettingsOfTheEditorAreFollowed() {
        val settings = CodeInsightSettings.getInstance()
        settings.AUTOINSERT_PAIR_BRACKET = false
        settings.AUTOINSERT_PAIR_QUOTE = false
        try {
            assertTyping("<caret>", '(', "(<caret>")
            assertTyping("<caret>", '"', "\"<caret>")
        } finally {
            settings.AUTOINSERT_PAIR_BRACKET = true
            settings.AUTOINSERT_PAIR_QUOTE = true
        }
    }
}
