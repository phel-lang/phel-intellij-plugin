package org.phellang.unit.tools.generator

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.phellang.registry.DeprecationInfo
import org.phellang.registry.PhelCompletionPriority
import org.phellang.registry.PhelFunction
import org.phellang.registry.PhelFunctionDoc
import org.phellang.registry.PhelRegistryLine
import org.phellang.tools.generator.PhpRegistryGenerator
import org.phellang.tools.model.PhpDeprecation
import org.phellang.tools.model.PhpFunctionDoc

class PhpRegistryGeneratorTest {

    private val replace = PhpFunctionDoc(
        name = "str_replace",
        summary = "Replace <b> & more",
        signature = "(php/str_replace search replace subject)",
        extension = "strings",
    )

    private fun linesFor(vararg docs: PhpFunctionDoc): List<String> =
        PhpRegistryGenerator.linesFor(docs.toList()).filterNot { PhelRegistryLine.readFunction(it).name.startsWith("php/$") }

    @Test
    fun `a function of the PHP documentation is one of the registry`() {
        val line = linesFor(replace).single()
        val expected = PhelFunction(
            namespace = "php",
            name = "php/str_replace",
            signature = "(php/str_replace search replace subject)",
            priority = PhelCompletionPriority.PHP_NATIVE_FUNCTIONS,
            tailText = "Replace <b> & more",
        )

        assertEquals(expected, PhelRegistryLine.readFunction(line))
        assertEquals(
            PhelFunctionDoc("Replace &lt;b&gt; &amp; more", phpPage = "function.str-replace"),
            PhelRegistryLine.readDoc(line),
        )
    }

    @Test
    fun `a function on the page of a method keeps that page`() {
        assertEquals("datetime.add", PhelRegistryLine.readDoc(linesFor(replace.copy(page = "datetime.add")).single()).phpPage)
    }

    @Test
    fun `a deprecated function says since which PHP and what to do`() {
        val deprecation = PhpDeprecation("8.5", advice = "as it has no effect", replacement = "strtr")
        val function = PhelRegistryLine.readFunction(linesFor(replace.copy(deprecation = deprecation)).single())

        assertEquals(DeprecationInfo("PHP 8.5", replacement = "php/strtr", advice = "as it has no effect"), function.deprecation)
        assertEquals(PhelCompletionPriority.DEPRECATED_FUNCTIONS, function.priority)
    }

    @Test
    fun `the functions are sorted by name and follow the superglobals`() {
        val names = PhpRegistryGenerator.linesFor(listOf(replace, replace.copy(name = "abs")))
            .map { PhelRegistryLine.readFunction(it).name }

        assertEquals("php/\$GLOBALS", names.first())
        assertEquals(listOf("php/\$_ENV", "php/abs", "php/str_replace"), names.takeLast(3))
    }
}
