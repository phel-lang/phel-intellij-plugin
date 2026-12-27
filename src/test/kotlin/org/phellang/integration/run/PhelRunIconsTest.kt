package org.phellang.integration.run

import com.intellij.codeInsight.daemon.LineMarkerInfo.LineMarkerGutterIconRenderer
import com.intellij.openapi.actionSystem.DefaultActionGroup
import org.phellang.integration.PhelIntegrationTestCase

/** The run icons beside the code. */
class PhelRunIconsTest : PhelIntegrationTestCase() {

    private fun icons(source: String): List<LineMarkerGutterIconRenderer<*>> {
        myFixture.configureByText("core.phel", source)

        return myFixture.findAllGutters().filterIsInstance<LineMarkerGutterIconRenderer<*>>()
    }

    /** The line of each icon, and what it says it runs. */
    private fun assertIcons(source: String, vararg expected: String) {
        val found = icons(source).map {
            "${myFixture.editor.document.getLineNumber(it.lineMarkerInfo.startOffset) + 1}: ${it.tooltipText}"
        }

        assertEquals(source, expected.toList(), found)
    }

    fun testTheNamespaceRunsTheFile() {
        assertIcons("(ns simple)\n(defn greet [] \"hi\")\n", "1: Run core.phel")
    }

    fun testAFileWithoutANamespaceHasNoIcon() {
        assertIcons("(defn greet [] \"hi\")\n")
    }

    fun testAnotherSymbolCalledNsHasNoIcon() {
        assertIcons("(defn describe [ns] ns)\n")
        assertIcons("(ns simple)\n(defn describe [ns]\n  ns)\n", "1: Run core.phel")
    }

    fun testEachTestHasItsOwnIcon() {
        val source = """
            (ns test.html
              (:require phel.test :refer [deftest is]))

            (deftest basic-tags
              (is (= "<div></div>" (html [:div]))))

            (deftest empty-tags
              (is (= "<h1></h1>" (html [:h1]))))
        """.trimIndent()

        assertIcons(source, "1: Run core.phel", "4: Run basic-tags", "7: Run empty-tags")
    }

    fun testAFileThatDoesNotRequirePhelTestHasNoTests() {
        assertIcons("(ns app.html)\n\n(deftest basic-tags\n  (is true))\n", "1: Run core.phel")
    }

    fun testAnIconOffersToRun() {
        val menu = icons("(ns simple)\n").single().popupMenuActions as DefaultActionGroup

        assertTrue(menu.childrenCount > 0)
    }
}
