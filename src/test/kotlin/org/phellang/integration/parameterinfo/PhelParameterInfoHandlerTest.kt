package org.phellang.integration.parameterinfo

import com.intellij.testFramework.utils.parameterInfo.MockCreateParameterInfoContext
import com.intellij.testFramework.utils.parameterInfo.MockUpdateParameterInfoContext
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.files.PhelFile
import org.phellang.parameterinfo.PhelParameterInfoHandler
import org.phellang.registry.PhelArity

class PhelParameterInfoHandlerTest : PhelIntegrationTestCase() {

    private val handler = PhelParameterInfoHandler()
    private var fileIndex = 0

    /** Primed: a file of `configureByText` is not in the project index, so results would depend on test order. */
    private fun aritiesAt(source: String): List<PhelArity>? {
        val file = myFixture.configureByText("pi${fileIndex++}.phel", source) as PhelFile
        val context = MockCreateParameterInfoContext(myFixture.editor, myFixture.file)

        handler.findElementForParameterInfo(context) ?: return null

        return context.itemsToShow?.map { it as PhelArity }
    }

    private fun currentParameterAt(source: String): Int {
        val file = myFixture.configureByText("pi${fileIndex++}.phel", source) as PhelFile
        val create = MockCreateParameterInfoContext(myFixture.editor, myFixture.file)
        val call = handler.findElementForParameterInfo(create) as PhelList

        val update = MockUpdateParameterInfoContext(myFixture.editor, myFixture.file)
        handler.updateParameterInfo(call, update)

        return update.currentParameter
    }

    fun testOffersTheAritiesOfAStdlibFunction() {
        val arities = aritiesAt("(ns app\\m)\n(defn f [] (map <caret>))\n")

        assertNotNull("map should resolve to at least one arity", arities)
        assertTrue(arities.toString(), arities!!.isNotEmpty())
    }

    fun testOffersTheAritiesOfAProjectFunction() {
        val arities = aritiesAt("(ns app\\m)\n(defn greet [name greeting] 1)\n(defn f [] (greet <caret>))\n")

        assertNotNull(arities)
        assertEquals(listOf("name", "greeting"), arities!!.single().params)
    }

    fun testOffersTheFieldsOfARecord() {
        for (call in listOf("(Person <caret>)", "(Person. <caret>)")) {
            val arities = aritiesAt("(ns app.m)\n(defrecord Person [name age])\n(defn f [] $call)\n")

            assertEquals(call, listOf("name", "age"), arities?.single()?.params)
        }
    }

    fun testOffersTheAritiesOfTheDivisionFunction() {
        val arities = aritiesAt("(ns app.m)\n(defn f [] (/ <caret>))\n")

        assertEquals(listOf(emptyList<String>(), listOf("x"), listOf("x", "y")), arities?.filterNot { it.variadic }?.map { it.params })
    }

    fun testAPatternOverTwoLinesIsOneParameterOnOneLine() {
        val source = "(ns app\\m)\n(defn greet [{:keys [a\n b]} c] 1)\n(defn f [] (greet <caret>))\n"
        val arities = aritiesAt(source)

        assertNotNull(arities)
        assertEquals(listOf("{:keys [a b]}", "c"), arities!!.single().params)
    }

    fun testTracksWhichArgumentTheCaretIsIn() {
        val source = "(ns app\\m)\n(defn greet [name greeting] 1)\n(defn f [] (greet \"a\"<caret> \"b\"))\n"

        assertEquals(0, currentParameterAt(source))
    }

    fun testTracksTheSecondArgument() {
        val source = "(ns app\\m)\n(defn greet [name greeting] 1)\n(defn f [] (greet \"a\" \"b\"<caret>))\n"

        assertEquals(1, currentParameterAt(source))
    }

    fun testAThreadingMacroFillsAParameterItself() {
        val definition = "(ns app.m)\n(defn greet [name greeting] 1)\n"

        assertEquals(1, currentParameterAt("$definition(-> \"a\" (greet \"b\"<caret>))\n"))
        assertEquals(0, currentParameterAt("$definition(->> \"b\" (greet \"a\"<caret>))\n"))
        assertEquals(-1, currentParameterAt("$definition(-> \"a\" (gre<caret>et \"b\"))\n"))
    }

    fun testAQuotedListIsAnArgumentOfTheCallAroundIt() {
        val arities = aritiesAt("(ns app.m)\n(defn greet [name] 1)\n(defn send [people] 1)\n(send '(greet<caret> \"a\"))\n")

        assertEquals(listOf("people"), arities?.single()?.params)
    }

    fun testDeclinesAMethodOfAType() {
        fun aritiesIn(type: String) = aritiesAt("(ns app.m)\n(defn greet [name] 1)\n($type Polite (greet [this<caret>]))\n")

        assertNull(aritiesIn("definterface"))
        // The caret is in an argument of `defprotocol`, too.
        assertEquals(listOf("protocol-name", "opts+sigs"), aritiesIn("defprotocol")?.single()?.params)
    }

    fun testDeclinesASpecialForm() {
        assertNull(aritiesAt("(ns app\\m)\n(defn f [] (let [<caret>] 1))\n"))
    }

    fun testDeclinesInterop() {
        assertNull(aritiesAt("(ns app\\m)\n(defn f [] (php/strlen <caret>))\n"))
    }

    fun testDeclinesALocalBindingThatShadowsAKnownName() {
        assertNull(aritiesAt("(ns app\\m)\n(defn f [] (let [map (fn [x] x)] (map <caret>)))\n"))
    }

    fun testDeclinesAnUnknownName() {
        assertNull(aritiesAt("(ns app\\m)\n(defn f [] (no-such-function-anywhere <caret>))\n"))
    }
}
