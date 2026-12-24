package org.phellang.unit.language

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.phellang.language.infrastructure.PhelIcons

class PhelIconsTest {
    /** Checks the resource: headless, `IconLoader` reports 1x1 for any icon, and a placeholder for a missing one. */
    @Test
    fun `FILE icon is loaded from an SVG resource`() {
        assertNotNull(
            PhelIcons::class.java.getResource("/icons/phel.svg"),
            "the file icon must ship as SVG so it stays sharp on a HiDPI display",
        )
        assertNull(
            PhelIcons::class.java.getResource("/icons/phel.png"),
            "the raster icon it replaced should be gone, not shadowing the SVG",
        )
    }
}
