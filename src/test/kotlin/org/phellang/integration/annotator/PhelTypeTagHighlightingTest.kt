package org.phellang.integration.annotator

import com.intellij.openapi.editor.colors.TextAttributesKey
import org.phellang.core.highlighting.PhelAnnotationConstants.FUNCTION_CALL
import org.phellang.core.highlighting.PhelAnnotationConstants.FUNCTION_PARAMETER
import org.phellang.core.highlighting.PhelTextAttributesRegistry.METADATA
import org.phellang.integration.PhelIntegrationTestCase

class PhelTypeTagHighlightingTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    private fun assertColourOfSelection(expected: TextAttributesKey, source: String) {
        myFixture.configureByText("tag_colour${fileIndex++}.phel", source)
        val selected = myFixture.editor.selectionModel

        assertEquals(source, expected, myFixture.doHighlighting().firstOrNull {
            it.startOffset == selected.selectionStart && it.endOffset == selected.selectionEnd && it.forcedTextAttributesKey != null
        }?.forcedTextAttributesKey)
    }

    fun testATagHasTheColourOfMetadata() {
        for (source in listOf(
            "(defn f [^<selection>map</selection> m] m)",
            "(defn f [^<selection>?vector</selection> v] v)",
            "(defn f [^<selection>map|null</selection> m] m)",
            "(ns app (:use DateTime))\n(defn f [^<selection>DateTime</selection> d] d)",
            "(defn ^<selection>map</selection> f [] {})",
            "(def ^{:tag <selection>map</selection>} x {})",
            "(defn f [^{:tag (<selection>map</selection> int)} x] x)",
            "(defn f [^{:tag (int [<selection>map</selection> Countable])} x] x)",
            "(defn f [^<selection>map</selection>])",
        )) {
            assertColourOfSelection(METADATA, source)
        }
    }

    fun testWhatIsNoTagKeepsItsColour() {
        assertColourOfSelection(FUNCTION_CALL, "(defn f [^map m] (<selection>map</selection> inc m))")
        assertColourOfSelection(FUNCTION_CALL, "(def ^{:doc <selection>map</selection>} x {})")
        assertColourOfSelection(FUNCTION_CALL, "(defn f [^{:doc (<selection>map</selection> inc [1])} x] x)")
        assertColourOfSelection(FUNCTION_CALL, "(def ^{:tag (<selection>map</selection> int)} x {})")
        assertColourOfSelection(FUNCTION_CALL, "(def x {:tag <selection>map</selection>})")
        assertColourOfSelection(FUNCTION_PARAMETER, "(defn f [^map <selection>m</selection>] m)")
    }
}
