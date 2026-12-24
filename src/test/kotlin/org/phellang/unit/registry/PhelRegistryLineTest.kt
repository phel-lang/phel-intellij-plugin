package org.phellang.unit.registry

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.phellang.registry.DeprecationInfo
import org.phellang.registry.PhelCompletionPriority
import org.phellang.registry.PhelFunction
import org.phellang.registry.PhelFunctionDoc
import org.phellang.registry.PhelRegistryLine

class PhelRegistryLineTest {

    private val trace = PhelFunction(
        namespace = "trace",
        name = "trace/trace",
        signature = "(trace value)\n(trace tag value)",
        priority = PhelCompletionPriority.DEBUG_FUNCTIONS,
        tailText = "Prints value",
    )

    private val doc = PhelFunctionDoc("Prints <code>value</code>")

    private fun assertReadsAsWritten(function: PhelFunction, doc: PhelFunctionDoc) {
        val line = PhelRegistryLine.write(function, doc)

        assertEquals(function, PhelRegistryLine.readFunction(line))
        assertEquals(doc, PhelRegistryLine.readDoc(line))
    }

    @Test
    fun `a function is read as it was written`() {
        assertReadsAsWritten(trace, doc)
        assertReadsAsWritten(trace.copy(signature = "", tailText = ""), PhelFunctionDoc(summary = ""))
    }

    @Test
    fun `a deprecation is read as it was written, with the parts it has`() {
        listOf(
            DeprecationInfo("1.0"),
            DeprecationInfo("1.0", replacement = "trace/log"),
            DeprecationInfo("PHP 8.5", advice = "as it has no effect"),
        ).forEach { assertReadsAsWritten(trace.copy(deprecation = it), doc) }
    }

    @Test
    fun `an example and a page of the PHP manual are read as they were written`() {
        assertReadsAsWritten(trace, doc.copy(example = "(trace 1)\n; =&gt; 1"))
        assertReadsAsWritten(trace, doc.copy(phpPage = "function.var-dump"))
    }

    @Test
    fun `a function stays on one line, whatever its texts hold`() {
        val text = "a tab\t, line breaks\n\r\n, a backslash\\ and what looks like a line break: \\n"
        val line = PhelRegistryLine.write(trace.copy(tailText = text), PhelFunctionDoc(text, example = text))

        assertEquals(1, line.lines().size)
        assertEquals(text, PhelRegistryLine.readFunction(line).tailText)
        assertEquals(PhelFunctionDoc(text, example = text), PhelRegistryLine.readDoc(line))
    }

    @Test
    fun `a line is found by what it starts with`() {
        val line = PhelRegistryLine.write(trace, doc)

        assertTrue(line.startsWith(PhelRegistryLine.startOf(trace)))
        assertFalse(line.startsWith(PhelRegistryLine.startOf(trace.copy(name = "trace/trac"))))
        assertFalse(line.startsWith(PhelRegistryLine.startOf(trace.copy(namespace = "core"))))
    }

    @Test
    fun `the columns are as many as the fields of a line`() {
        assertEquals(PhelRegistryLine.COLUMNS.split(", ").size, PhelRegistryLine.write(trace, doc).split("\t").size)
    }
}
