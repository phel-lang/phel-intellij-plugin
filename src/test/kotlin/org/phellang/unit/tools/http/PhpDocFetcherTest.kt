package org.phellang.unit.tools.http

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.phellang.tools.http.PhpDocFetcher
import org.phellang.tools.model.PhpDocPage
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PhpDocFetcherTest {

    @TempDir
    lateinit var directory: File

    private val fetcher = PhpDocFetcher(setOf("strings", "datetime"))

    @Test
    fun `reads the function and method pages of the wanted extensions, and the commit`() {
        val snapshot = fetcher.read(
            archive(
                "abc123",
                "doc-en-master/reference/strings/functions/strlen.xml" to "strlen",
                "doc-en-master/reference/datetime/datetime/add.xml" to "add",
                "doc-en-master/reference/strings/book.xml" to "book",
                "doc-en-master/reference/image/functions/imagecreate.xml" to "imagecreate",
                "doc-en-master/language/strings/functions/other.xml" to "other",
            ),
        )

        assertEquals("abc123", snapshot.ref)
        assertEquals(listOf(PhpDocPage("datetime", "add"), PhpDocPage("strings", "strlen")), snapshot.pages)
    }

    @Test
    fun `refuses an archive that does not say its commit`() {
        val archive = archive(null, "doc-en-master/reference/strings/functions/strlen.xml" to "strlen")

        assertThrows<IllegalStateException> { fetcher.read(archive) }
    }

    private fun archive(commit: String?, vararg files: Pair<String, String>): File =
        File(directory, "doc-en.zip").also { file ->
            ZipOutputStream(file.outputStream()).use { zip ->
                commit?.let(zip::setComment)
                files.forEach { (path, content) ->
                    zip.putNextEntry(ZipEntry(path))
                    zip.write(content.toByteArray())
                    zip.closeEntry()
                }
            }
        }
}
