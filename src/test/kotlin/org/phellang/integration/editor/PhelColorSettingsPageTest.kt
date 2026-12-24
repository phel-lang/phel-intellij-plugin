package org.phellang.integration.editor

import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.phellang.language.infrastructure.PhelIcons
import org.phellang.syntax.PhelSyntaxHighlighter
import org.phellang.editor.colorsettings.PhelColorSettingsPage

class PhelColorSettingsPageTest {
    private lateinit var colorSettingsPage: PhelColorSettingsPage

    @BeforeEach
    fun setUp() {
        colorSettingsPage = PhelColorSettingsPage()
    }

    @Test
    fun `getDisplayName should return expected value`() {
        val displayName = colorSettingsPage.displayName

        Assertions.assertEquals("Phel Lang", displayName)
    }

    @Test
    fun `getIcon should return Phel file icon`() {
        val icon = colorSettingsPage.icon

        Assertions.assertSame(PhelIcons.FILE, icon)
    }

    @Test
    fun `getHighlighter should return PhelSyntaxHighlighter`() {
        val highlighter = colorSettingsPage.highlighter

        Assertions.assertTrue(highlighter is PhelSyntaxHighlighter)
        Assertions.assertNotSame(highlighter, colorSettingsPage.highlighter)
    }

    @Test
    fun `getDemoText should return comprehensive demo text`() {
        val demoText = colorSettingsPage.demoText

        Assertions.assertNotNull(demoText)
        Assertions.assertTrue(demoText.isNotEmpty())

        // Should contain key Phel language elements
        Assertions.assertTrue(demoText.contains("(ns "))
        Assertions.assertTrue(demoText.contains("(defn "))
        Assertions.assertTrue(demoText.contains(":require"))
        Assertions.assertTrue(demoText.contains("true"))
        Assertions.assertTrue(demoText.contains("false"))
        Assertions.assertTrue(demoText.contains("nil"))
    }

    @Test
    fun `getAttributeDescriptors should return comprehensive descriptors`() {
        val descriptors = colorSettingsPage.attributeDescriptors

        Assertions.assertNotNull(descriptors)
        Assertions.assertTrue(descriptors.isNotEmpty())

        val displayNames = descriptors.map { it.displayName }.toSet()

        // Should include basic syntax elements
        Assertions.assertTrue(displayNames.contains("Comments"))
        Assertions.assertTrue(displayNames.contains("Strings"))
        Assertions.assertTrue(displayNames.contains("Numbers"))
        Assertions.assertTrue(displayNames.contains("Parentheses"))

        // Should include semantic elements
        Assertions.assertTrue(displayNames.contains("Function names (in call position)"))
        Assertions.assertTrue(displayNames.contains("PHP interop"))
    }

    @Test
    fun `getColorDescriptors should return empty array`() {
        val colorDescriptors = colorSettingsPage.colorDescriptors

        Assertions.assertNotNull(colorDescriptors)
        Assertions.assertEquals(0, colorDescriptors.size)
    }

    @Test
    fun `getAdditionalHighlightingTagToDescriptorMap should return null`() {
        val tagMap = colorSettingsPage.additionalHighlightingTagToDescriptorMap

        Assertions.assertNull(tagMap)
    }

    @Test
    fun `demo text should showcase all attribute descriptor categories`() {
        val demoText = colorSettingsPage.demoText

        // Basic syntax should be covered
        Assertions.assertTrue(demoText.contains("\""), "Should contain strings")
        Assertions.assertTrue(demoText.contains(";"), "Should contain comments")
        Assertions.assertTrue(demoText.contains("("), "Should contain parentheses")
        Assertions.assertTrue(demoText.contains("["), "Should contain brackets")
        Assertions.assertTrue(demoText.contains("{"), "Should contain braces")

        // Numbers in various formats
        Assertions.assertTrue(
            demoText.contains("42") || demoText.contains("0x") || demoText.contains("3.14"), "Should contain numbers"
        )

        // Phel-specific elements
        Assertions.assertTrue(
            demoText.contains("defn") || demoText.contains("def"), "Should contain function definitions"
        )
        Assertions.assertTrue(demoText.contains("php/"), "Should contain PHP interop examples")
    }
}
