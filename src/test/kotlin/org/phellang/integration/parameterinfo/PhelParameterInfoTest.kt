package org.phellang.integration.parameterinfo

import com.intellij.openapi.util.text.StringUtil
import org.phellang.integration.PhelIntegrationTestCase

/** View > Parameter Info. */
class PhelParameterInfoTest : PhelIntegrationTestCase() {

    private var fileIndex = 0

    /** The lines of the popup, one per arity, or null when none opens. The fixture sorts them. */
    private fun popupIn(source: String): List<String>? {
        myFixture.configureByText("parameter_info${fileIndex++}.phel", source)

        return myFixture.parameterInfoAtCaret?.split("\n-\n")
            ?.map { StringUtil.unescapeXmlEntities(it.replace(Regex("<font[^>]*>(.*)</font>"), "grey: $1")) }
    }

    private fun assertPopup(source: String, vararg lines: String) =
        assertSameElements(source, popupIn(source).orEmpty(), lines.toList())

    private fun assertNoPopup(source: String) = assertNull(source, popupIn(source))

    fun testTheParameterOfTheArgumentAtTheCaretIsBold() {
        val definition = "(ns app.m)\n(defn greet [name greeting] 1)\n"

        assertPopup("$definition(greet \"a\"<caret> \"b\")", "<b>name</b>, greeting")
        assertPopup("$definition(greet \"a\" \"b\"<caret>)", "name, <b>greeting</b>")
        assertPopup("$definition(gre<caret>et \"a\" \"b\")", "name, greeting")
    }

    fun testBehindASpaceTheParameterOfTheNextArgumentIsBold() {
        val definition = "(ns app.m)\n(defn greet [name greeting] 1)\n"

        assertPopup("$definition(greet <caret>)", "<b>name</b>, greeting")
        assertPopup("$definition(greet \"a\" <caret>)", "name, <b>greeting</b>")
        assertPopup("$definition(greet \"a\" <caret>\"b\")", "name, <b>greeting</b>")
        assertPopup("$definition(greet \"a\" <caret>(greet \"b\" \"c\"))", "name, <b>greeting</b>")
        assertPopup("$definition(greet \"a\" \"b\" <caret>)", "grey: name, greeting")
        assertPopup("$definition(-> \"a\" (greet <caret>))", "name, <b>greeting</b>")
    }

    fun testEveryArgumentPastTheFixedOnesGoesToTheRestParameter() {
        val definition = "(ns app.m)\n(defn greet [name & others] 1)\n"

        assertPopup("$definition(greet \"a\" \"b\"<caret>)", "name, <b>& others</b>")
        assertPopup("$definition(greet \"a\" \"b\" \"c\"<caret>)", "name, <b>& others</b>")
    }

    fun testAnArityWithoutAParameterForTheArgumentIsGrey() {
        assertPopup(
            "(ns app.m)\n(defn greet ([] 1) ([name] 1) ([name greeting] 1))\n(greet \"a\" \"b\"<caret>)",
            "grey: <no parameters>", "grey: name", "name, <b>greeting</b>",
        )
    }

    fun testEveryArityOfAFunctionOfTheStandardLibrary() {
        assertPopup("(ns app.m)\n(/ 1<caret>)", "grey: <no parameters>", "<b>x</b>", "<b>x</b>, y", "<b>x</b>, y, & more")
        assertPopup("(ns app.m)\n(map inc<caret>)", "<b>f</b>", "<b>f</b>, coll", "<b>f</b>, coll, & more")
    }

    fun testTheDivisionFunctionOfANamespace() {
        assertPopup("(ns app.m)\n(defn / [a b] a)\n(m// 1<caret>)", "<b>a</b>, b")
    }

    fun testTheFieldsOfARecord() {
        for (call in listOf("(Person \"a\"<caret>)", "(Person. \"a\"<caret>)")) {
            assertPopup("(ns app.m)\n(defrecord Person [name age])\n$call", "<b>name</b>, age")
        }
    }

    fun testAPatternOverTwoLinesIsOneParameterOnOneLine() {
        assertPopup("(ns app.m)\n(defn greet [{:keys [a\n b]} c] 1)\n(greet {}<caret>)", "<b>{:keys [a b]}</b>, c")
    }

    fun testAThreadingMacroFillsAParameterItself() {
        val definition = "(ns app.m)\n(defn greet [name greeting] 1)\n"

        assertPopup("$definition(-> \"a\" (greet \"b\"<caret>))", "name, <b>greeting</b>")
        assertPopup("$definition(->> \"b\" (greet \"a\"<caret>))", "<b>name</b>, greeting")
        assertPopup("$definition(-> \"a\" (gre<caret>et \"b\"))", "name, greeting")
    }

    fun testAQuotedListIsAnArgumentOfTheCallAroundIt() {
        assertPopup("(ns app.m)\n(defn greet [name] 1)\n(defn send [people] 1)\n(send '(greet<caret> \"a\"))", "<b>people</b>")
    }

    fun testAMethodOfATypeIsNoCall() {
        fun methodOf(type: String) = "(ns app.m)\n(defn greet [name] 1)\n($type Polite (greet [this<caret>]))"

        assertNoPopup(methodOf("definterface"))
        // The caret is in an argument of `defprotocol`, too.
        assertPopup(methodOf("defprotocol"), "protocol-name, <b>& opts+sigs</b>")
    }

    fun testACallWithoutKnownParametersOpensNoPopup() {
        assertNoPopup("(ns app.m)\n(let [<caret>] 1)")
        assertNoPopup("(ns app.m)\n(php/strlen <caret>)")
        assertNoPopup("(ns app.m)\n(let [map (fn [x] x)] (map <caret>))")
        assertNoPopup("(ns app.m)\n(no-such-function-anywhere <caret>)")
    }
}
