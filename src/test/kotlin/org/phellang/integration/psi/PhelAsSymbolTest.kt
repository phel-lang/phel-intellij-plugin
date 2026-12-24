package org.phellang.integration.psi

import com.intellij.psi.util.PsiTreeUtil
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelForm
import org.phellang.language.psi.PhelList
import org.phellang.language.psi.PhelSymbol
import org.phellang.language.psi.utils.PhelPsiUtils

/** A plain symbol is a form of its own. One with a prefix, as in `^int x`, is inside a `PhelAccess`. */
class PhelAsSymbolTest : PhelIntegrationTestCase() {

    fun testUnwrapsListHead() {
        val list = firstList("(ns app\\m)\n(let [x 1] x)\n", head = "let")
        val head = PhelPsiUtils.asSymbol(list.forms[0])
        assertNotNull("let head should unwrap to a symbol", head)
        assertEquals("let", head!!.text)
    }

    fun testUnwrapsBindingName() {
        val list = firstList("(ns app\\m)\n(let [foo 1] foo)\n", head = "let")
        val firstBinding = PsiTreeUtil.findChildrenOfType(list.forms[1], PhelForm::class.java).first()
        val symbol = PhelPsiUtils.asSymbol(firstBinding)
        assertNotNull("binding name should unwrap to a symbol", symbol)
        assertEquals("foo", symbol!!.text)
    }

    fun testAPlainSymbolStandsDirectlyInItsList() {
        val list = firstList("(ns app\\m)\n(let [foo 1] foo)\n", head = "let")
        val head = list.forms.first()

        assertInstanceOf(head, PhelSymbol::class.java)
        assertSame(list, head.parent)
        assertSame(head, PhelPsiUtils.formOf(head as PhelSymbol))
    }

    fun testAPrefixIsNoPartOfTheSymbol() {
        for (form in listOf("^int x", "^{:tag int} x", "'x", "`x", "~x", "~@x", "@x", "#'x", "^:a ^:b x", "#inst x")) {
            val argument = firstList("(ns app\\m)\n(call $form)\n", head = "call").forms[1]
            val symbol = PhelPsiUtils.asSymbol(argument)

            assertEquals(form, "x", symbol?.text)
            assertEquals(form, argument.text)
            assertSame(form, argument, PhelPsiUtils.formOf(symbol!!))
        }
    }

    /** `/` divides, and can be an argument like any other function. */
    fun testALoneSlashIsASymbolOfItsOwn() {
        for (next in listOf("args", "::kind", "~args", "^int x", "*", "/", "[4 6]")) {
            val list = firstList("(ns app.m)\n(apply / $next)\n", head = "apply")

            assertEquals(listOf("apply", "/", next), list.forms.map { it.text })
            assertEquals("/", PhelPsiUtils.asSymbol(list.forms[1])?.text)
        }
    }

    fun testAQualifiedNameIsOneSymbol() {
        for (name in listOf("str/join", "phel.core//", "php//", "\\DateTime/createFromFormat", "a/b/c")) {
            val list = firstList("(ns app.m)\n(call $name)\n", head = "call")

            assertEquals(name, PhelPsiUtils.asSymbol(list.forms[1])?.text)
        }
    }

    fun testNothingElseIsASymbol() {
        for (form in listOf("(x)", "[x]", "{:a x}", "#{x}", "#(x)", "^x [1]", "^x :a", ":x", "\"x\"", "1", "#?(:phel x)")) {
            val argument = firstList("(ns app\\m)\n(call $form)\n", head = "call").forms[1]

            assertNull(form, PhelPsiUtils.asSymbol(argument))
        }
    }

    fun testNullReturnsNull() {
        assertNull(PhelPsiUtils.asSymbol(null))
    }

    private fun firstList(text: String, head: String): PhelList {
        val phelFile = myFixture.configureByText("as_symbol_test.phel", text)
        return PsiTreeUtil.findChildrenOfType(phelFile, PhelList::class.java)
            .first { PhelPsiUtils.asSymbol(it.forms.firstOrNull())?.text == head }
    }
}
