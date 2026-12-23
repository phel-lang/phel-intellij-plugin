package org.phellang.integration.completion

import org.phellang.indexing.PhelProjectSymbolIndex
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.files.PhelFile
import org.phellang.registry.Namespace
import org.phellang.registry.PhelFunctionRegistry

/**
 * A letter or two matches hundreds of PHP functions, `h` and `p` every one of them through their `php/`.
 * The project's own functions come first, not behind all of those.
 */
class PhelPhpFunctionRankingTest : PhelIntegrationTestCase() {

    override fun setUp() {
        super.setUp()
        PhelProjectSymbolIndex.getInstance(project).refreshFileFromPsi(
            myFixture.addFileToProject("src/app/ranking.phel", "(ns app.ranking)\n(defn handle-order [order] order)\n") as PhelFile
        )
    }

    private fun suggestionsFor(prefix: String): List<String> {
        myFixture.configureByText("ranking_main.phel", "(ns app.main\n  (:require app.ranking))\n($prefix<caret>)\n")
        myFixture.completeBasic()
        return myFixture.lookupElementStrings.orEmpty()
    }

    fun testAProjectFunctionRanksAboveEveryPhpFunction() {
        // The superglobals share the namespace, but are variables with a rank of their own.
        val phpFunctions = PhelFunctionRegistry.getFunctions(Namespace.PHP_NATIVE)
            .mapNotNullTo(HashSet()) { function -> function.name.takeUnless { it.startsWith("php/$") } }

        listOf("h", "han").forEach { prefix ->
            val names = suggestionsFor(prefix)
            val own = names.indexOf("ranking/handle-order")
            val firstPhp = names.indexOfFirst { it in phpFunctions }

            assertTrue("both kinds match '$prefix': $names", own >= 0 && firstPhp >= 0)
            assertTrue("'$prefix': own function at $own, first PHP function at $firstPhp", own < firstPhp)
        }
    }
}
