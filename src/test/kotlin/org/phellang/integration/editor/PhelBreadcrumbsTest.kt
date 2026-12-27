package org.phellang.integration.editor

import org.phellang.integration.PhelIntegrationTestCase

/** The trail of forms around the caret, at the edge of the editor. */
class PhelBreadcrumbsTest : PhelIntegrationTestCase() {

    private fun assertTrail(source: String, vararg expected: String) {
        myFixture.configureByText("core.phel", source)

        assertEquals(source, expected.toList(), myFixture.breadcrumbsAtCaret.map { it.text })
    }

    fun testNamesTheEnclosingDefinition() {
        assertTrail("(defn greet [] <caret>42)\n", "defn greet")
        assertTrail("(def limit <caret>42)\n", "def limit")
    }

    fun testShowsNestedBindingForms() {
        assertTrail("(defn greet []\n  (let [a 1]\n    (when a <caret>42)))\n", "defn greet", "let", "when")
    }

    fun testLeavesAPlainCallOut() {
        assertTrail("(defn greet [] (println [<caret>42]))\n", "defn greet")
    }

    fun testRendersAnAnonymousFunctionWithoutAName() {
        assertTrail("(defn greet [] (map (fn [x] <caret>42) []))\n", "defn greet", "fn")
    }
}
