package org.phellang.unit.documentation.resolvers

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.phellang.documentation.resolvers.PhelDocHtml
import org.phellang.registry.DeprecationInfo
import org.phellang.registry.PhelCompletionPriority
import org.phellang.registry.PhelFunction
import org.phellang.registry.PhelFunctionDoc

class PhelDocHtmlTest {

    private val trace = PhelFunction(
        namespace = "trace",
        name = "trace/trace",
        signature = "(trace value)",
        priority = PhelCompletionPriority.DEBUG_FUNCTIONS,
        tailText = "Prints value",
    )

    private val doc = PhelFunctionDoc("Prints value and returns it")

    @Test
    fun `a function shows its name, signature and summary`() {
        assertEquals(
            "<h3>trace/trace</h3><br /><code>(trace value)</code><br /><br />Prints value and returns it<br /><br />",
            PhelDocHtml.function(trace, doc),
        )
    }

    @Test
    fun `every arity is on a line of its own`() {
        val html = PhelDocHtml.function(trace.copy(signature = "(trace value)\n(trace tag value)"), doc)

        assertEquals("(trace value)<br />(trace tag value)", html.substringAfter("<code>").substringBefore("</code>"))
    }

    @Test
    fun `what is no call shows no signature`() {
        assertEquals(
            "<h3>php/\$_GET</h3><br />Prints value and returns it<br /><br />",
            PhelDocHtml.function(trace.copy(name = "php/\$_GET", signature = ""), doc),
        )
    }

    @Test
    fun `the example follows the summary`() {
        val html = PhelDocHtml.function(trace, doc.copy(example = "(trace 1)"))

        assertEquals("<br /><pre><code>(trace 1)</code></pre><br />", html.substringAfter("returns it<br />"))
    }

    @Test
    fun `a function of PHP links to its page`() {
        val html = PhelDocHtml.function(trace, doc.copy(phpPage = "function.strlen"))

        assertEquals(
            "<a href=\"https://www.php.net/manual/en/function.strlen.php\">php.net documentation</a><br />",
            html.substringAfter("returns it<br /><br />"),
        )
    }

    @Test
    fun `a deprecation says since when, what to do and what to call instead`() {
        mapOf(
            DeprecationInfo("0.25.0") to "0.25.0</b>.",
            DeprecationInfo("0.25.0", replacement = "conj") to "0.25.0</b>. Use <code>conj</code> instead.",
            DeprecationInfo("PHP 8.5", advice = "as it has no effect") to "PHP 8.5</b>, as it has no effect.",
        ).forEach { (deprecation, notice) ->
            val html = PhelDocHtml.function(trace.copy(deprecation = deprecation), doc)

            assertEquals(notice, html.substringAfter("Deprecated since ").substringBefore("<br />"))
        }
    }
}
