package org.phellang.unit.language

import com.intellij.ui.icons.IconPathProvider
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import org.phellang.language.infrastructure.PhelIcons

class PhelIconsTest {

    /** Asks for the resource: headless, `IconLoader` reports 1x1 for any icon, and a placeholder for a missing one. */
    @Test
    fun `the icon of a file is a resource of the plugin`() {
        val path = (PhelIcons.FILE as IconPathProvider).originalPath!!

        assertNotNull(PhelIcons::class.java.getResource(path), path)
    }
}
