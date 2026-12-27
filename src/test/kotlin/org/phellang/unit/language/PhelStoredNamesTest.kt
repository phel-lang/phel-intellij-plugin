package org.phellang.unit.language

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.phellang.language.infrastructure.PhelFileType
import org.phellang.language.infrastructure.PhelLanguage

/** The IDE writes these names into the settings of the user, who loses what stands under a name that changes. */
class PhelStoredNamesTest {

    @Test
    fun `the file type, which holds the file patterns of the user`() {
        assertEquals("Phel file", PhelFileType.INSTANCE.name)
    }

    @Test
    fun `the language, which holds the code style of the user`() {
        assertEquals("Phel", PhelLanguage.id)
    }
}
