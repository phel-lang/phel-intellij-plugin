package org.phellang.integration.annotator

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.annotator.analyzers.PhelCommentAnalyzer
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol

class PhelAnonFunctionDetectionTest : PhelIntegrationTestCase() {

    private fun insideAnonFn(source: String): Map<String, Boolean> {
        val file = myFixture.configureByText("a.phel", source)
        return PsiTreeUtil.findChildrenOfType(file, PhelSymbol::class.java)
            .associate { it.text to PhelCommentAnalyzer.isInsideAnonFunction(it) }
    }

    fun testSymbolsInsideAnonFunctionAreDetected() {
        val result = insideAnonFn("(mapv #(strcat aa bb) coll)")

        assertEquals(true, result["strcat"])
        assertEquals(true, result["aa"])
        assertEquals(true, result["bb"])
        // The file holds `#(`, so the ancestors are walked, but `mapv` is outside it.
        assertEquals(false, result["mapv"])
        assertEquals(false, result["coll"])
    }

    fun testFastPathWhenFileHasNoAnonFunction() {
        // No `#(` in the file: the walk is skipped.
        val result = insideAnonFn("(mapv inc coll)")

        assertEquals(false, result["mapv"])
        assertEquals(false, result["inc"])
        assertEquals(false, result["coll"])
    }
}
