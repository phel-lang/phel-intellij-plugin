package org.phellang.integration.editor

import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.options.colors.ColorSettingsPage
import org.phellang.core.highlighting.PhelAnnotationConstants
import org.phellang.core.highlighting.PhelTextAttributesRegistry
import org.phellang.integration.PhelIntegrationTestCase

/** Settings > Editor > Color Scheme > Phel Lang. */
class PhelColorSettingsPageTest : PhelIntegrationTestCase() {

    private fun keysOf(registry: Any): List<TextAttributesKey> =
        registry.javaClass.methods
            .filter { it.returnType == TextAttributesKey::class.java }
            .map { it.invoke(registry) as TextAttributesKey }

    fun testEveryColorOfThePluginCanBeChanged() {
        val rows = ColorSettingsPage.EP_NAME.extensionList.single { it.displayName == "Phel Lang" }.attributeDescriptors

        assertSameElements(rows.map { it.key }, keysOf(PhelTextAttributesRegistry) + keysOf(PhelAnnotationConstants))
        assertEquals("two rows with the same name", rows.size, rows.map { it.displayName }.toSet().size)
    }
}
