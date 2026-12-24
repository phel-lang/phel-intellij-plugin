package org.phellang.integration.documentation

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.documentation.providers.PhelQuickNavigateInfoProvider
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol

class PhelQuickNavigateInfoTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    /** The text for the name at `<caret>`. */
    private fun infoIn(source: String): String? {
        val file = myFixture.configureByText("quick_info${fileIndex++}.phel", source)
        val symbol = PsiTreeUtil.findElementOfClassAtOffset(file, myFixture.caretOffset, PhelSymbol::class.java, false)

        return PhelQuickNavigateInfoProvider().getQuickNavigateInfo(symbol!!)
    }

    fun testAFunctionOfTheStandardLibraryShowsItsSignature() {
        val signatures = mapOf(
            "(<caret>map inc [])" to "map (map f",
            "#_(defn map [f xs] xs)\n(<caret>map inc [])" to "map (map f",
            "(ns app.main (:require phel.string :as s))\n(<caret>s/join [])" to "s/join (join ",
        )

        for ((source, start) in signatures) {
            val info = infoIn(source).orEmpty()
            assertTrue("$source: $info", info.startsWith(start))
        }
    }

    fun testANameThatHidesAFunctionShowsNoSignature() {
        for (source in listOf(
            "(defn f [<caret>name] name)",
            "(defn f [name] <caret>name)",
            "(let [map 1] <caret>map)",
            "(defn map [f xs] xs)\n(<caret>map inc [])",
            "(defn <caret>map [f xs] xs)",
            "(ns app.main (:require app.util :as s))\n(<caret>s/join [])",
        )) {
            assertNull(source, infoIn(source))
        }
    }
}
