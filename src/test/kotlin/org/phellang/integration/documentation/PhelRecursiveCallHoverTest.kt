package org.phellang.integration.documentation

import org.phellang.integration.PhelIntegrationTestCase

class PhelRecursiveCallHoverTest : PhelIntegrationTestCase() {

    private val factorial = """
        (ns my\app)
        (defn factorial
          "Calculates the factorial of n."
          [n]
          (if (<= n 1)
            1
            (* n (factorial (dec n)))))
    """.trimIndent()

    private fun hoverAtLast(source: String, needle: String): String {
        myFixture.configureByText("hv.phel", source)

        return hoverAt(source.lastIndexOf(needle)).orEmpty()
    }

    fun testRecursiveCallShowsTheFunctionDocumentation() {
        val doc = hoverAtLast(factorial, "factorial")

        assertTrue("expected the docstring, got: $doc", doc.contains("Calculates the factorial of n."))
        assertTrue("expected the signature, got: $doc", doc.contains("(factorial n)"))
        assertFalse("a recursive call is a call, not an argument: $doc", doc.contains("Function Argument"))
    }

    fun testCallToASiblingDefinitionShowsItsDocumentation() {
        val source = "(ns my\\app)\n(defn helper \"Helps with x.\" [x] x)\n(defn g [] (helper 1))"

        val doc = hoverAtLast(source, "helper")

        assertTrue("expected helper's docstring, got: $doc", doc.contains("Helps with x."))
    }

    fun testCallToADefinitionNamedLikeACoreFunctionShowsItsDocumentation() {
        val source = "(ns my.app\n  (:refer-clojure :exclude [update]))\n(defn update \"Updates x.\" [x] x)\n(defn g [] (update 1))"

        val doc = hoverAtLast(source, "update")

        assertTrue("expected the file's own docstring, got: $doc", doc.contains("Updates x."))
    }
}
