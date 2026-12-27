package org.phellang.integration.completion

import org.phellang.integration.PhelIntegrationTestCase

/** Outside of any form, completion offers whole forms to fill in. */
class PhelFormTemplateTest : PhelIntegrationTestCase() {

    private val templates = mapOf(
        "()" to "(<caret>)",
        "defn" to "(defn <selection><caret>name</selection> [])",
        "def" to "(def <selection><caret>name</selection>)",
        "let" to "(let [<selection><caret>bindings</selection>])",
        "if" to "(if <selection><caret>condition</selection>)",
        "fn" to "(fn [<selection><caret>args</selection>])",
    )

    fun testTheFirstThingToFillInIsSelected() {
        for ((choice, form) in templates) {
            assertSameElements(offeredAt("<caret>"), templates.keys)

            choose(choice)

            myFixture.checkResult("(ns app.main)\n$form\n")
        }
    }

    fun testWhatIsTypedAlreadyIsReplaced() {
        assertSameElements(offeredAt("de<caret>"), "def", "defn")

        choose("defn")

        myFixture.checkResult("(ns app.main)\n${templates["defn"]}\n")
    }

    private fun offeredAt(code: String): List<String> {
        myFixture.configureByText("template.phel", "(ns app.main)\n$code\n")

        return myFixture.completeBasic().map { it.lookupString }
    }

    private fun choose(item: String) {
        myFixture.lookup.currentItem = myFixture.lookupElements!!.single { it.lookupString == item }
        myFixture.finishLookup('\n')
    }
}
