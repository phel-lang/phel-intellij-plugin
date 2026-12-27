package org.phellang.integration.annotator

import com.intellij.openapi.editor.colors.TextAttributesKey
import org.phellang.core.highlighting.PhelAnnotationConstants.ANONYMOUS_FUNCTION
import org.phellang.core.highlighting.PhelAnnotationConstants.FUNCTION_CALL
import org.phellang.core.highlighting.PhelAnnotationConstants.FUNCTION_NAME
import org.phellang.core.highlighting.PhelAnnotationConstants.FUNCTION_PARAMETER
import org.phellang.core.highlighting.PhelAnnotationConstants.NAMESPACE_SYMBOL
import org.phellang.core.highlighting.PhelAnnotationConstants.PHP_INTEROP
import org.phellang.core.highlighting.PhelAnnotationConstants.REGULAR_SYMBOL
import org.phellang.core.highlighting.PhelAnnotationConstants.VARIADIC_PARAMETER
import org.phellang.integration.PhelIntegrationTestCase

class PhelNameHighlightingTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    /** The colour of the name at `<caret>`. */
    private fun assertColour(expected: TextAttributesKey, source: String) {
        myFixture.configureByText("name_colour${fileIndex++}.phel", source)
        val offset = myFixture.caretOffset

        assertEquals(source, expected, myFixture.doHighlighting().firstOrNull {
            it.startOffset == offset && it.forcedTextAttributesKey != null
        }?.forcedTextAttributesKey)
    }

    fun testALocalHasTheColourOfAParameter() {
        assertColour(FUNCTION_PARAMETER, "(defn f [<caret>x] x)")
        assertColour(FUNCTION_PARAMETER, "(defn f [x] (g <caret>x))")
        assertColour(FUNCTION_PARAMETER, "(let [x 1] <caret>x)")
        assertColour(FUNCTION_PARAMETER, "(defstruct square [side] Shape (area [this] (* side <caret>side)))")
    }

    fun testALocalHidesAFunction() {
        assertColour(FUNCTION_PARAMETER, "(defn f [map] (<caret>map 1))")
        assertColour(FUNCTION_PARAMETER, "(defn g [] 1)\n(defn f [g] (<caret>g))")
    }

    fun testAFunctionOfTheFileHasTheColourOfAFunction() {
        assertColour(FUNCTION_NAME, "(defn g [] 1)\n(defn f [] (<caret>g))")
        assertColour(FUNCTION_NAME, "(defn f [] (<caret>f))")
        assertColour(REGULAR_SYMBOL, "(defn g [] 1)\n(defn f [xs] (map <caret>g xs))")
    }

    fun testAFunctionOfTheFileHidesOneOfTheStandardLibrary() {
        assertColour(FUNCTION_CALL, "(defn f [xs] (<caret>map inc xs))")
        assertColour(FUNCTION_NAME, "(defn map [f xs] xs)\n(defn f [xs] (<caret>map inc xs))")
        assertColour(FUNCTION_CALL, "#_(defn map [f xs] xs)\n(defn f [xs] (<caret>map inc xs))")
        assertColour(FUNCTION_CALL, "'(defn map [f xs] xs)\n(defn f [xs] (<caret>map inc xs))")
    }

    fun testAReferredFunctionHasTheColourOfACallUnlessItsNamespaceHidesIt() {
        myFixture.addFileToProject("src/colour/util.phel", "(ns colour.util)\n(defn zebra [] 1)\n(defn horse [] 1)\n")
        myFixture.addFileToProject("src/colour/more.phel", "(in-ns colour.main)\n(defn horse [] 2)\n")
        val ns = "(ns colour.main (:require colour.util :refer [zebra horse]))\n"

        assertColour(FUNCTION_CALL, "$ns(defn f [] (<caret>zebra))")
        assertColour(FUNCTION_CALL, "$ns(comment (defn zebra [] 2))\n(defn f [] (<caret>zebra))")
        assertColour(FUNCTION_NAME, "$ns(def zebra inc)\n(defn f [] (<caret>zebra))")
        assertColour(FUNCTION_NAME, "$ns(defn f [] (<caret>horse))")
    }

    fun testAFormOfTheLanguageHasTheColourOfACall() {
        for (form in listOf("def", "defn", "fn", "if", "let", "do", "quote", "try", "throw", "/")) {
            assertColour(FUNCTION_CALL, "(<caret>$form 1 2)")
        }
    }

    fun testANameThatPhelDoesNotKnow() {
        assertColour(FUNCTION_NAME, "(<caret>zebra 1)")
        assertColour(FUNCTION_NAME, "(<caret>php 1)")
        assertColour(REGULAR_SYMBOL, "(println <caret>zebra)")
    }

    fun testANameOfAnotherNamespace() {
        assertColour(NAMESPACE_SYMBOL, "(ns app (:require phel.string :as s))\n(<caret>s/join [])")
        assertColour(NAMESPACE_SYMBOL, "(ns app (:require phel.core :as c))\n(<caret>c// 6 3)")
        assertColour(NAMESPACE_SYMBOL, "(<caret>my-ns\\func 1)")
    }

    fun testANameThatIsStillTypedIsNoError() {
        assertColour(FUNCTION_NAME, "(ns app (:require phel.string :as s))\n(<caret>s/)")
    }

    fun testWhatGoesToPhpHasTheColourOfPhp() {
        for (call in listOf(
            "php/strlen s", "php/-> d (m)", "php/:: C (m)", "php/new C", "php/+ 1 2", ".format d", ".-year d", "DateTime. 1",
            "DateTime/createFromFormat 1", "\\DateTime. 1",
        )) {
            assertColour(PHP_INTEROP, "(<caret>$call)")
        }
        assertColour(PHP_INTEROP, "(println <caret>DateTime/ATOM)")
    }

    fun testTheClassOfANewHasTheColourOfPhp() {
        assertColour(PHP_INTEROP, "(new <caret>Foo 1)")
        assertColour(PHP_INTEROP, "(new ^:shared <caret>Foo 1)")
        assertColour(REGULAR_SYMBOL, "(new <caret>foo 1)")
        assertColour(REGULAR_SYMBOL, "(new Foo <caret>Bar)")
    }

    /** One colour for the whole form, so that no name in it stands out. */
    fun testAShortFunctionHasAColourOfItsOwn() {
        myFixture.configureByText("name_colour${fileIndex++}.phel", "(map #(str % [[xs]] (inc 1)) xs)")
        val colours = myFixture.doHighlighting().filter { it.forcedTextAttributesKey != null }

        assertSameElements(
            colours.map { it.text to it.forcedTextAttributesKey },
            "map" to FUNCTION_CALL, "#(str % [[xs]] (inc 1))" to ANONYMOUS_FUNCTION, "xs" to REGULAR_SYMBOL,
        )
    }

    fun testTheMarkerOfTheRestParameter() {
        assertColour(VARIADIC_PARAMETER, "(defn f [x <caret>& more] x)")
        assertColour(VARIADIC_PARAMETER, "(defn f [[x <caret>& more]] x)")
        assertColour(REGULAR_SYMBOL, "(defn f [x] [x <caret>& x])")
    }
}
