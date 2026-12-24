package org.phellang.unit.language

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.phellang.language.infrastructure.PhelFileType
import org.phellang.language.infrastructure.PhelIcons
import org.phellang.language.infrastructure.PhelLanguage

class PhelFileTypeTest {

    @Test
    fun `should use PhelLanguage`() {
        val fileType = PhelFileType.INSTANCE

        assertEquals(PhelLanguage, fileType.language)
    }

    @Test
    fun `getName should return correct name`() {
        val fileType = PhelFileType.INSTANCE

        assertEquals("Phel file", fileType.name)
    }

    @Test
    fun `getDescription should return correct description`() {
        val fileType = PhelFileType.INSTANCE

        assertEquals("Phel language file", fileType.description)
    }

    @Test
    fun `getDefaultExtension should return phel`() {
        val fileType = PhelFileType.INSTANCE

        assertEquals("phel", fileType.defaultExtension)
    }

    @Test
    fun `getIcon should return PhelIcons FILE`() {
        val fileType = PhelFileType.INSTANCE

        assertEquals(PhelIcons.FILE, fileType.icon)
        assertNotNull(fileType.icon)
    }
}
