package org.phellang.integration.documentation

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.documentation.PhelDocumentationProvider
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
            "(<caret>defn f [] 1)" to "defn (defn ",
            "#_(defn map [f xs] xs)\n(<caret>map inc [])" to "map (map f",
            "(ns app.main (:require phel.string :as s))\n(<caret>s/join [])" to "s/join (join ",
            "(ns app.main (:require phel.string :refer [<caret>join]))\n(def join 1)" to "join (join ",
            "(<caret>map inc [])\n(def map {})" to "map (map f",
        )

        for ((source, start) in signatures) {
            val info = infoIn(source).orEmpty()
            assertTrue("$source: $info", info.startsWith(start))
        }
    }

    fun testWhatIsNoNameShowsNothing() {
        val number = myFixture.configureByText("quick_info_number.phel", "(+ 1 2)").findElementAt("(+ ".length)

        assertNull(PhelDocumentationProvider().getQuickNavigateInfo(number, number))
        assertNull(PhelDocumentationProvider().getQuickNavigateInfo(null, null))
    }

    /** The popup reads HTML, where a plain `<` starts a tag. */
    fun testASignatureIsShownAsItIsWritten() {
        assertEquals("&lt;= (&lt;= a)<br />(&lt;= a b)<br />(&lt;= a b &amp; more)", infoIn("(<caret><= 1 2)"))
        assertEquals("/ (/)<br />(/ x)<br />(/ x y)<br />(/ x y &amp; more)", infoIn("(<caret>/ 1 2)"))
    }

    fun testAFunctionOfCoreShowsItsSignatureInCoreItself() {
        myFixture.addFileToProject("src/phel/core.phel", "(ns phel.core)\n(defn map [f xs] xs)\n")

        assertTrue(infoIn("(in-ns phel.core)\n(<caret>map inc [])").orEmpty().startsWith("map (map f"))
    }

    fun testADefinitionInAnotherFileOfTheNamespaceHidesAFunctionToo() {
        myFixture.addFileToProject("src/quick/more.phel", "(in-ns quick.main)\n(defn- join [a] a)\n(def map {})\n")

        assertNull(infoIn("(ns quick.main (:require phel.string :refer [join]))\n(<caret>join [])"))
        assertNull(infoIn("(ns quick.main)\n(<caret>map :a)"))
        assertNotNull(infoIn("(ns quick.other)\n(<caret>map inc [])"))
    }

    fun testANameThatHidesAFunctionShowsNoSignature() {
        for (source in listOf(
            "(defn f [<caret>name] name)",
            "(defn f [name] <caret>name)",
            "(let [map 1] <caret>map)",
            "(defn map [f xs] xs)\n(<caret>map inc [])",
            "(def map {})\n(<caret>map :a)",
            "(defn <caret>map [f xs] xs)",
            "(ns app.main (:require app.util :as s))\n(<caret>s/join [])",
            "(<caret>no-such-function 1)",
        )) {
            assertNull(source, infoIn(source))
        }
    }
}
