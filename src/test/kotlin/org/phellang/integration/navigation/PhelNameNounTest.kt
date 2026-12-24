package org.phellang.integration.navigation

import com.intellij.navigation.NavigationItem
import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.files.PhelFile
import org.phellang.language.psi.navigation.PhelFindUsagesProvider

/** How the IDE describes a name in the titles of Find Usages and Rename. */
class PhelNameNounTest : PhelIntegrationTestCase() {

    private fun assertDescribed(expected: String, source: String) {
        val file = myFixture.configureByText("noun.phel", source)
        val symbol = PsiTreeUtil.findElementOfClassAtOffset(file, myFixture.caretOffset, PhelSymbol::class.java, false)!!

        assertEquals(source, expected, PhelFindUsagesProvider().getDescriptiveName(symbol))
        assertEquals(source, expected, (symbol as NavigationItem).presentation!!.presentableText)
    }

    fun testADefinition() {
        assertDescribed("area [function]", "(defn <caret>area [side] side)")
        assertDescribed("limit [variable]", "(def <caret>limit 10)")
        assertDescribed("square [struct]", "(defstruct <caret>square [side])")
    }

    fun testALocal() {
        assertDescribed("side [function parameter]", "(defn area [<caret>side] side)")
        assertDescribed("side [field]", "(defstruct square [<caret>side])")
        assertDescribed("side [let binding]", "(let [<caret>side 1] side)")
        assertDescribed("twice [local function]", "(letfn [(<caret>twice [x] x)] (twice 1))")
    }

    fun testAnotherName() = assertDescribed("area", "(<caret>area 1)")

    fun testTheLineOfAName() {
        val source = "(def first-one 1)\n\n; a comment\n(def limit 10)"
        val file = myFixture.configureByText("noun.phel", source) as PhelFile

        assertEquals("(def first-one 1) (noun.phel:1)", locationOf(symbolAtLast(file, "first-one")))
        assertEquals("(def limit 10) (noun.phel:4)", locationOf(symbolAtLast(file, "limit")))
    }

    private fun locationOf(symbol: PhelSymbol): String? = (symbol as NavigationItem).presentation!!.locationString
}
