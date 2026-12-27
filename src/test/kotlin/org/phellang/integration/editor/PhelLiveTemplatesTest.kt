package org.phellang.integration.editor

import com.intellij.codeInsight.template.TemplateActionContext
import com.intellij.codeInsight.template.impl.TemplateManagerImpl
import com.intellij.openapi.actionSystem.IdeActions
import org.phellang.integration.PhelIntegrationTestCase

class PhelLiveTemplatesTest : PhelIntegrationTestCase() {

    private fun offeredIn(fileName: String): List<String> {
        val context = TemplateActionContext.expanding(myFixture.configureByText(fileName, "\n"), 0)

        return TemplateManagerImpl.listApplicableTemplates(context).filter { it.groupName == "Phel" }.map { it.key }
    }

    fun testAnAbbreviationExpands() {
        TemplateManagerImpl.setTemplateTesting(testRootDisposable)
        myFixture.configureByText("a.phel", "(ns app.main)\ndeftest<caret>")

        myFixture.performEditorAction(IdeActions.ACTION_EXPAND_LIVE_TEMPLATE_BY_TAB)
        myFixture.type("adds\t")

        myFixture.checkResult("(ns app.main)\n(deftest adds\n  <caret>)")
    }

    /**
     * `()`, `defn`, `def`, `let`, `if` and `fn` are entries of the completion already. Two of one name would stand in
     * the popup and do different things.
     */
    fun testTheTemplatesAreOfferedInPhelCodeOnly() {
        assertSameElements(
            offeredIn("a.phel"),
            "case", "cond", "defmacro", "defn-", "deftest", "foreach", "loop", "ns", "try", "when", "when-let",
        )
        assertEmpty(offeredIn("a.txt"))
    }
}
