package org.phellang.integration.registry

import com.intellij.util.indexing.FileBasedIndexExtension
import com.intellij.util.io.DataExternalizer
import org.phellang.indexing.PhelDefinitionIndex
import org.phellang.indexing.PhelDefinitionIndex.FileDefinitions
import org.phellang.indexing.PhpUsageIndex
import org.phellang.indexing.PhpUsageIndex.FileUsages
import org.phellang.indexing.scanner.PhelDefinition
import org.phellang.integration.PhelIntegrationTestCase
import org.phellang.language.psi.PhelNamespaceIndex
import org.phellang.language.psi.PhelNamespaceIndex.Header
import org.phellang.registry.SymbolType
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

/** What the indexes keep on disk comes back as it was: a list equal to the old one means that nothing has changed. */
class PhelFileIndexTest : PhelIntegrationTestCase() {

    private fun <T> storedAndRead(externalizer: DataExternalizer<T>, value: T): T {
        val stored = ByteArrayOutputStream()
        externalizer.save(DataOutputStream(stored), value)

        val input = DataInputStream(ByteArrayInputStream(stored.toByteArray()))
        return externalizer.read(input).also { assertEquals("everything written must be read", 0, input.available()) }
    }

    fun testDefinitions() {
        val definitions = SymbolType.entries.map { PhelDefinition("a-${it.primaryKeyword}", it, emptyList(), null) } +
            PhelDefinition("größe", SymbolType.FUNCTION, listOf(emptyList(), listOf("a", "& {:keys [x\n y]}")), "Two\nlines") +
            PhelDefinition("long", SymbolType.VALUE, emptyList(), "x".repeat(100_000))
        val value = FileDefinitions("app\\größe", definitions)

        assertEquals(value, storedAndRead(PhelDefinitionIndex(), value))
        assertEquals(FileDefinitions("a", emptyList()), storedAndRead(PhelDefinitionIndex(), FileDefinitions("a", emptyList())))
    }

    fun testNamespaces() {
        val values = listOf(
            Header("app.main", listOf("app.util", "phel.string")),
            Header("app.main", emptyList()),
            Header(null, listOf("a")),
        )

        for (value in values) assertEquals(value, storedAndRead(PhelNamespaceIndex(), value))
    }

    fun testPhpUsages() {
        val values = listOf(
            FileUsages("app.main", mapOf("User" to "\\App\\User", "U" to "\\App\\User"), setOf("User/create", ".getName", "größe")),
            FileUsages(null, emptyMap(), setOf("php/helper")),
            FileUsages("app.main", mapOf("User" to "\\App\\User"), emptySet()),
        )

        for (value in values) assertEquals(value, storedAndRead(PhpUsageIndex(), value))
    }

    /** Otherwise the IDE keeps what an older release has read from a file until somebody edits it. */
    fun testARegisteredIndexTakesItsVersionFromThePlugin() {
        val indexes = FileBasedIndexExtension.EXTENSION_POINT_NAME.extensionList
            .filter { it is PhelDefinitionIndex || it is PhelNamespaceIndex }

        assertSize(2, indexes)
        assertEquals(1, indexes.map { it.version }.distinct().size)
        assertFalse(indexes.first().version == 0)
    }
}
