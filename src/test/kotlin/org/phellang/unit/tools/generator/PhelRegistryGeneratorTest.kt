package org.phellang.unit.tools.generator

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.phellang.registry.DeprecationInfo
import org.phellang.registry.PhelCompletionPriority
import org.phellang.registry.PhelFunction
import org.phellang.registry.PhelFunctionDoc
import org.phellang.registry.PhelRegistryLine
import org.phellang.tools.generator.PhelRegistryGenerator
import org.phellang.tools.model.ApiFunction
import org.phellang.tools.model.ApiFunctionMeta

class PhelRegistryGeneratorTest {

    private val encode = ApiFunction(
        namespace = "json",
        name = "json/encode",
        description = "Encodes a value.",
        signatures = listOf("(encode value)"),
        githubUrl = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/json.phel#L10",
    )

    private fun functionOf(apiFunction: ApiFunction): PhelFunction =
        PhelRegistryLine.readFunction(PhelRegistryGenerator.linesFor(listOf(apiFunction)).single())

    private fun docOf(apiFunction: ApiFunction): PhelFunctionDoc =
        PhelRegistryLine.readDoc(PhelRegistryGenerator.linesFor(listOf(apiFunction)).single())

    @Test
    fun `a function of the api is one of the registry`() {
        val expected = PhelFunction(
            namespace = "json",
            name = "json/encode",
            signature = "(encode value)",
            priority = PhelCompletionPriority.JSON_FUNCTIONS,
            tailText = "Encodes a value",
        )

        assertEquals(expected, functionOf(encode))
        assertEquals(PhelFunctionDoc("Encodes a value."), docOf(encode))
    }

    @Test
    fun `every way to call it is on a line of its own`() {
        val function = functionOf(encode.copy(signatures = listOf("(encode value)", "(encode value options)")))

        assertEquals("(encode value)\n(encode value options)", function.signature)
    }

    @Test
    fun `a deprecated function says since when and what to call instead`() {
        val deprecated = functionOf(encode.copy(meta = ApiFunctionMeta(deprecated = "1.0", supersededBy = "json/write")))

        assertEquals(DeprecationInfo("1.0", replacement = "json/write"), deprecated.deprecation)
        assertEquals(PhelCompletionPriority.DEPRECATED_FUNCTIONS, deprecated.priority)
    }

    @Test
    fun `the description becomes HTML, and the example is escaped for it`() {
        val doc = docOf(
            encode.copy(
                description = "Use `encode`. See [the docs](https://phel-lang.org)",
                meta = ApiFunctionMeta(example = "(encode \"<b>\")"),
            )
        )

        assertEquals("Use <code>encode</code>. See <a href=\"https://phel-lang.org\">the docs</a>", doc.summary)
        assertEquals("(encode \"&lt;b&gt;\")", doc.example)
    }

    @Test
    fun `the functions are sorted by namespace and name`() {
        val api = listOf(encode, encode.copy(name = "json/decode"), encode.copy(namespace = "core", name = "map"))

        val names = PhelRegistryGenerator.linesFor(api).map { PhelRegistryLine.readFunction(it).name }

        assertEquals(listOf("map", "json/decode", "json/encode"), names)
    }

    @Test
    fun `a function with neither a signature nor a description is left out`() {
        val unknown = encode.copy(signatures = emptyList(), description = " ")

        assertEquals(emptyList<String>(), PhelRegistryGenerator.linesFor(listOf(unknown)))
        assertEquals(1, PhelRegistryGenerator.linesFor(listOf(unknown.copy(description = "A constant."))).size)
    }

    @Test
    fun `the release is the one that the links to the source name`() {
        assertEquals("v1.0.0", PhelRegistryGenerator.releaseOf(listOf(encode, encode.copy(githubUrl = ""))))
    }

    @Test
    fun `links to several releases are an error`() {
        val other = encode.copy(githubUrl = encode.githubUrl.replace("v1.0.0", "v1.1.0"))

        assertThrows(IllegalArgumentException::class.java) { PhelRegistryGenerator.releaseOf(listOf(encode, other)) }
    }
}
