package org.phellang.integration.navigation

import org.phellang.integration.PhelIntegrationTestCase

/** What the Find Usages window shows. */
class PhelFindUsagesTest : PhelIntegrationTestCase() {

    fun testTheTreeOfTheWindow() {
        myFixture.addFileToProject("src/main.phel", "(ns app.main (:require app.util :as u))\n(println (u/run 1))\n")
        myFixture.configureByText("util.phel", "(ns app.util)\n(defn ru<caret>n [x] x)\n(run 2)\n")

        val tree = myFixture.getUsageViewTreeTextRepresentation(myFixture.elementAtCaret).lines().map { it.trim() }

        assertContainsOrdered(tree, "Function", "run [function]", "Usages in Project Files (2)", "3(run 2)", "2(println (u/run 1))")
    }
}
