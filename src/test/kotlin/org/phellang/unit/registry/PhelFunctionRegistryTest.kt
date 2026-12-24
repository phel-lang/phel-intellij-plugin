package org.phellang.unit.registry

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.phellang.fixtures.registryLines
import org.phellang.registry.PhelFunctionRegistry
import org.phellang.registry.PhelRegistryLine

class PhelFunctionRegistryTest {

    private val functions = PhelFunctionRegistry.functions

    @Test
    fun `a function is found by its name`() {
        assertEquals("core", PhelFunctionRegistry.getFunction("map")?.namespace)
        assertEquals("string", PhelFunctionRegistry.getFunction("string/join")?.namespace)
        assertNull(PhelFunctionRegistry.getFunction("join"))
    }

    @Test
    fun `a function is known by its bare name too`() {
        assertTrue(PhelFunctionRegistry.hasFunctionCalled("map"))
        assertTrue(PhelFunctionRegistry.hasFunctionCalled("join"))
        assertFalse(PhelFunctionRegistry.hasFunctionCalled("string/join"))
    }

    @Test
    fun `a namespace has its functions, and an unknown one none`() {
        assertTrue(PhelFunctionRegistry.getFunctionsIn("string").any { it.name == "string/join" })
        assertTrue(PhelFunctionRegistry.getFunctionsIn("phel.string").isEmpty())
        assertEquals(functions.size, PhelFunctionRegistry.namespaces.sumOf { PhelFunctionRegistry.getFunctionsIn(it).size })
    }

    @Test
    fun `no two functions share a name`() {
        val shared = functions.groupBy { it.name }.filterValues { it.size > 1 }

        assertEquals(emptySet<String>(), shared.keys)
    }

    /** What a require of the namespace makes of the name. */
    @Test
    fun `a function outside of core is named with its namespace`() {
        val misnamed = functions.filter { it.namespace != "core" && !it.name.startsWith("${it.namespace}/") }

        assertEquals(emptyList<String>(), misnamed.map { it.name })
    }

    @Test
    fun `every callable function of phel test has a signature`() {
        val unsigned = PhelFunctionRegistry.getFunctionsIn("test")
            // `-methods` and `-prefers` are multimethod tables, not callables: api.json gives them no signature.
            .filterNot { "*" in it.name || it.name.endsWith("-methods") || it.name.endsWith("-prefers") }
            .filter { it.signature.isBlank() }

        assertEquals(emptyList<String>(), unsigned.map { it.name })
    }

    @Test
    fun `the documentation is that of the function`() {
        val map = PhelFunctionRegistry.docOf(PhelFunctionRegistry.getFunction("map")!!)
        assertTrue(map.example!!.startsWith("(map "), map.example)
        assertNull(map.phpPage)

        val strlen = PhelFunctionRegistry.docOf(PhelFunctionRegistry.getFunction("php/strlen")!!)
        assertEquals("Get string length", strlen.summary)
        assertEquals("function.strlen", strlen.phpPage)
    }

    /** `php/aget` and the like are special forms of Phel, not functions of PHP. */
    @Test
    fun `only a PHP function has a page on php net`() {
        val pages = registryLines("phel.tsv").mapNotNull { PhelRegistryLine.readDoc(it).phpPage }

        assertEquals(emptyList<String>(), pages)
    }

    @Test
    fun `most functions of every namespace are documented`() {
        val undocumented = registryLines("phel.tsv")
            .groupBy({ PhelRegistryLine.readFunction(it).namespace }, PhelRegistryLine::readDoc)
            .filterValues { docs -> docs.count { it.summary.isBlank() } * 2 >= docs.size }

        assertEquals(emptySet<String>(), undocumented.keys)
    }
}
