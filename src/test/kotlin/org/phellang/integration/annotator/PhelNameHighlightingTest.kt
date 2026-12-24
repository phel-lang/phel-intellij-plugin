package org.phellang.integration.annotator

import com.intellij.openapi.editor.colors.TextAttributesKey
import org.phellang.core.highlighting.PhelAnnotationConstants.FUNCTION_PARAMETER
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

    fun testTheMarkerOfTheRestParameter() {
        assertColour(VARIADIC_PARAMETER, "(defn f [x <caret>& more] x)")
        assertColour(VARIADIC_PARAMETER, "(defn f [[x <caret>& more]] x)")
        assertColour(REGULAR_SYMBOL, "(defn f [x] [x <caret>& x])")
    }
}
