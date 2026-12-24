package org.phellang.unit.language

import com.intellij.lang.Language
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.phellang.language.infrastructure.PhelLanguage

class PhelLanguageTest {

    @Test
    fun `should have correct ID`() {
        assertEquals("Phel", PhelLanguage.id)
    }

    @Test
    fun `should have correct display name`() {
        assertEquals("Phel", PhelLanguage.displayName)
    }

    @Test
    fun `should have correct case sensitivity`() {
        assertFalse(PhelLanguage.isCaseSensitive)
    }

    @Test
    fun `should be findable by ID`() {
        val foundLanguage = Language.findLanguageByID("Phel")
        
        assertNotNull(foundLanguage)
        assertEquals(PhelLanguage, foundLanguage)
    }
}
