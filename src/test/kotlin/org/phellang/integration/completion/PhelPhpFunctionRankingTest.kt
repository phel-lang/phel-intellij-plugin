package org.phellang.integration.completion

import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.registry.PhelCompletionPriority
import org.phellang.registry.PhelFunctionRegistry

/** A letter or two matches hundreds of PHP functions, `h` and `p` every one of them through `php/`. */
class PhelPhpFunctionRankingTest : PhelIntegrationTestCase() {

    override fun setUp() {
        super.setUp()
        myFixture.addFileToProject("src/app/ranking.phel", "(ns app.ranking)\n(defn handle-order [order] order)\n")
    }

    private fun suggestionsFor(prefix: String): List<String> {
        myFixture.configureByText("ranking_main.phel", "(ns app.main\n  (:require app.ranking))\n($prefix<caret>)\n")
        myFixture.completeBasic()
        return myFixture.lookupElementStrings.orEmpty()
    }

    fun testAProjectFunctionRanksAboveEveryPhpFunction() {
        // The superglobals and Phel's own forms, such as `php/aget`, share the namespace but have ranks of their own.
        val phpFunctions = PhelFunctionRegistry.getFunctionsIn("php")
            .filter { it.priority == PhelCompletionPriority.PHP_NATIVE_FUNCTIONS }.map { it.name }

        listOf("h", "han").forEach { prefix ->
            val names = suggestionsFor(prefix)
            val own = names.indexOf("ranking/handle-order")
            val firstPhp = names.indexOfFirst { it in phpFunctions }

            assertTrue("both kinds match '$prefix': $names", own >= 0 && firstPhp >= 0)
            assertTrue("'$prefix': own function at $own, first PHP function at $firstPhp", own < firstPhp)
        }
    }
}
